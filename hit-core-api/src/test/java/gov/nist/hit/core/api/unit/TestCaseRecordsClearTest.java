package gov.nist.hit.core.api.unit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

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
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import gov.nist.auth.hit.core.domain.Account;
import gov.nist.hit.core.api.SessionContext;
import gov.nist.hit.core.api.TestCaseValidationReportController;
import gov.nist.hit.core.domain.TestCase;
import gov.nist.hit.core.domain.TestStep;
import gov.nist.hit.core.domain.TestStepValidationReport;
import gov.nist.hit.core.service.AccountService;
import gov.nist.hit.core.service.TestCaseService;
import gov.nist.hit.core.service.TestCaseValidationReportService;
import gov.nist.hit.core.service.TestStepValidationReportService;
import gov.nist.hit.core.service.exception.ValidationReportException;

/**
 * Clearing the records of a test case. The call fails only when a report it
 * tried to remove is still there afterwards. A report the user stores while the
 * clear is running (a validation that was still in flight) belongs to the next
 * run and is not a failure.
 */
public class TestCaseRecordsClearTest {

  private static final Long USER = 7L;
  private static final Long CASE = 70L;
  private static final Long STEP = 101L;

  /** what each successive lookup of the step's reports returns; the last entry repeats */
  private final List<List<TestStepValidationReport>> lookups =
      new ArrayList<List<TestStepValidationReport>>();
  private int lookup = 0;
  private boolean bulkClearCollides = false;
  private final List<Long> deletedOneByOne = new ArrayList<Long>();

  @Test
  public void aReportStoredWhileClearingIsNotAFailure() throws Exception {
    lookups.add(Collections.<TestStepValidationReport>emptyList());
    lookups.add(Arrays.asList(report(55L)));

    assertTrue(controller().clearRecords(CASE, request()));

    assertEquals(Collections.<Long>emptyList(), deletedOneByOne);
  }

  @Test
  public void aReportThatCannotBeRemovedIsStillAFailure() throws Exception {
    lookups.add(Arrays.asList(report(55L)));

    try {
      controller().clearRecords(CASE, request());
      fail("the report is still there, the call should have failed");
    } catch (ValidationReportException expected) {
      assertEquals(Arrays.asList(55L), deletedOneByOne);
    }
  }

  @Test
  public void aCollisionWithAnotherClearIsAbsorbed() throws Exception {
    bulkClearCollides = true;
    lookups.add(Arrays.asList(report(55L)));
    lookups.add(Collections.<TestStepValidationReport>emptyList());

    assertTrue(controller().clearRecords(CASE, request()));

    assertEquals(Arrays.asList(55L), deletedOneByOne);
  }

  private TestCaseValidationReportController controller() throws Exception {
    final TestStep step = new TestStep();
    step.setId(STEP);
    final Set<TestStep> steps = new LinkedHashSet<TestStep>();
    steps.add(step);
    final TestCase testCase = new TestCase();
    testCase.setId(CASE);
    testCase.setTestSteps(steps);

    TestCaseValidationReportController controller = new TestCaseValidationReportController();
    set(controller, "accountService", stub(AccountService.class, new InvocationHandler() {
      @Override
      public Object invoke(Object proxy, Method method, Object[] args) {
        return "findOne".equals(method.getName()) ? new Account() : null;
      }
    }));
    set(controller, "testCaseService", stub(TestCaseService.class, new InvocationHandler() {
      @Override
      public Object invoke(Object proxy, Method method, Object[] args) {
        return "findOne".equals(method.getName()) ? testCase : null;
      }
    }));
    set(controller, "testCaseValidationReportService",
        stub(TestCaseValidationReportService.class, new InvocationHandler() {
          @Override
          public Object invoke(Object proxy, Method method, Object[] args) {
            if ("deleteByTestCaseAndUser".equals(method.getName()) && bulkClearCollides) {
              throw new ObjectOptimisticLockingFailureException(TestStepValidationReport.class, 55L);
            }
            return null;
          }
        }));
    set(controller, "testStepValidationReportService",
        stub(TestStepValidationReportService.class, new InvocationHandler() {
          @Override
          public Object invoke(Object proxy, Method method, Object[] args) {
            if ("findAllByTestStepAndUser".equals(method.getName())) {
              List<TestStepValidationReport> out = lookups.get(Math.min(lookup, lookups.size() - 1));
              lookup++;
              return out;
            }
            if ("delete".equals(method.getName()) && args[0] instanceof Long) {
              deletedOneByOne.add((Long) args[0]);
            }
            return null;
          }
        }));
    return controller;
  }

  private static MockHttpServletRequest request() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    SessionContext.setCurrentUserId(request.getSession(true), USER);
    return request;
  }

  private static TestStepValidationReport report(Long id) {
    TestStepValidationReport r = new TestStepValidationReport();
    r.setId(id);
    r.setTestStepId(STEP);
    r.setUserId(USER);
    return r;
  }

  @SuppressWarnings("unchecked")
  private static <T> T stub(Class<T> type, InvocationHandler handler) {
    return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, handler);
  }

  private static void set(Object target, String name, Object value) throws Exception {
    Field f = TestCaseValidationReportController.class.getDeclaredField(name);
    f.setAccessible(true);
    f.set(target, value);
  }
}
