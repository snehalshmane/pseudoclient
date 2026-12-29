# Epic 1 — Client Gap Completion & Assistant Integration Hooks

**Status:** Approved

## Outcome

Complete the architecture-identified client lifecycle gaps and establish the shared session hooks required by the assistant. Existing five-stage behavior and all client PRD messages remain unchanged.

## Requirements

- **E01-REQ-01 — Guard one session lifecycle:** the system shall require an active authenticated onboarding session for client and assistant access, using the existing session ID and no separate authentication or assistant session.
- **E01-REQ-02 — Destroy active session data:** when a session is signed out or expires, the system shall remove client and assistant state, transcript, consent, overwrite requests, uploaded files, and temporary files.
- **E01-REQ-03 — Keep submitted snapshots in memory:** when an application is submitted, the system shall retain a separate read-only compliance snapshot without persisting it through H2/JPA.
- **E01-REQ-04 — Synchronize live state:** when a client or assistant mutation succeeds, the system shall publish the complete updated session to the shared frontend store and refresh state on back navigation.
- **E01-REQ-05 — Expose assistant integration hooks:** the system shall track assistant-filled canonical fields, clear a marker on manual edit, prevent an eleventh owner in the UI, and expose Stage 5 slots for carried-forward verified documents.
- **E01-REQ-06 — Preserve client submission guarantees:** the system shall retain the existing per-session duplicate-submission guard, retryable session contents on temporary failure, submitted read-only behavior, and blank new-application flow.

## Invariants & Boundaries

- **INV-1 — One session key:** `OnboardingSession.sessionId` remains the only client/assistant session identifier.
- **INV-2 — No draft persistence:** active client and assistant state remains in process memory and is never written to browser storage.
- **INV-3 — Submitted snapshot isolation:** a submitted compliance snapshot is read-only and is not copied into a new active session.
- Do not add an authentication provider, credentials, cookies, JWT, Spring Security, or HttpSession.
- Preserve existing client request names, validation thresholds, UI messages, and backend messages verbatim.

## Stories

- [Story 01 — Unified session lifecycle and client gap closure](../stories/story-01-session-lifecycle-client-gaps.md)
- [Story 02 — Shared client state and assistant-filled hooks](../stories/story-02-shared-state-assistant-hooks.md)

## Done when

- Client and assistant access use the active session guard; sign-out and expiry destroy session files and state.
- Submitted snapshots are in-memory and read-only; duplicate submission and retry guarantees remain intact.
- Back navigation and assistant updates converge on the same live session snapshot.
- All 19 assistant field markers, manual marker clearing, Stage 3 owner limit, and Stage 5 carry-over slots are supported without changing Stage 4 consent.
- The client regressions mapped to these stories pass end-to-end.

## References

- client PRD — `docs/reference/prd-client.md`, Sections 2–3
- assistant PRD — `docs/reference/prd-assistant.md`, AC-16, AC-20–AC-21
- architecture — `docs/architecture.md`, Sections 3–4, 7, 10–11
