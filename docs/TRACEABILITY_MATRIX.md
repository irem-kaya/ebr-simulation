# Traceability Matrix – EBR Simulation

| Field | Value |
|---|---|
| Document ID | EBR-SIM-TM-001 |
| Version | 0.2 (draft) |
| Links | URS (`URS.md`) to risks (`RISK_ASSESSMENT.md`), implementation and verification |
| Status | Simulation / portfolio project. **Not a validated system.** |

## How to read this

- **Verification:** `Unit` = JUnit test with mocked repositories, `Integration` = JUnit test against a real PostgreSQL (Testcontainers), `Manual` = manual test case from section 2, `Gap` = not verified yet.
- **Status:** `Covered` = automated test exists, `Partial` = part of the requirement is tested, `Gap` = nothing verifies it yet.
- Test names refer to classes under `src/test/java/com/ebr/simulation/`. Automated test results come from the CI workflow (GitHub Actions).

## 1. Matrix

| URS | Risk | Implementation | Verification | Test reference | Status |
|---|---|---|---|---|---|
| URS-01 | R-01 | Spring Security, JWT (`AuthService`, `JwtService`) | Unit | `AuthServiceTest`: `loginReturnsTokenAndWritesAuditEntry`, `loginRejectsUnknownUser`, `loginRejectsWrongPassword` | Covered |
| URS-02 | R-01 | Role rules in `SecurityConfig` | Gap, Manual | MT-01 | Gap (HTTP level) |
| URS-03 | R-03 | Edit allowed in DRAFT only (`RecipeService`); create/edit roles in `SecurityConfig` | Unit, Manual | `RecipeServiceTest`: `createPersistsDraftRecipeAndWritesAudit`, `approvedRecipeCannotBeEdited`; MT-01 for roles | Partial |
| URS-04 | R-02 | QA-only approve (`SecurityConfig` and `RecipeService`) | Unit | `RecipeServiceTest`: `operatorCannotApproveRecipe`, `approveSetsApprovedByAndWritesAudit` | Covered (service level) |
| URS-05 | R-02 | Batch only from approved recipe (`BatchService`); SUPERVISOR-only in `SecurityConfig` | Unit, Manual | `BatchServiceTest`: `batchCannotBeCreatedFromDraftRecipe`, `batchFromApprovedRecipeGetsOneRecordPerStepAndIsAudited`; MT-01 for role | Partial |
| URS-06 | R-04 | Step order enforced (`BatchService`) | Unit | `BatchServiceTest`: `stepsMustBeExecutedInOrder`, `stepCannotBeCompletedTwice`, `measurementStepWithoutValueIsRejected`, `stepWithoutMeasurementRejectsAValue` | Covered |
| URS-07 | R-05 | `LimitEvaluator` | Unit | `LimitEvaluatorTest` (7 tests); `BatchServiceTest`: `outOfLimitMeasurementIsStoredAsOutOfLimits`, `withinLimitMeasurementIsStoredAsWithinLimits` | Covered |
| URS-08 | R-06 | `@Immutable`, trigger `prevent_measurement_mutation` (changelog 005), correction as new row | Unit, Manual | `BatchServiceTest`: `correctionWithoutReasonIsRejected`, `correctionCreatesNewMeasurementAndLeavesOriginalUntouched`, `alreadyCorrectedMeasurementCannotBeCorrectedAgain`, `measurementOfAnotherStepCannotBeCorrectedThroughThisStep`; trigger: MT-02 | Partial (trigger not automated) |
| URS-09 | R-05 | Deviation opened in the measurement transaction (`BatchService`, `DeviationService`) | Unit, Manual | `DeviationServiceTest`: `outOfLimitsMeasurementOpensDeviation`, `withinLimitsMeasurementDoesNotOpenDeviation`; "stays open after correction": MT-04 | Partial |
| URS-10 | R-07 | QA-only close with comment (`SecurityConfig`, `DeviationService`); deviation trigger (changelog 006) | Unit, Manual | `DeviationServiceTest`: `closingRequiresComment`, `closeRecordsWhoWhenAndWhy`, `closingTwiceIsRejected`, `deviationOfReleasedBatchCannotBeClosed`; QA-only: MT-01; trigger: MT-03 | Partial |
| URS-11 | R-04 | Status change on last step (`BatchService`) | Unit | `BatchServiceTest`: `completingTheLastStepMovesBatchToPendingReview` | Covered |
| URS-12 | R-08 | `Signature` entity, `SignatureHasher` (SHA-256), server time | Unit, Integration | `SignatureHasherTest`: `hashIsDeterministicAndSha256Hex`; `SignatureServiceTest`: `operatorCanSignPreparedAndItIsAudited`; `SignatureAppendOnlyTest`: `malformedContentHashIsRejected` | Covered |
| URS-13 | R-08, R-14 | Password re-authentication in `SignatureService` | Unit | `SignatureServiceTest`: `wrongPasswordIsForbiddenAndNothingIsSaved`; `ReleaseServiceTest`: `wrongPasswordIsForbidden` | Partial (no test that the password is never logged) |
| URS-14 | R-09 | Sequence and role rules by meaning (`SignatureService`) | Unit | `SignatureServiceTest`: `fullChainPreparedReviewedApprovedIsAccepted`, `reviewedRequiresPreparedFirst`, `approvedRequiresReviewedFirst`, `operatorCannotSignAsApproved`, `qaCannotSignAsPrepared`, `missingMeaningIsABadRequest` | Covered |
| URS-15 | R-09 | Service check plus unique constraints | Unit, Integration | `SignatureServiceTest`: `sameUserCannotSignTheSameRecordTwice`, `sameMeaningCannotBeSignedTwice`; `SignatureAppendOnlyTest`: `sameUserTwiceOnTheSameRecordIsRejected`, `sameMeaningTwiceOnTheSameRecordIsRejected` | Covered |
| URS-16 | R-10 | Trigger on `signatures` (changelog 007) | Integration | `SignatureAppendOnlyTest`: `updateOnSignaturesIsRejected`, `deleteOnSignaturesIsRejected` | Covered |
| URS-17 | R-11 | Batch hash chain, 409 on signing, `verify` | Unit | `SignatureHasherTest`: `measurementCorrectionChangesTheBatchHash`, `batchStatusChangeDoesNotChangeTheHash`, `closingADeviationChangesItsHash`; `SignatureServiceTest`: `signatureIsRejectedWhenTheRecordChangedAfterAnEarlierSignature`, `verifyReportsIntactWhenHashesMatch`, `verifyDetectsARecordChangedAfterSigning` | Covered |
| URS-18 | R-12 | `AuditService`, trigger on `audit_log` (changelog 002) | Unit, Integration | `AuditLogAppendOnlyTest`: `updateOnAuditLogIsRejected`, `deleteOnAuditLogIsRejected`; audit entries asserted in `AuthServiceTest`, `RecipeServiceTest`, `BatchServiceTest`, `DeviationServiceTest`, `SignatureServiceTest`, `ReleaseServiceTest` | Covered (for tested actions) |
| URS-19 | R-13 | `ReleaseService.release` | Unit | `ReleaseServiceTest`: `fullySignedBatchWithoutOpenDeviationsIsReleasedAndAudited`, `releaseWithoutApprovedSignatureIsRejected`, `releaseWithBrokenSignatureChainIsRejected`, `releaseWithOpenDeviationIsRejected`, `batchThatIsNotPendingReviewCannotBeReleased`, `wrongPasswordIsForbidden`, `nonQaUserCannotRelease` | Covered (service level) |
| URS-20 | R-12 | `ReleaseService.reject` | Unit | `ReleaseServiceTest`: `rejectNeedsAReason`, `qaCanRejectAPendingBatchWithAReasonAndItIsAudited`, `releasedBatchCannotBeRejected` | Partial (no wrong-password test for reject) |

## 2. Manual test cases

Run against a fresh database (`docker compose up -d`, then `.\mvnw.cmd spring-boot:run`). Demo password: `Demo123!`. Record the result and date in the table.

| ID | Covers | Steps | Expected result | Result / date |
|---|---|---|---|---|
| MT-01 | URS-02, 03, 05, 10, 19, 20 | Call each protected endpoint with a role that is not allowed (for example `operator1` on `POST /api/recipes`, `supervisor1` on `POST /api/recipes/{id}/approve`, `operator1` on `POST /api/batches/{id}/deviations/{did}/close`, `supervisor1` on `POST /api/batches/{id}/release`). | HTTP 403 every time. The allowed role succeeds. | _not run_ |
| MT-02 | URS-08 | In the database, run `UPDATE measurements SET measured_value = 0;` and `DELETE FROM measurements;` | Both fail with "measurements are immutable". | _not run_ |
| MT-03 | URS-10 | In the database, try to delete a deviation, change an opening field, and modify a closed deviation. | Each statement is rejected by the trigger. | _not run_ |
| MT-04 | URS-09 | Complete step 2 with an out-of-limits value, list deviations, correct the measurement, list deviations again. | The deviation exists and stays OPEN after the correction. | _not run_ |
| MT-05 | End to end | Follow the README example: approve recipe, create batch, complete steps, close deviation, sign PREPARED, REVIEWED, APPROVED, verify, release. | Batch ends in RELEASED; audit log has one row per action. | _not run_ |

## 3. Open gaps

1. **HTTP-level authorization is not tested.** Role rules in `SecurityConfig` (URS-02, 03, 05, 10, 19, 20) are only checked by MT-01. A `@SpringBootTest` with MockMvc would close this.
2. **Two database triggers have no automated test:** measurements (changelog 005) and deviations (changelog 006). `AuditLogAppendOnlyTest` and `SignatureAppendOnlyTest` show the pattern to copy.
3. **Reject without password** is implemented in `ReleaseService` but only `release` has a wrong-password test.
4. **Atomicity of deviation creation** (URS-09, "same transaction") is not tested against a real database.

## 4. Revision history

| Version | Date | Change |
|---|---|---|
| 0.1 | 2026-12 | First draft |
| 0.2 | 2026-12 | Test references filled from the actual test classes; gaps updated |