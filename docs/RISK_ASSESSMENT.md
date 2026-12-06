# Risk Assessment – EBR Simulation

| Field | Value |
|---|---|
| Document ID | EBR-SIM-RA-001 |
| Version | 0.2 (draft) |
| Approach | Simplified, FMEA-style, in the spirit of GAMP 5 / ICH Q9 quality risk management |
| Status | Simulation / portfolio project. **Not a validated system.** |

## 1. Method

Each risk is rated Low (L), Medium (M) or High (H) for:

- **Severity (S):** impact on product quality or data integrity if it happens
- **Probability (P):** how likely it is without controls
- **Detectability (D):** how likely it is to be noticed before harm (H = hard to detect)

**Risk priority** is a simple judgment from S, P and D: High, Medium or Low. Higher priority risks need stronger controls and more testing.

## 2. Risk register

| ID | Failure / risk | Effect | S | P | D | Priority | Control in the system | URS |
|---|---|---|---|---|---|---|---|---|
| R-01 | Unauthorized user accesses the system | Data viewed or changed by the wrong person | H | M | M | High | JWT authentication, role-based access | URS-01, 02 |
| R-02 | Batch produced from an unapproved recipe | Wrong process parameters used | H | M | M | High | Batch creation only from approved recipes | URS-04, 05 |
| R-03 | Approved recipe is edited | Executed process differs from the approved one | H | L | M | Medium | Edits allowed in DRAFT only | URS-03 |
| R-04 | Steps skipped or done out of order | Incomplete or invalid batch record | H | M | L | Medium | Step order enforced | URS-06 |
| R-05 | Out-of-limits value accepted without notice | Non-conforming product released | H | M | M | High | Server-side limit check, automatic deviation | URS-07, 09 |
| R-06 | Measurement overwritten or deleted | Loss of original data (ALCOA+ violation) | H | M | H | High | Immutable measurements (entity level and database trigger); corrections as new records with reason | URS-08 |
| R-07 | Deviation closed without review | Unresolved quality issue | H | M | M | High | QA-only closure with mandatory comment; closed deviation immutable | URS-10 |
| R-08 | Signature made by someone else | Signature not attributable | H | M | H | High | Password re-authentication | URS-13 |
| R-09 | Same person signs several roles | No independent review | H | M | M | High | Segregation of duties, unique constraints | URS-14, 15 |
| R-10 | Signature removed or altered | Loss of approval evidence | H | L | H | Medium | Append-only signatures table (trigger) | URS-16 |
| R-11 | Record changed after signing | Signed content differs from released content | H | M | H | High | SHA-256 hash; signing blocked (409) and verify reports not intact | URS-17 |
| R-12 | Action not traceable | No evidence who did what and when | H | M | H | High | Append-only audit log | URS-18 |
| R-13 | Batch released with open deviation or missing signature | Non-conforming product released | H | M | M | High | Release checks signatures, hash chain and open deviations | URS-19 |
| R-14 | Password exposed through logs or storage | Credential compromise | H | L | H | Medium | Password never stored or logged in signature records | URS-13 |

## 3. Accepted risks (known limitations)

These are simplifications of the simulation. In a real system they would need a control or a documented justification.

| ID | Limitation | Why accepted here | What a real system would need |
|---|---|---|---|
| AR-01 | An operator can correct their own measurement without second-person approval. | Keeps the simulation simple. | Second-person verification for corrections. |
| AR-02 | The user who created a recipe can also approve it. | Only three demo roles. | Segregation of duties for recipe approval. |
| AR-03 | QA-only rules for closing deviations are enforced in `SecurityConfig` but not covered by an automated test. | Test gap; covered by manual case MT-01. | Automated authorization tests. |
| AR-04 | Failed re-authentication attempts are not rate-limited. | Out of scope. | Lockout or throttling. |
| AR-05 | QA-only rules for signatures, release and reject in `SecurityConfig` are not covered by an automated test (service-level rules are, for example `nonQaUserCannotRelease`). | Test gap; covered by manual case MT-01. | Automated authorization tests. |
| AR-06 | The batch hash covers the recipe by id only, not its content. | Simplification. | Hash includes the recipe content or version. |
| AR-07 | The database triggers on `measurements` and `deviations` have no automated test (the ones on `audit_log` and `signatures` do). | Test gap; covered by manual cases MT-02 and MT-03. | Integration tests against a real database. |
| AR-08 | `reject` requires the password, but only `release` has a wrong-password test. | Test gap. | Test for both decisions. |

## 4. Revision history

| Version | Date | Change |
|---|---|---|
| 0.1 | 2026-12 | First draft |
| 0.2 | 2026-12 | Accepted risks updated after reviewing the test classes |