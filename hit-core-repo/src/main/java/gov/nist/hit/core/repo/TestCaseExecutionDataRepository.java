/**
 * This software was developed at the National Institute of Standards and Technology by employees of
 * the Federal Government in the course of their official duties. Pursuant to title 17 Section 105
 * of the United States Code this software is not subject to copyright protection and is in the
 * public domain. This is an experimental system. NIST assumes no responsibility whatsoever for its
 * use by other parties, and makes no guarantees, expressed or implied, about its quality,
 * reliability, or any other characteristic. We would appreciate acknowledgement if the software is
 * used. This software can be redistributed and/or modified freely provided that any derivative
 * works bear some notice that they are derived from it, and any modified versions bear some notice
 * that they have been modified.
 */

package gov.nist.hit.core.repo;

import java.util.List;

import gov.nist.hit.core.domain.TestCaseExecutionData;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TestCaseExecutionDataRepository extends JpaRepository<TestCaseExecutionData, Long> {
  @Query("select tced from TestCaseExecutionData tced where tced.testStepFieldPair.id = :testStepFieldPairId and tced.testCaseExecution.id = :testCaseExecutionId")
  public TestCaseExecutionData getTestCaseExecutionDataFromTestStepFieldPairIdAndTestCaseExecutionId(@Param("testStepFieldPairId") Long testStepFieldPairId,@Param("testCaseExecutionId") Long testCaseExecutionId);

  /** Data captured by runs of the test cases of a tool scope. */
  @Query("select tced from TestCaseExecutionData tced where tced.testCaseExecution.testCase.domain = :domain")
  public List<TestCaseExecutionData> getAllByExecutionDomain(@Param("domain") String domain);

  /** Data captured for a field of a step of a tool scope, whichever run it belongs to. */
  @Query("select tced from TestCaseExecutionData tced where tced.testStepFieldPair.testStep.domain = :domain")
  public List<TestCaseExecutionData> getAllByFieldDomain(@Param("domain") String domain);

}
