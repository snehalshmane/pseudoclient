---
id: story-08
type: story
title: Submission-triggered evaluation and Active outcome
parent: epic-06-decision-agent
covers: [E06-REQ-01, E06-REQ-02, E06-REQ-03, E06-REQ-05]
okrs: []
invariants: [INV-1, INV-2, INV-4, INV-5]
context: [docs/architecture.md, docs/reference/prd-decision-agent.md, docs/reference/prd-client.md]
after: [story-01]
refined: false
hitl: false
risk: high
---

# Story 08 — Submission-triggered evaluation and Active outcome

**Status:** Approved

## Story Goal

When Stage 5 submission successfully commits its immutable snapshot, evaluate the complete application against all six configured deterministic bank rules and automatically produce the all-pass Active outcome, immutable decision record, customer identifier, and customer-facing confirmation.

## Mapped AC IDs and Section 3 field references

- Decision PRD: AC-01–AC-09.
- Sections: 3.1 trigger and application inputs; 3.2 rule outcomes; 3.3 decision record; 3.4 customer outcome display.
- Client PRD: AC-08 submission success and AC-19 submitted read-only boundary.

## Exact UI & Back-end Messages

| Source | UI message | Back-end message |
| --- | --- | --- |
| Decision AC-01 | `Automated onboarding decision evaluation started.` | No explicit message specified in the PRD. |
| Decision AC-03 | `Your corporate client onboarding application has been approved and your account status is now Active.` | No explicit message specified in the PRD. |
| Decision AC-05 | `Your corporate client account is Active.` | No explicit message specified in the PRD. |
| Decision AC-02, AC-04, AC-06–AC-09 | No explicit message specified in the PRD. | No explicit message specified in the PRD. |

## Backend Tasks

- Publish an in-process `ApplicationSubmittedEvent` only after `InMemorySubmittedApplicationStore` successfully commits the submitted snapshot; include the existing `PC-EU-YYYY-NNNNNN` application reference and trigger timestamp displayed as `dd/MM/yyyy HH:mm:ss`, and reject any incoming status other than `Submitted for compliance review`.
- Add the bounded asynchronous decision evaluator and per-application guard using the existing application reference; do not create an assistant/decision session or message broker.
- Evaluate POL-01–POL-06 independently, loading only configured EU member states, prohibited NACE sectors, and sanctioned/high-risk jurisdictions; do not hardcode or infer the lists.
- Implement the deterministic pass criteria: both countries in POL-01 are EU members; applicable PEP declarations are all `No`; turnover is at most EUR 50,000,000.00; NACE code is not prohibited; no primary transaction country is listed; mandatory data/consents and verified Certificate/Identity documents exist.
- For the alternative ownership declaration, evaluate the senior managing official PEP declaration instead of beneficial owners.
- On six Pass results, generate one sequential `PC-DEC-YYYY-NNNNNN` and one `PC-CUST-YYYY-NNNNNN`; atomically attach the complete immutable record and set only the submitted application's lifecycle status to Active.
- Include the sequential `PC-DEC-YYYY-NNNNNN` record identifier, existing application reference, outcome `Active`, `Fully automated` mode, `PC-CUST-YYYY-NNNNNN` customer identifier, decision timestamp formatted `dd/MM/yyyy HH:mm:ss`, evaluation duration formatted to two decimal places and no greater than `300.00`, all six Pass results, and `Read-only` record status in the stored record.
- Implement `GET /api/onboarding/sessions/{sessionId}/decision` from the existing authenticated session context.

## Frontend Tasks

- Extend the existing confirmation view/shared store to show Submitted while the decision is in progress, then update in place to the Active outcome without reloading or changing submitted fields.
- Display the application reference, Active status, corporate customer identifier, and decision timestamp.
- Show the exact evaluation-started and Active confirmation messages above.
- Refresh/poll the decision status through the existing onboarding session API; do not create a new decision session or browser-persisted state.

## Acceptance & Edge-Case Test Checklist

- [ ] **E06-REQ-01 / AC-01:** successful Stage 5 snapshot commit triggers one evaluation immediately; failed/uncommitted submission publishes no event.
- [ ] **E06-REQ-02 / AC-02:** every evaluation records a distinct Pass/Fail result for all six rules; one failing result does not short-circuit later rules.
- [ ] **E06-REQ-02 / AC-07:** turnover exactly EUR 50,000,000.00 passes POL-03.
- [ ] **E06-REQ-02 / AC-08:** all mandatory values, both Stage 4 acknowledgements, and verified mandatory documents pass POL-06 when optional fields and Articles are omitted.
- [ ] **E06-REQ-02 / AC-09:** alternative declaration selects senior managing official PEP for POL-02; `No` passes.
- [ ] **E06-REQ-03 / AC-03–AC-04:** six Pass results atomically create one Active decision, one customer ID, one immutable all-Pass record, and release the lock.
- [ ] **E06-REQ-05 / AC-05:** authenticated active session displays Active, customer ID, and timestamp using the exact message above.
- [ ] No Active customer ID is assigned before all six Pass results are available; no rule uses Gemini.
- [ ] Submitted client fields and verified documents remain unchanged after evaluation.

## Test Tasks

- Add event integration tests proving one evaluation begins immediately after a successful submitted-snapshot commit, carries the existing application reference, incoming `Submitted for compliance review` status, and trigger timestamp displayed as `dd/MM/yyyy HH:mm:ss`, and is not published for a failed commit or unsubmitted session.
- Add evaluator tests for the all-pass boundary of each rule: both policy countries are configured EU members; all applicable PEP declarations are `No`; exactly EUR 50,000,000.00 passes POL-03; submitted NACE is absent from the configured prohibited list; no selected transaction country appears in the configured high-risk list; and all mandatory fields, both Stage 4 acknowledgements, and verified mandatory documents pass POL-06 when optional fields/Articles are omitted.
- Add decision-store tests asserting one atomic immutable Active record contains the application reference, `PC-DEC` identifier, `PC-CUST` identifier, `Fully automated` mode, timestamp format, two-decimal duration `<= 300.00`, six Pass outcomes, and `Read-only` lock status.
- Add frontend journey tests asserting pending `Submitted` transitions in place to Active and shows application reference, customer identifier, `dd/MM/yyyy HH:mm:ss` timestamp, and both exact Active UI messages without a page reload or editable submitted fields.

## Dev Agent Record

<!-- Empty until implementation begins. -->

## QA Results

<!-- Empty until verification is run. -->

## References

- parent — `docs/epics/epic-06-decision-agent.md`, Requirements
- architecture — `docs/architecture.md`, Sections 4.1–4.3, 7.3, 13.1–13.3, 13.5–13.6
- decision PRD — `docs/reference/prd-decision-agent.md`, AC-01–AC-09, Sections 3.1–3.4
- client PRD — `docs/reference/prd-client.md`, AC-08, AC-19, Section 3.7
