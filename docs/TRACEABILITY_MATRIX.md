# Traceability Matrix – EBR Simulation

| Field | Value |
|---|---|
| Document ID | EBR-SIM-TM-001 |
| Version | 0.3 (draft) |
| Links | URS (`URS.md`) to risks (`RISK_ASSESSMENT.md`), implementation and verification |
| Status | Simulation / portfolio project. **Not a validated system.** |

## How to read this

- **Verification:** `Unit` = JUnit test with mocked repositories, `Integration` = JUnit test against a real PostgreSQL (Testcontainers), `Manual` = manual test case from section 2, `Gap` = not verified yet.
- **Status:** `Covered` = automated test exists, `Partial` = part of the requirement is tested, `Gap` = nothing verifies it yet.
- Test names refer to classes under `src/test/java/com/ebr/simulation/`. Last full local run: 110 tests, 0 failures (`.\mvnw.cmd test`, 2026-12-06). The CI workflow (GitHub Actions) runs the same suite.

## 1. Matrix

| URS | Risk | Implementation | Verification | Test reference | Status |
|---|---|---|---|---|---|
| URS-01 | R-01 | Spring Security, JWT (`AuthService`, `JwtService`) | Unit | `AuthServiceTest`: `loginReturnsTokenAndWritesAuditEntry`, `loginRejectsUnknownUser`, `loginRejectsWrongPassword` | Covered |
| URS-02 | R-01 | Role rules in `SecurityConfig` | Integration | `RoleAuthorizationTest`: `wrongRoleIsForbidden` (13 cases), `allowedRoleIsNotForbidden` (9 cases), `anonymousRequestIsRejected` (3 cases) | Covered |
| URS-03 | R-03 | Edit allowed in DRAFT only (`RecipeService`); create/edit roles in `SecurityConfig` | Unit, Integration | `RecipeServiceTest`: `createPersistsDraftRecipeAndWritesAudit`, `approvedRecipeCannotBeEdited`; `RoleAuthorizationTest`: `wrongRoleIsForbidden` (operator on create and edit) | Covered |
| URS-04 | R-02 | QA-only approve (`SecurityConfig` and `RecipeService`) | Unit, Integration | `RecipeServiceTest`: `operatorCannotApproveRecipe`, `approveSetsApprovedByAndWritesAudit`; `RoleAuthorizationTest`: `wrongRoleIsForbidden` (operator and supervisor on approve) | Covered |
| URS-05 | R-02 | Batch only from approved recipe (`BatchService`); SUPERVISOR-only in `SecurityConfig` | Unit, Integration | `BatchServiceTest`: `batchCannotBeCreatedFromDraftRecipe`, `batchFromApprovedRecipeGetsOneRecordPerStepAndIsAudited`; `RoleAuthorizationTest`: `wrongRoleIsForbidden` (operator and QA on batch creation) | Covered |
| URS-06 | R-04 | Step order enforced (`BatchService`) | Unit | `BatchServiceTest`: `stepsMustBeExecutedInOrder`, `stepCannotBeCompletedTwice`, `measurementStepWithoutValueIsRejected`, `stepWithoutMeasurementRejectsAValue` | Covered |
| URS-07 | R-05 | `LimitEvaluator` | Unit | `LimitEvaluatorTest` (7 tests); `BatchServiceTest`: `outOfLimitMeasurementIsStoredAsOutOfLimits`, `withinLimitMeasurementIsStoredAsWithinLimits` | Covered |
| URS-08 | R-06 | `@Immutable`, trigger `prevent_measurement_mutation` (changelog 005), correction as new row | Unit, Integration | `BatchServiceTest`: `correctionWithoutReasonIsRejected`, `correctionCreatesNewMeasurementAndLeavesOriginalUntouched`, `alreadyCorrectedMeasurementCannotBeCorrectedAgain`, `measurementOfAnotherStepCannotBeCorrectedThroughThisStep`; `MeasurementAppendOnlyTest`: `updateOnMeasurementsIsRejected`, `deleteOnMeasurementsIsRejected`, `correctionIsANewRowAndTheOriginalValueStaysUntouched`, `correctionWithoutReasonIsRejected` | Covered |
| URS-09 | R-05 | Deviation opened in the measurement transaction (`BatchService`, `DeviationService`) | Unit, Manual | `DeviationServiceTest`: `outOfLimitsMeasurementOpensDeviation`, `withinLimitsMeasurementDoesNotOpenDeviation`; "stays open after correction": MT-01 | Partial |
| URS-10 | R-07 | QA-only close with comment (`SecurityConfig`, `DeviationService`); deviation trigger (changelog 006) | Unit, Integration | `DeviationServiceTest`: `closingRequiresComment`, `closeRecordsWhoWhenAndWhy`, `closingTwiceIsRejected`, `deviationOfReleasedBatchCannotBeClosed`; `RoleAuthorizationTest`: `wrongRoleIsForbidden` (operator and supervisor on close); `DeviationTriggerTest`: `deleteOnDeviationsIsRejected`, `openingFieldsCannotBeChanged`, `closingAnOpenDeviationIsAllowed`, `aClosedDeviationCannotBeModified`, `closingWithoutACommentIsRejected`, `secondDeviationForTheSameMeasurementIsRejected` | Covered |
| URS-11 | R-04 | Status change on last step (`BatchService`) | Unit | `BatchServiceTest`: `completingTheLastStepMovesBatchToPendingReview` | Covered |
| URS-12 | R-08 | `Signature` entity, `SignatureHasher` (SHA-256), server time | Unit, Integration | `SignatureHasherTest`: `hashIsDeterministicAndSha256Hex`; `SignatureServiceTest`: `operatorCanSignPreparedAndItIsAudited`; `SignatureAppendOnlyTest`: `malformedContentHashIsRejected` | Covered |
| URS-13 | R-08, R-14 | Password re-authentication in `SignatureService` | Unit | `SignatureServiceTest`: `wrongPasswordIsForbiddenAndNothingIsSaved`; `ReleaseServiceTest`: `wrongPasswordIsForbidden` | Partial (no test that the password is never logged) |
| URS-14 | R-09 | Sequence and role rules by meaning (`SignatureService`) | Unit | `SignatureServiceTest`: `fullChainPreparedReviewedApprovedIsAccepted`, `reviewedRequiresPreparedFirst`, `approvedRequiresReviewedFirst`, `operatorCannotSignAsApproved`, `qaCannotSignAsPrepared`, `missingMeaningIsABadRequest` | Covered |
| URS-15 | R-09 | Service check plus unique constraints | Unit, Integration | `SignatureServiceTest`: `sameUserCannotSignTheSameRecordTwice`, `sameMeaningCannotBeSignedTwice`; `SignatureAppendOnlyTest`: `sameUserTwiceOnTheSameRecordIsRejected`, `sameMeaningTwiceOnTheSameRecordIsRejected` | Covered |
| URS-16 | R-10 | Trigger on `signatures` (changelog 007) | Integration | `SignatureAppendOnlyTest`: `updateOnSignaturesIsRejected`, `deleteOnSignaturesIsRejected` | Covered |
| URS-17 | R-11 | Batch hash chain, 409 on signing, `verify` | Unit | `SignatureHasherTest`: `measurementCorrectionChangesTheBatchHash`, `batchStatusChangeDoesNotChangeTheHash`, `closingADeviationChangesItsHash`; `SignatureServiceTest`: `signatureIsRejectedWhenTheRecordChangedAfterAnEarlierSignature`, `verifyReportsIntactWhenHashesMatch`, `verifyDetectsARecordChangedAfterSigning` | Covered |
| URS-18 | R-12 | `AuditService`, trigger on `audit_log` (changelog 002) | Unit, Integration | `AuditLogAppendOnlyTest`: `updateOnAuditLogIsRejected`, `deleteOnAuditLogIsRejected`; audit entries asserted in `AuthServiceTest`, `RecipeServiceTest`, `BatchServiceTest`, `DeviationServiceTest`, `SignatureServiceTest`, `ReleaseServiceTest` | Covered (for tested actions) |
| URS-19 | R-13 | `ReleaseService.release` | Unit, Integration | `ReleaseServiceTest`: `fullySignedBatchWithoutOpenDeviationsIsReleasedAndAudited`, `releaseWithoutApprovedSignatureIsRejected`, `releaseWithBrokenSignatureChainIsRejected`, `releaseWithOpenDeviationIsRejected`, `batchThatIsNotPendingReviewCannotBeReleased`, `wrongPasswordIsForbidden`, `nonQaUserCannotRelease`; `RoleAuthorizationTest`: `wrongRoleIsForbidden` (operator and supervisor on release) | Covered |
| URS-20 | R-12 | `ReleaseService.reject` | Unit, Integration | `ReleaseServiceTest`: `rejectNeedsAReason`, `qaCanRejectAPendingBatchWithAReasonAndItIsAudited`, `releasedBatchCannotBeRejected`, `rejectWithWrongPasswordIsForbiddenAndBatchIsUnchanged`, `nonQaUserCannotReject`; `RoleAuthorizationTest`: `wrongRoleIsForbidden` (operator and supervisor on reject) | Covered |

## 2. Manual test cases

The role rules and the measurement and deviation triggers are now covered by automated tests. Two manual cases remain. Run them against a fresh database (`docker compose up -d`, then `.\mvnw.cmd spring-boot:run`). Demo password: `Demo123!`. Record the result and date in the table.

| ID | Covers | Steps | Expected result | Result / date |
|---|---|---|---|---|
| MT-01 | URS-09 | Complete step 2 with an out-of-limits value, list deviations, correct the measurement, list deviations again. | The deviation exists and stays OPEN after the correction. | _not run_ |
| MT-02 | End to end | Follow the README example: approve recipe, create batch, complete steps, close deviation, sign PREPARED, REVIEWED, APPROVED, verify, release. | Batch ends in RELEASED; audit log has one row per action. | _not run_ |

## 3. Open gaps

1. **Atomicity of deviation creation** (URS-09, "same transaction") is not tested against a real database. MT-01 only checks the visible behavior.
2. **Passwords in logs** (URS-13): a code search found no logging of passwords, but no automated test checks it.
3. **No automated end-to-end test** of the full flow (recipe to release) through the HTTP API. MT-02 covers it manually.

## 4. Revision history

| Version | Date | Change |
|---|---|---|
| 0.1 | 2026-12 | First draft |
| 0.2 | 2026-12 | Test references filled from the actual test classes; gaps updated |
| 0.3 | 2026-12 | Added trigger, role authorization and reject tests; most gaps closed |