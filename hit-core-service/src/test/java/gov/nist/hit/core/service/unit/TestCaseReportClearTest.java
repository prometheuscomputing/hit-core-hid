package gov.nist.hit.core.service.unit;

import static org.junit.Assert.assertEquals;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import gov.nist.hit.core.domain.TestCase;
import gov.nist.hit.core.domain.TestStep;
import gov.nist.hit.core.domain.TestStepValidationReport;
import gov.nist.hit.core.repo.TestStepValidationReportRepository;
import gov.nist.hit.core.service.TestCaseService;
import gov.nist.hit.core.service.TestStepValidationReportService;
import gov.nist.hit.core.service.impl.TestCaseValidationReportServiceImpl;

/**
 * Clearing the records of a test case while another request clears one of the
 * same rows: the rows nobody else touched must still go, and the call must not
 * fail.
 */
public class TestCaseReportClearTest {

  private static final Long USER = 7L;
  private static final Long CASE = 70L;

  /** ids the repository was asked to delete, in order */
  private final List<Long> deleted = new ArrayList<Long>();

  @Test
  public void aRowClearedByAnotherRequestDoesNotStopTheOthers() throws Exception {
    final TestStepValidationReport first = report(1L, 101L);
    final TestStepValidationReport gone = report(2L, 102L);
    final TestStepValidationReport last = report(3L, 103L);

    TestCaseValidationReportServiceImpl service = service(Arrays.asList(first, gone, last), 2L);

    service.deleteByTestCaseAndUser(USER, CASE);

    assertEquals(Arrays.asList(1L, 3L), deleted);
  }

  @Test
  public void nothingToClearIsNotAnError() throws Exception {
    TestCaseValidationReportServiceImpl service =
        service(Collections.<TestStepValidationReport>emptyList(), null);

    service.deleteByTestCaseAndUser(USER, CASE);

    assertEquals(Collections.<Long>emptyList(), deleted);
  }

  private TestCaseValidationReportServiceImpl service(final List<TestStepValidationReport> stored,
      final Long alreadyGone) throws Exception {
    final Set<TestStep> steps = new LinkedHashSet<TestStep>();
    for (TestStepValidationReport r : stored) {
      TestStep step = new TestStep();
      step.setId(r.getTestStepId());
      steps.add(step);
    }
    final TestCase testCase = new TestCase();
    testCase.setId(CASE);
    testCase.setTestSteps(steps);

    TestCaseService cases = stub(TestCaseService.class, new InvocationHandler() {
      @Override
      public Object invoke(Object proxy, Method method, Object[] args) {
        return "findOne".equals(method.getName()) ? testCase : null;
      }
    });

    TestStepValidationReportService stepReports =
        stub(TestStepValidationReportService.class, new InvocationHandler() {
          @Override
          public Object invoke(Object proxy, Method method, Object[] args) {
            if (!"findAllByTestStepAndUser".equals(method.getName())) {
              return null;
            }
            List<TestStepValidationReport> out = new ArrayList<TestStepValidationReport>();
            for (TestStepValidationReport r : stored) {
              if (r.getTestStepId().equals(args[0]) && r.getUserId().equals(args[1])) {
                out.add(r);
              }
            }
            return out;
          }
        });

    TestStepValidationReportRepository repository =
        stub(TestStepValidationReportRepository.class, new InvocationHandler() {
          @Override
          public Object invoke(Object proxy, Method method, Object[] args) {
            if (!"delete".equals(method.getName())) {
              return null;
            }
            // one transaction per call, as the real repository does: a batch
            // that contains the row the other request removed fails as a whole
            List<TestStepValidationReport> batch = new ArrayList<TestStepValidationReport>();
            if (args[0] instanceof Iterable) {
              for (Object o : (Iterable<?>) args[0]) {
                batch.add((TestStepValidationReport) o);
              }
            } else {
              batch.add((TestStepValidationReport) args[0]);
            }
            for (TestStepValidationReport r : batch) {
              if (r.getId().equals(alreadyGone)) {
                throw new ObjectOptimisticLockingFailureException(TestStepValidationReport.class,
                    r.getId());
              }
            }
            for (TestStepValidationReport r : batch) {
              deleted.add(r.getId());
            }
            return null;
          }
        });

    TestCaseValidationReportServiceImpl service = new TestCaseValidationReportServiceImpl();
    set(service, "testCaseService", cases);
    set(service, "testStepValidationReportService", stepReports);
    set(service, "testStepValidationReportRepository", repository);
    return service;
  }

  private static TestStepValidationReport report(Long id, Long stepId) {
    TestStepValidationReport r = new TestStepValidationReport();
    r.setId(id);
    r.setTestStepId(stepId);
    r.setUserId(USER);
    return r;
  }

  @SuppressWarnings("unchecked")
  private static <T> T stub(Class<T> type, InvocationHandler handler) {
    return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, handler);
  }

  private static void set(Object target, String name, Object value) throws Exception {
    Field f = TestCaseValidationReportServiceImpl.class.getDeclaredField(name);
    f.setAccessible(true);
    f.set(target, value);
  }
}
