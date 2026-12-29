---
id: story-01
type: story
title: Unified session lifecycle and client gap closure
parent: epic-01-client-gap-completion
covers: [E01-REQ-01, E01-REQ-02, E01-REQ-03, E01-REQ-04, E01-REQ-06]
okrs: []
invariants: [INV-1, INV-2, INV-3]
context: [docs/architecture.md, docs/reference/prd-client.md, docs/reference/prd-assistant.md]
after: []
refined: false
hitl: false
risk: high
---

# Story 01 — Unified session lifecycle and client gap closure

**Status:** Approved

## Story Goal

Close the lifecycle gaps in the existing five-stage onboarding flow while preserving its client contracts: guard access through the existing session lifecycle, destroy all active data and files on sign-out/expiry, refresh state on back navigation, and retain submitted snapshots in memory only.

## Mapped AC IDs and Section 3 field references

- Client PRD: AC-08–AC-09, AC-16–AC-19, AC-45–AC-46; existing client flow AC-01–AC-07 remains a regression boundary.
- Assistant PRD: AC-20–AC-21.
- Sections: client PRD 3.1–3.7; assistant PRD 3.1–3.4.

## Exact UI & Back-end Messages

| Source | UI message | Back-end message |
| --- | --- | --- |
| Client AC-18 | `Authentication is required before starting corporate client onboarding.` | `Unauthenticated access to onboarding portal rejected.` |
| Client AC-19 | `Submitted applications are read-only and cannot be modified.` | `Modification blocked on read-only submitted application.` |
| Client AC-45 | `Submission failed due to a temporary system error. Retry submitting the application.` | `Application submission failed during system processing.` |
| Client AC-46 | `Submission is already in progress. Wait for confirmation.` | `Duplicate onboarding submission attempt blocked.` |
| Assistant AC-20 | No explicit message specified in the PRD. | No explicit message specified in the PRD. |
| Assistant AC-21 | `Authentication is required before using the onboarding assistant.` | `Unauthenticated access to onboarding assistant rejected.` |

## Backend Tasks

- Add the `authenticatedOnEntry` guard to the existing `OnboardingSession` lifecycle and require it for `/api/onboarding/**` and `/api/assistant/**` access. Do not implement a separate authentication system.
- Replace submitted-snapshot JPA persistence with an in-memory read-only submitted-application store; preserve one reference per successful submission and keep submission failure retryable.
- Route DELETE and scheduled expiry through one session-destruction path that invalidates the session, removes assistant state and transcript, and deletes that session's uploaded and temporary files.
- Preserve the existing per-session duplicate-submission lock and submitted-session read-only rejection.
- Keep the submitted snapshot isolated when a new blank Stage 1 session is created.

## Frontend Tasks

- Keep the session ID in the existing in-memory store only; deny wizard/assistant access when no active authenticated session is available.
- On back navigation, refresh the unified session before rendering the previous stage and patch the current form from that response.
- On sign-out, clear the shared session and assistant signals after the backend destruction request; clear the local state even when the request fails, while presenting the backend failure rather than a success-shaped result.
- Starting a new application must create a blank Stage 1 session while leaving any submitted snapshot read-only.

## Acceptance & Edge-Case Test Checklist

- [ ] **Client AC-01:** authenticated session creation renders Stage 1, all five progress steps, and no backwards navigation.
- [ ] **Client AC-02:** valid mandatory Stage 1 values persist in the active session without draft storage and advance to Stage 2.
- [ ] **Client AC-03:** valid mandatory Stage 2 values persist in the active session without draft storage and advance to Stage 3.
- [ ] **Client AC-08:** valid submission with both mandatory documents completes within 5 seconds and shows the exact reference format, submitted status, `dd/MM/yyyy HH:mm:ss` timestamp, read-only state, and all Section 3.7 summaries.
- [ ] **Client AC-09:** Back from each of Stages 2–5 displays the immediately preceding stage with the latest saved values and no draft persistence.
- [ ] **Client AC-16:** starting a new application after submission shows a blank Stage 1 while the prior submitted snapshot remains read-only.
- [ ] **Client AC-17 / Assistant AC-20:** signing out of an unsubmitted session discards client and assistant values, consent flags, transcript, overwrite requests, uploaded files, and temporary files.
- [ ] **Client AC-18:** unauthenticated access displays no onboarding fields and returns UI `Authentication is required before starting corporate client onboarding.` and back-end `Unauthenticated access to onboarding portal rejected.`
- [ ] **Client AC-19:** mutation of a submitted field or document leaves the snapshot unchanged and returns UI `Submitted applications are read-only and cannot be modified.` and back-end `Modification blocked on read-only submitted application.`
- [ ] **Client AC-45:** a simulated temporary submission failure creates no reference, preserves retryable session data, and returns UI `Submission failed due to a temporary system error. Retry submitting the application.` and back-end `Application submission failed during system processing.`
- [ ] **Client AC-46:** two overlapping submission attempts create exactly one reference; the duplicate attempt returns UI `Submission is already in progress. Wait for confirmation.` and back-end `Duplicate onboarding submission attempt blocked.`
- [ ] **Assistant AC-21:** unauthenticated drawer open is denied without displaying assistant fields and returns UI `Authentication is required before using the onboarding assistant.` and back-end `Unauthenticated access to onboarding assistant rejected.`
- [ ] **E01-REQ-01 / Client AC-18 / Assistant AC-21:** unauthenticated entry and assistant access are denied; valid access uses the same session ID.
- [ ] **E01-REQ-02 / Assistant AC-20:** sign-out removes client and assistant session state, transcript, consent, overwrite requests, and session files; expiry invokes identical cleanup.
- [ ] **E01-REQ-03 / Client AC-08 / AC-16:** a successful submission remains queryable as a read-only in-memory snapshot; a new application starts blank; no submitted record is written to H2/JPA.
- [ ] **E01-REQ-04 / Client AC-09:** after a mutation followed by Back, the prior stage shows the latest session values.
- [ ] **E01-REQ-06 / Client AC-19 / AC-45 / AC-46:** submitted mutation is rejected; temporary submission failure retains retry data and creates no reference; concurrent submit attempts produce exactly one reference.
- [ ] Existing five-stage navigation, mandatory document checks, confirmation fields, and client messages remain unchanged.
- [ ] No active state is written to `localStorage` or `sessionStorage`.

## Test Tasks

- Add backend integration coverage for authenticated session creation/access, expiry and sign-out cleanup, submitted snapshot isolation, submission retry, and the per-session duplicate-submission lock.
- Add frontend journey coverage for session startup, Stage 1–5 Back navigation, confirmation rendering, starting a blank application, and sign-out cleanup/error handling.
- Exercise the client and assistant endpoints through the existing `OnboardingSession.sessionId`; assert no parallel assistant session or draft persistence is introduced.

## Dev Agent Record

<!-- Empty until implementation begins. -->

## QA Results

<!-- Empty until verification is run. -->

## References

- parent — `docs/epics/epic-01-client-gap-completion.md`, Requirements
- architecture — `docs/architecture.md`, Sections 3.1–3.5, 4.2–4.4, 5.2, 7, 10–11
- client PRD — `docs/reference/prd-client.md`, AC-08–AC-09, AC-16–AC-19, AC-45–AC-46
- assistant PRD — `docs/reference/prd-assistant.md`, AC-20–AC-21
