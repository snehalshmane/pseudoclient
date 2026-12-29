# Epic 6 — Automatic Post-Submission Onboarding Decision

**Status:** Approved

## Outcome

Evaluate every submitted application automatically against all six configured bank policy rules, commit one immutable Active or Rejected decision to the submitted snapshot, and display the result through the existing authenticated application session. This evaluator is deterministic and does not use Gemini.

## Requirements

- **E06-REQ-01 — Trigger only after submission:** after the submitted snapshot is committed, the system shall publish one in-process decision event using the existing application reference; an unsubmitted session shall never start evaluation.
- **E06-REQ-02 — Evaluate all rules:** the evaluator shall run POL-01 through POL-06 independently against the immutable submitted snapshot and configured bank reference lists without short-circuiting, retaining a Pass/Fail outcome for every rule.
- **E06-REQ-03 — Commit one final outcome atomically:** the system shall atomically store a complete immutable decision record and update only submitted-application lifecycle status to Active or Rejected; only Active receives a `PC-CUST-YYYY-NNNNNN` identifier.
- **E06-REQ-04 — Bound and deduplicate evaluation:** the system shall enforce a 300.00-second per-application limit and concurrency guard, ignore duplicate triggers, and leave the application Submitted without partial record or customer ID on timeout, system failure, or required-list unavailability.
- **E06-REQ-05 — Show read-only result:** the system shall expose the pending state and completed decision through the existing authenticated session and display Active details or every Rejected reason without changing submitted fields.

## Invariants & Boundaries

- **INV-1 — Submitted snapshot isolation:** decision evaluation reads an immutable copy and may update only the submitted application's lifecycle status and decision aggregate; it never writes client fields, assistant consent, transcript, or extraction metadata.
- **INV-2 — Deterministic policy:** all six rules are fixed PRD rules using configured bank reference lists; do not use Gemini or invent, infer, or silently substitute reference-list contents.
- **INV-3 — One outcome per application:** one per-application lock and idempotent application-reference handling prevent duplicate records or identifiers.
- **INV-4 — Atomic final state:** Active/Rejected status, immutable record, six rule results, and customer ID when applicable are committed together; no partial result is visible.
- **INV-5 — Existing identity boundary:** do not add a decision session ID, authentication mechanism, or treat application reference as an authorization secret.
- In-memory records and sequential identifiers are process-lifetime only; durable event delivery, restart-safe IDs, and persistent storage are outside the current prototype.
- Until an existing authenticated owner context is available, expose outcomes only through the active existing `sessionId`; post-sign-out/re-entry retrieval requires that existing identity integration.

## Stories

- [Epic 6 demo guide](epic-06-demo-guide.md)
- [Story 08 — Submission-triggered evaluation and Active outcome](../stories/story-08-decision-active-outcome.md)
- [Story 09 — Policy rejection and complete rule reasons](../stories/story-09-decision-rejection-outcome.md)
- [Story 10 — Evaluation safety, idempotency, and decision access](../stories/story-10-decision-safety-and-access.md)

## Done when

- A successfully committed Stage 5 submission automatically starts one bounded evaluation; unsubmitted sessions remain inactive.
- All six rules run independently and every completed record contains all six results and failure reasons.
- All-pass applications transition to Active with one customer ID; one-or-more-fail applications transition to Rejected without a customer ID.
- A complete immutable decision record and application status are committed atomically; failures, timeout, and missing reference lists leave Submitted unchanged.
- The authenticated existing session displays pending, Active, or Rejected status without page reload and cannot modify decision records.
- Every Decision PRD AC-01–AC-27 and Sections 3.1–3.4 is mapped in `docs/epics/epic-index.md`.

## References

- decision PRD — `docs/reference/prd-decision-agent.md`, AC-01–AC-27, Sections 3.1–3.4
- architecture — `docs/architecture.md`, Sections 4.1–4.3, 7.3, 10, 13–14
- client PRD — `docs/reference/prd-client.md`, AC-08, AC-16, AC-19, Sections 3.5–3.7
