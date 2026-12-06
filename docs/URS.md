# User Requirement Specification (URS) – EBR Simulation

| Field | Value |
|---|---|
| Document ID | EBR-SIM-URS-001 |
| Version | 0.1 (draft) |
| System | EBR Simulation – MES for tablet manufacturing |
| Status | Simulation / portfolio project. **Not a validated system.** |

## 1. Purpose

This document defines what the system must do to replace a paper batch record for a tablet manufacturing process (sample product: Paracetamol 500 mg Tablet). Requirements are inspired by GMP, ALCOA+, GAMP 5 and 21 CFR Part 11 concepts. Compliance with any regulation is **not** claimed.

## 2. Scope

In scope: authentication, master recipes, batch execution, measurements, deviations, electronic signatures, audit trail, batch release and rejection.

Out of scope: ERP integration, equipment integration, operator UI, electronic archiving, production-grade infrastructure.

## 3. Roles

| Role | Description |
|---|---|
| OPERATOR | Executes batch steps, corrects own measurements |
| SUPERVISOR | Creates and edits draft recipes, creates batches, executes steps, reviews |
| QA | Approves recipes, closes deviations, approves signatures, releases or rejects batches |

## 4. Requirements

Priority: **M** = must, **S** = should. ALCOA+ column shows the main data-integrity principle supported.

| ID | Requirement | Priority | ALCOA+ |
|---|---|---|---|
| URS-01 | Users shall authenticate with username and password before using the system. | M | Attributable |
| URS-02 | Access to each function shall be restricted by role (OPERATOR, SUPERVISOR, QA). | M | Attributable |
| URS-03 | A master recipe shall be created and edited only in DRAFT status and only by SUPERVISOR or QA. | M | Consistent |
| URS-04 | Only QA shall be able to approve a recipe. | M | Attributable |
| URS-05 | A batch shall be created only from an approved recipe and only by SUPERVISOR. | M | Consistent |
| URS-06 | Batch steps shall be completed in the defined order. | M | Consistent |
| URS-07 | The system shall evaluate each measured value against the recipe limits on the server (WITHIN_LIMITS / OUT_OF_LIMITS). | M | Accurate |
| URS-08 | Recorded measurements shall not be changed or deleted. A correction shall be a new record referencing the original, with a mandatory reason. A measurement shall be correctable only once. | M | Original, Enduring |
| URS-09 | An OUT_OF_LIMITS measurement shall automatically open a deviation in the same transaction. Correcting the measurement shall not close the deviation. | M | Complete |
| URS-10 | Only QA shall be able to close a deviation, with a mandatory comment. A closed deviation shall not be changed or deleted. | M | Attributable |
| URS-11 | When the last step is completed, the batch shall move to PENDING_REVIEW. | M | Complete |
| URS-12 | An electronic signature shall record the signer, the meaning, the server time and a SHA-256 hash of the record content. | M | Attributable, Contemporaneous |
| URS-13 | Signing shall require re-authentication with the signer's password. A wrong password shall be rejected. The password shall not be stored or logged. | M | Attributable |
| URS-14 | Signatures shall follow the sequence PREPARED, REVIEWED, APPROVED, and each meaning shall be limited to its allowed roles. | M | Consistent |
| URS-15 | One user shall not sign the same record twice, and a meaning shall not be signed twice for the same record. | M | Attributable |
| URS-16 | Signatures shall be append-only (no update, no delete). | M | Enduring |
| URS-17 | If record content changes after a signature, the system shall detect it: the next signature shall be rejected and the verify function shall report the record as not intact. | M | Original, Accurate |
| URS-18 | Relevant actions (recipe changes, step execution, corrections, deviations, signatures, release, rejection) shall be written to an append-only audit log. | M | Attributable, Contemporaneous |
| URS-19 | QA shall be able to release a batch only if it is in PENDING_REVIEW, has all three signatures, the hash chain is intact and no deviation is open. Release shall require the password. | M | Complete |
| URS-20 | QA shall be able to reject a batch with a mandatory reason. Rejection shall require the password and be audited. | M | Attributable |

## 5. Known limitations (accepted, see risk assessment)

See `RISK_ASSESSMENT.md`, section "Accepted risks".

## 6. Revision history

| Version | Date | Change |
|---|---|---|
| 0.1 | 2026-12 | First draft derived from the implemented behavior |