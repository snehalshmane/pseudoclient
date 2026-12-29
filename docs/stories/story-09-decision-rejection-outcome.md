---
id: story-09
type: story
title: Policy rejection and complete rule reasons
parent: epic-06-decision-agent
covers: [E06-REQ-02, E06-REQ-03, E06-REQ-05]
okrs: []
invariants: [INV-1, INV-2, INV-4, INV-5]
context: [docs/architecture.md, docs/reference/prd-decision-agent.md]
after: [story-08]
refined: false
hitl: false
risk: high
---

# Story 09 — Policy rejection and complete rule reasons

**Status:** Ready for Review

## Story Goal

For any submitted application failing one or more bank policy rules, automatically commit a single immutable Rejected decision, generate no corporate customer identifier, retain every rule result and plain-language failure reason, and display all failed reasons to the authenticated customer.

## Mapped AC IDs and Section 3 field references

- Decision PRD: AC-02, AC-09–AC-18.
- Sections: 3.1 submitted snapshot inputs; 3.2 all six rule IDs/results/reasons; 3.3 immutable record; 3.4 rejection display.

## Exact UI & Back-end Messages

| Source | UI message | Back-end message |
| --- | --- | --- |
| Decision AC-10, AC-11 | `Your corporate client onboarding application has been rejected because it did not meet bank onboarding policy rules.` | `Application rejected under automated policy rule POL-01.` |
| Decision AC-12, AC-13 | `Your corporate client onboarding application has been rejected because it did not meet bank onboarding policy rules.` | `Application rejected under automated policy rule POL-02.` |
| Decision AC-14 | `Your corporate client onboarding application has been rejected because it did not meet bank onboarding policy rules.` | `Application rejected under automated policy rule POL-03.` |
| Decision AC-15 | `Your corporate client onboarding application has been rejected because it did not meet bank onboarding policy rules.` | `Application rejected under automated policy rule POL-04.` |
| Decision AC-16 | `Your corporate client onboarding application has been rejected because it did not meet bank onboarding policy rules.` | `Application rejected under automated policy rule POL-05.` |
| Decision AC-17 | `Your corporate client onboarding application has been rejected because it did not meet bank onboarding policy rules.` | `Application rejected under automated policy rule POL-06.` |
| Decision AC-18 | `Your corporate client onboarding application has been rejected. Review the listed policy reasons.` | `Application rejected on multiple automated policy rules.` |
| Decision AC-02, AC-09 | No explicit message specified in the PRD. | No explicit message specified in the PRD. |

## Backend Tasks

- Extend the shared evaluator from Story 08 to retain all six rule outcomes and never stop after the first failure.
- Implement POL-01 failure reasons for incorporation and registered-office countries independently.
- Implement POL-02 failure for any beneficial owner PEP `Yes`, or for senior managing official PEP `Yes` when the alternative declaration is selected.
- Implement POL-03 failure only when turnover exceeds EUR 50,000,000.00, including the threshold in its plain-language reason.
- Implement POL-04 against canonical NACE Rev. 2.1 codes in configured prohibited-sector data.
- Implement POL-05 to report every primary transaction country present in configured sanctioned/high-risk jurisdiction data.
- Implement POL-06 to identify missing mandatory fields, Stage 4 acknowledgements, and required verified Certificate/Identity documents; do not fail for omitted optional fields or Articles.
- If any rule fails, atomically store all six outcomes and every failed rule reason, set lifecycle status to Rejected, and generate no customer identifier.

## Frontend Tasks

- Render Rejected status with the decision timestamp and every failed rule identifier/reason from the read-only result.
- Use the exact generic rejection message for a single rule failure and exact multiple-reasons message for multiple failures.
- Keep submitted snapshot and decision display read-only; do not show a corporate customer identifier for Rejected.
- Update the same shared application state without page reload.

## Acceptance & Edge-Case Test Checklist

- [x] **E06-REQ-02 / AC-10–AC-17:** each individual failure maps to the specified POL rule and its exact backend message; status becomes Rejected and no customer ID is generated.
- [x] POL-01 checks incorporation and registered-office country separately and identifies the failing country.
- [x] POL-02 checks all beneficial owners, or only the senior managing official when the alternative declaration is selected.
- [x] POL-03 rejects only a value greater than EUR 50,000,000.00; exactly the ceiling passes.
- [x] POL-04 compares canonical NACE codes; POL-05 reports all offending transaction countries.
- [x] POL-06 reports each missing mandatory item and does not penalize omitted optional data or Articles.
- [x] **E06-REQ-03 / AC-18:** two or more failed rules appear together in the immutable record and UI, with all failure reasons; status is Rejected and no customer ID exists.
- [x] Every evaluation retains six outcomes, including Pass outcomes for rules that did not fail.
- [x] No policy list is hardcoded or substituted when configured data is missing; Story 10 handles that abort path.

## Test Tasks

- Add evaluator tests for each individual rejection: POL-01 separately identifies an out-of-list incorporation or registered-office country; POL-02 rejects a beneficial-owner PEP `Yes` or the senior-official PEP `Yes` for the alternative declaration; POL-03 rejects only values greater than EUR 50,000,000.00 and reports that threshold; POL-04 rejects a canonical prohibited NACE Rev. 2.1 code; POL-05 reports every selected sanctioned/high-risk country; POL-06 names each missing mandatory field, Stage 4 acknowledgement, or verified mandatory document.
- For each individual failure, assert all six rule outcomes are stored, the matching rule is `Fail`, the other rules are still evaluated, the status becomes Rejected, no `PC-CUST-YYYY-NNNNNN` is assigned, and the exact PRD back-end message is returned.
- Assert every Rejected record uses the Section 3.3 schema: sequential `PC-DEC-YYYY-NNNNNN`, existing `PC-EU-YYYY-NNNNNN` reference, `Rejected` outcome, `Fully automated` mode, no customer identifier, timestamp `dd/MM/yyyy HH:mm:ss`, duration to two decimal places and at most `300.00`, six read-only outcomes, and `Read-only` record status.
- Add multi-failure tests proving every failed rule and plain-language reason is retained and displayed, with the exact multiple-reasons UI/back-end messages; verify a single failure uses the generic rejection UI message.
- Add read-only outcome UI tests for application reference, Rejected status, decision timestamp formatted `dd/MM/yyyy HH:mm:ss`, every failed rule identifier/reason, absence of a customer identifier, and no page reload or editable submitted fields.

## Dev Agent Record

### Implementation Summary

- Added `DecisionMessages` single-rule/multi-rule Rejected UI and back-end constants and mapping helpers, and extended `DecisionOutcomeResponse` with nullable `uiMessage`/`backendMessage` plus `uiMessage` selection for Active and Rejected payloads.
- Added `DecisionRecord.rejected(...)` factory and constructor invariants (Rejected requires at least one `Fail` outcome and `corporateCustomerIdentifier == null`); `DecisionEvaluationService` now commits an immutable `Rejected` record via `InMemorySubmittedApplicationStore.commitDecision` (sequential `PC-DEC-YYYY-NNNNNN`, all six `RuleOutcome` entries, `Read-only` lock, lifecycle status `Rejected`), never calls `CorporateCustomerIdGenerator`, logs the exact back-end message, and releases the concurrency lock on completion.
- `ConfirmationView` now renders Active, Rejected, and pending states from the shared decision signal: Rejected shows status `Rejected`, `dd/MM/yyyy HH:mm:ss` decision timestamp, exact generic/multi rejection UI message, `Rejection policy reasons` list (every failed rule ID, name, and reason), unchanged read-only application `<dl>`, no `Corporate customer identifier` row, no `Automated onboarding decision evaluation started.` banner, and no editable controls. `onboarding-wizard` existing polling stops on any committed `decision` (`Rejected` included) without page reload.

### Files Changed

- Backend: `DecisionMessages.java` (new), `DecisionRecord.java`, `DecisionEvaluationService.java`, `dto/DecisionOutcomeResponse.java`, `DecisionEvaluationServiceTest.java`, `DecisionRejectionIntegrationTest.java` (new), `service/OnboardingServiceSubmissionEventTest.java` (pre-existing stale `InMemoryOnboardingSessionStore` constructor fix).
- Frontend: `core/models/onboarding.models.ts`, `confirmation-view.ts/.html/.scss`, `confirmation-view.spec.ts`, `onboarding-wizard.spec.ts` (pre-existing mock/typing drift fixes), `app.spec.ts` (pre-existing `provideHttpClient` provider), `assistant-drawer.spec.ts` (pre-existing `HttpErrorResponse` mock fix).

### Verification

- `mvn -f backend/pom.xml test` -> 57 tests, 0 failures, BUILD SUCCESS.
- `cd frontend && npx ng test --watch=false --browsers=ChromeHeadless` -> 21 SUCCESS.
- `cd frontend && npx ng build` -> build succeeded.

## QA Results

<!-- Empty until verification is run. -->

## References

- parent — `docs/epics/epic-06-decision-agent.md`, Requirements
- architecture — `docs/architecture.md`, Sections 13.1–13.3, 13.5
- decision PRD — `docs/reference/prd-decision-agent.md`, AC-02, AC-09–AC-18, Sections 3.1–3.4
