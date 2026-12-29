---
id: story-10
type: story
title: Evaluation safety, idempotency, and decision access
parent: epic-06-decision-agent
covers: [E06-REQ-01, E06-REQ-04, E06-REQ-05]
okrs: []
invariants: [INV-1, INV-3, INV-4, INV-5]
context: [docs/architecture.md, docs/reference/prd-decision-agent.md]
after: [story-08, story-09]
refined: false
hitl: false
risk: high
---

# Story 10 — Evaluation safety, idempotency, and decision access

**Status:** Ready for Review

## Story Goal

Make the decision lifecycle safe under timeout, infrastructure/reference-data failure, duplicate events, already-decided applications, and read-only access. Keep the application Submitted with no partial decision whenever evaluation cannot complete atomically.

## Mapped AC IDs and Section 3 field references

- Decision PRD: AC-04, AC-06, AC-19–AC-27.
- Sections: 3.1 trigger status and existing application reference; 3.3 immutable decision record/duration/lock; 3.4 read-only outcome fields.

## Exact UI & Back-end Messages

| Source | UI message | Back-end message |
| --- | --- | --- |
| Decision AC-20 | `Automated onboarding decision evaluation exceeded the 5-minute time limit. Application remains Submitted for compliance review.` | `Onboarding decision evaluation timed out after 300 seconds.` |
| Decision AC-21 | `Automated onboarding decision evaluation failed due to a temporary system error. Application remains Submitted for compliance review.` | `Onboarding decision evaluation failed due to system error.` |
| Decision AC-22 | `Required bank policy reference lists are unavailable. Application remains Submitted for compliance review.` | `Bank policy reference list unavailable during evaluation.` |
| Decision AC-23 | `Onboarding decision evaluation is already in progress for the application.` | `Duplicate concurrent onboarding decision trigger blocked.` |
| Decision AC-24 | `The onboarding application has already been decided as Active.` | `Decision trigger ignored for already Active application.` |
| Decision AC-25 | `The onboarding application has already been decided as Rejected.` | `Decision trigger ignored for already Rejected application.` |
| Decision AC-26 | `Completed onboarding decision records are read-only and cannot be modified.` | `Modification blocked on read-only Active decision record.` |
| Decision AC-27 | `Completed onboarding decision records are read-only and cannot be modified.` | `Modification blocked on read-only Rejected decision record.` |
| Decision AC-04, AC-06, AC-19 | No explicit message specified in the PRD. | No explicit message specified in the PRD. |

## Backend Tasks

- Start the evaluation timer at successful Stage 5 submission and cover rule execution, record construction, and atomic store transition; enforce a 300.00-second maximum.
- Use one per-application `AtomicBoolean`; suppress a duplicate in-flight event without interrupting the first evaluation. Check existing decision/status before acquiring work for an already Active or Rejected application.
- On timeout, cancel/interupt evaluation, discard uncommitted rule results, retain Submitted status, create no decision record/customer ID, and release the lock in `finally`.
- Map temporary system failures to the prescribed failure result with the same no-partial-commit behavior.
- Validate all three required bank policy lists before completing evaluation; if any is missing/unavailable, abort with the distinct prescribed reference-list error and release the lock. Never invent or fall back to another list.
- Keep completed Active and Rejected decision records and all per-rule outcomes immutable; reject mutation using outcome-specific backend messages.
- Store submitted snapshot and decision aggregate in memory only. Do not claim durable delivery, restart-safe identifiers, or persisted result retrieval.
- Provide decision lookup through the active existing `sessionId`. Do not authorize solely by application reference; post-sign-out/re-entry lookup remains dependent on the existing authenticated owner context.

## Frontend Tasks

- Show Submitted while evaluation is pending; expose `Evaluating` only as transient UI state, not as a decision record or submitted-status change.
- Poll/refresh `/api/onboarding/sessions/{sessionId}/decision` and update the existing confirmation view/shared store in place.
- Display the exact timeout, system failure, unavailable-list, duplicate-trigger, already-decided, and read-only messages above.
- Keep Active and Rejected outcomes read-only; do not expose a decision session or treat the application reference as an authorization credential.

## Acceptance & Edge-Case Test Checklist

- [x] **E06-REQ-04 / AC-06, AC-20:** the complete evaluation is measured from successful submission, never exceeds 300.00 seconds, and timeout creates no partial record/customer ID and leaves Submitted unchanged.
- [x] **E06-REQ-04 / AC-21:** temporary failure preserves Submitted state and creates no partial record/customer ID.
- [x] **E06-REQ-04 / AC-22:** unavailable EU, prohibited-sector, or sanctioned/high-risk list aborts distinctly, leaves Submitted unchanged, and creates no identifier or record.
- [x] **E06-REQ-04 / AC-23:** concurrent duplicate event is ignored while the first evaluation continues and produces exactly one decision record.
- [x] **E06-REQ-04 / AC-24–AC-25:** duplicate event for completed Active or Rejected state does not alter status, identifier, or record.
- [x] **E06-REQ-05 / AC-26–AC-27:** mutation of Active and Rejected decision records is rejected with the matching exact backend message; record and outcomes remain unchanged.
- [x] **E06-REQ-01 / AC-19:** navigating/editing an unsubmitted session creates no event, decision record, or customer identifier.
- [x] **E06-REQ-05:** pending state and final outcome update through the existing session without page reload; application reference alone grants no access.
- [x] Every timeout, exception, missing-list, duplicate, and completed outcome releases or preserves the per-application lock according to whether the original evaluation is still running.

## Test Tasks

- [x] Add asynchronous evaluator tests with controllable execution for the 300.00-second timeout, system exception, and each required reference-list outage; assert `Submitted` remains unchanged, no partial record/customer ID is visible, the exact message pair is returned, and the lock is released for retry.
- [x] Add concurrency/idempotency tests proving two simultaneous events for one application run one evaluation, while distinct application references do not share a global lock; replays after Active and Rejected produce no mutation or second identifier.
- [x] Add authorization tests proving decision reads use the existing authenticated `sessionId`, an application reference alone does not grant access, and no new decision session/authentication mechanism exists.
- [x] Add read-only API tests that attempt to modify Active and Rejected outcome, identifier, rule results, and reasons; verify unchanged records and the exact outcome-specific back-end message.
- [x] Add frontend tests for pending-to-result polling in the existing confirmation view, transient `Evaluating` without changing the submitted status, retry/error presentation, and exact timeout, failure, list-unavailable, duplicate, already-decided, and read-only messages.

## Dev Agent Record

### Implementation Summary

- Finished the remaining Story 10 safety and access behavior while preserving the completed Stories 8 and 9 implementation.
- Updated the evaluator result contract and tests to verify exact timeout, system-failure, reference-list, duplicate, already-decided, and read-only outcomes.
- Added terminal failure presentation in the confirmation view and stopped polling after a terminal `Failed` response.

### Verification

- Backend: `cd backend && mvn test -q` passed.
- Frontend: `cd frontend && npm test -- --watch=false --browsers=ChromeHeadless` passed with 23 tests.
- Live HTTP verification was not required for this update.

## QA Results

<!-- Empty until verification is run. -->

## References

- parent — `docs/epics/epic-06-decision-agent.md`, Requirements
- architecture — `docs/architecture.md`, Sections 4.1–4.3, 7.3, 10, 13.1, 13.3–13.6
- decision PRD — `docs/reference/prd-decision-agent.md`, AC-04, AC-06, AC-19–AC-27, Sections 3.1, 3.3–3.4
