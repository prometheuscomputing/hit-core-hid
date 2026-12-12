package gov.nist.hit.core.service.impl;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import gov.nist.auth.hit.core.domain.Account;
import gov.nist.hit.core.domain.CFTestStepGroup;
import gov.nist.hit.core.domain.Domain;
import gov.nist.hit.core.domain.TestCase;
import gov.nist.hit.core.domain.TestCaseGroup;
import gov.nist.hit.core.domain.TestScope;
import gov.nist.hit.core.domain.TestStep;
import gov.nist.hit.core.repo.AppInfoRepository;
import gov.nist.hit.core.repo.CFTestPlanRepository;
import gov.nist.hit.core.repo.CFTestStepGroupRepository;
import gov.nist.hit.core.repo.CFTestStepRepository;
import gov.nist.hit.core.repo.CoConstraintsRepository;
import gov.nist.hit.core.repo.ConstraintsRepository;
import gov.nist.hit.core.repo.SlicingsRepository;
import gov.nist.hit.core.repo.ValueSetBindingsRepository;
import gov.nist.hit.core.repo.DocumentRepository;
import gov.nist.hit.core.repo.DomainRepository;
import gov.nist.hit.core.repo.IntegrationProfileRepository;
import gov.nist.hit.core.repo.MessageRepository;
import gov.nist.hit.core.repo.TestCaseDocumentationRepository;
import gov.nist.hit.core.repo.TestCaseExecutionDataRepository;
import gov.nist.hit.core.repo.TestCaseExecutionRepository;
import gov.nist.hit.core.repo.TestCaseGroupRepository;
import gov.nist.hit.core.repo.TestCaseRepository;
import gov.nist.hit.core.repo.TestPlanRepository;
import gov.nist.hit.core.repo.TestStepRepository;
import gov.nist.hit.core.repo.TransportFormsRepository;
import gov.nist.hit.core.repo.VocabularyLibraryRepository;
import gov.nist.hit.core.service.AccountService;
import gov.nist.hit.core.service.CFTestPlanService;
import gov.nist.hit.core.service.DomainService;
import gov.nist.hit.core.service.TestPlanService;
import gov.nist.hit.core.service.UserService;
import gov.nist.hit.core.service.exception.DomainException;
import gov.nist.hit.core.service.exception.NoUserFoundException;

@Service
public class DomainServiceImpl implements DomainService {

	@Autowired
	protected DomainRepository domainRepo;

	@Autowired
	private UserService userService;

	@Autowired
	protected TransportFormsRepository transportFormsRepository;

	@Autowired
	protected IntegrationProfileRepository integrationProfileRepository;

	@Autowired
	protected MessageRepository messageRepository;

	@Autowired
	protected ConstraintsRepository constraintsRepository;

	@Autowired
	protected AppInfoRepository appInfoRepository;

	@Autowired
	protected DocumentRepository documentRepository;

	@Autowired
	protected TestPlanRepository testPlanRepository;

	@Autowired
	protected CFTestStepRepository cfTestStepRepository;

	@Autowired
	protected CFTestStepGroupRepository cfTestSteGroupRepository;

	@Autowired
	protected CFTestPlanRepository cfTestPlanRepository;

	@Autowired
	protected TestStepRepository testStepRepository;
	@Autowired
	protected TestCaseRepository testCaseRepository;
	@Autowired
	protected CoConstraintsRepository coConstraintsRepository;
	@Autowired
	protected SlicingsRepository slicingsRepository;
	@Autowired
	protected ValueSetBindingsRepository valueSetBindingsRepository;
	@Autowired
	protected TestCaseExecutionRepository testCaseExecutionRepository;
	@Autowired
	protected TestCaseExecutionDataRepository testCaseExecutionDataRepository;
	@Autowired
	protected TestCaseGroupRepository testCaseGroupRepository;

	@Autowired
	protected TestCaseDocumentationRepository testCaseDocumentationRepository;

	@Autowired
	protected VocabularyLibraryRepository vocabularyLibraryRepository;
		
	@Autowired
	private AccountService accountService;
	
	@Autowired
	private TestPlanService testPlanService;
	
	@Autowired
	private CFTestPlanService cfTestPlanService;

	@Override
	public Domain findOneByKey(String key) {
		// TODO Auto-generated method stub
		return domainRepo.findOneByKey(key);
	}

	@Override
	public void save(Domain entry) {
		entry.updateUpdateDate();
		domainRepo.saveAndFlush(entry);
	}

	// @Override
	// public List<Domain> findShortAll(boolean disabled) {
	// // TODO Auto-generated method stub
	// return domainRepo.findShortAll(disabled);
	// }

	@Override
	public List<Domain> findShortAllByScopeAndAuthorname(TestScope scope, String authorUsername) {
		// TODO Auto-generated method stub
		return domainRepo.findShortAllByScopeAndAuthorname(scope, authorUsername);
	}

	@Override
	public Domain findOne(Long id) {
		// TODO Auto-generated method stub
		return domainRepo.findOne(id);
	}

	/**
	 * Deletes a tool scope with everything in it, or nothing: one transaction, so a
	 * delete that cannot finish leaves the scope as it was.
	 */
	@Override
	@Transactional(value = "transactionManager")
	public void delete(Domain domain) {
		String d = domain.getDomain();

		// Runs that users have in progress refer to the test cases of the scope.
		// They are read first and deleted by id: a bulk delete with a subquery locks every
		// test case of every scope until this transaction ends.
		testCaseExecutionDataRepository.delete(testCaseExecutionDataRepository.getAllByExecutionDomain(d));
		testCaseExecutionDataRepository.delete(testCaseExecutionDataRepository.getAllByFieldDomain(d));
		testCaseExecutionDataRepository.flush();
		testCaseExecutionRepository.delete(testCaseExecutionRepository.getAllByDomain(d));
		testCaseExecutionRepository.flush();

		// Plans are deleted as entities so that their groups, cases, steps and test
		// contexts go with them. A bulk delete by domain removes only the plan rows;
		// the contexts it leaves behind still point at the value set library and the
		// constraints of the scope, and the deletes below are then refused.
		testPlanService.deleteAllByDomain(d);
		cfTestPlanService.deleteAllByDomain(d);
		deleteContentWithoutPlan(d);
		domainRepo.flush();


		vocabularyLibraryRepository.deleteByDomain(d);
		constraintsRepository.deleteByDomain(d);
		coConstraintsRepository.deleteByDomain(d);
		slicingsRepository.deleteByDomain(d);
		valueSetBindingsRepository.deleteByDomain(d);
		testCaseDocumentationRepository.deleteByDomain(d);
		integrationProfileRepository.deleteByDomain(d);
		transportFormsRepository.deleteByDomain(d);
		documentRepository.deleteByDomain(d);
				
		domainRepo.delete(domain);
	}

	/**
	 * Groups, cases and steps of the scope that no plan owns. A scope delete that
	 * stopped half-way before it became transactional left such rows, and they keep
	 * the scope from being deleted. Only the top of each tree is deleted, the rest
	 * goes by cascade: deleting a child while its parent is loaded is undone by the
	 * parent's cascade.
	 */
	private void deleteContentWithoutPlan(String d) {
		List<TestCaseGroup> groups = testCaseGroupRepository.getAllByDomain(d);
		Set<Long> nested = new HashSet<Long>();
		for (TestCaseGroup g : groups) {
			for (TestCaseGroup child : g.getTestCaseGroups()) {
				nested.add(child.getId());
			}
		}
		for (TestCaseGroup g : groups) {
			if (!nested.contains(g.getId())) {
				testCaseGroupRepository.delete(g);
			}
		}
		testCaseGroupRepository.flush();

		testCaseRepository.delete(testCaseRepository.getAllByDomain(d));
		testCaseRepository.flush();

		List<CFTestStepGroup> stepGroups = cfTestSteGroupRepository.getAllByDomain(d);
		nested.clear();
		for (CFTestStepGroup g : stepGroups) {
			for (CFTestStepGroup child : g.getTestStepGroups()) {
				nested.add(child.getId());
			}
		}
		for (CFTestStepGroup g : stepGroups) {
			if (!nested.contains(g.getId())) {
				cfTestSteGroupRepository.delete(g);
			}
		}
		cfTestSteGroupRepository.flush();

		testStepRepository.delete(testStepRepository.getAllByDomain(d));
		testStepRepository.flush();
	}

	@Override
	public List<Domain> findShortAllWithGlobalOrAuthornameOrParticipantEmail(String authorUsername,
			String participantEmail) {

		// TODO Auto-generated method stub
		List<Domain> all = domainRepo.findAll();
		List<Domain> results = null;
		if (all != null && !all.isEmpty()) {
			results = new ArrayList<Domain>();
			for (Domain dom : all) {
				if (TestScope.GLOBAL.equals(dom.getScope()) || authorUsername.equals(dom.getAuthorUsername())
						|| (dom.getParticipantEmails() != null
								&& dom.getParticipantEmails().contains(participantEmail))) {
					results.add(dom);
				}
			}
		}
		return results;
	}

	@Override
	public List<Domain> findShortAllGlobalDomains() {
		return domainRepo.findAllShortWithGlobal();
	}

	@Override
	public void deletePreloaded() {		
		List<Domain> domains = domainRepo.findAllPreloaded();	
		for(Domain d : domains) {
			d.getOptions().clear();
			d.getParticipantEmails().clear();
			this.save(d);
		}
		domainRepo.deletePreloaded();
	}

	@Override
	public void hasPermission(String domainKey, Authentication auth) throws DomainException {
		try {
			if (auth == null) {
				//no user
				throw new DomainException("You do not have the permission to perform this operation");
			}
			String username = auth.getName();
			if (!"app".equalsIgnoreCase(domainKey)) {
				Domain domain = findOneByKey(domainKey);
				if (domain == null) {
					throw new DomainException("Unknown domain " + domainKey);
				}
				if (!domain.getAuthorUsername().equals(auth.getName()) && !userService.isAdmin(username)) {
					Account account = accountService.findByTheAccountsUsername(auth.getName());
					if (account != null) {
						String email = account.getEmail();
						if (!userService.isAdminByEmail(email)) {
							throw new DomainException("You do not have the permission to perform this operation");
						}

					} else {
						throw new DomainException("This operation is not supported by this tool");
					}
				}
			} else {
				if (!userService.isAdmin(username)) {
					Account account = accountService.findByTheAccountsUsername(auth.getName());
					if (account != null) {
						String email = account.getEmail();
						if (!userService.isAdminByEmail(email)) {
							throw new DomainException("You do not have the permission to perform this operation");
						}
					} else {
						throw new DomainException("This operation is not supported by this tool");
					}
				}
			}
		} catch (NoUserFoundException e) {
			//no user
			throw new DomainException("You do not have the permission to perform this operation");
		}
	}

	@Override
	public void canDelete(String domainKey, Authentication auth) throws DomainException {
		hasPermission(domainKey, auth);
	}

	@Override
	public void canPublish(Domain domain, Authentication auth) throws DomainException {
		try {
			String username = auth.getName();
			if (!userService.isAdmin(username) && !userService.isPublisher(username)) {
				Account account = accountService.findByTheAccountsUsername(auth.getName());
				if (account != null) {
					String email = account.getEmail();
					if (!userService.isAdminByEmail(email)) {
						throw new DomainException("You do not have the permission to perform this operation");
					}
				} else {
					throw new DomainException("This operation is not supported by this tool");
				}
			}

			if (!userService.isAdmin(username) && !domain.getAuthorUsername().equals(auth.getName())) {
				throw new DomainException("You do not have the permission to perform this operation");
			}
		} catch (NoUserFoundException e) {
			throw new DomainException(e);
		}
	}

	@Override
	public List<Domain> findShortAllByAuthorname(String authorname) {
		// TODO Auto-generated method stub
		return domainRepo.findShortAllByAuthorname(authorname);
	}

	@Override
	public List<Domain> findAllByAuthorname(String authorname) {
		// TODO Auto-generated method stub
		return domainRepo.findAllByAuthorname(authorname);
	}

	@Override
	public List<Domain> findShortAllWithAuthornameOrParticipantEmail(String authorname, String participantEmail) {
		// TODO Auto-generated method stub
		List<Domain> all = domainRepo.findAll();
		List<Domain> results = null;
		if (all != null && !all.isEmpty()) {
			results = new ArrayList<Domain>();
			for (Domain dom : all) {
				if (authorname.equals(dom.getAuthorUsername()) || (dom.getParticipantEmails() != null
						&& dom.getParticipantEmails().contains(participantEmail))) {
					results.add(dom);
				}
			}
		}
		return results;
	}

	@Override
	public List<Domain> findShortAll() {
		return domainRepo.findAll();
	}
	
	
	//update all custom url to the default (domain id)
	public List<Domain> updateAllCustumUrlstoDefault(){
		List<Domain> domainsChanged = new ArrayList<Domain>();
		List<Domain> domains = this.findShortAll();
		for (Domain d : domains) {
			if (!d.getOptions().containsKey("DOMAIN_CUSTOM_URL") || d.getOptions().get("DOMAIN_CUSTOM_URL") == null || d.getOptions().get("DOMAIN_CUSTOM_URL").isEmpty()){
				d.getOptions().put("DOMAIN_CUSTOM_URL", d.getDomain());
				this.save(d);
				domainsChanged.add(d);
			}
		}
		return domainsChanged;
	}
	
	

}
