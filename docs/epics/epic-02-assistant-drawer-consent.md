# Epic 2 — Persistent Assistant Drawer & Isolated In-Session GDPR Consent

**Status:** Approved

## Outcome

Provide a root-mounted assistant drawer that stays available across stages 1–5 and retains its state within the active session. Gate the first assistant upload on the assistant-specific privacy notice and extraction consent, isolated from Stage 4 acknowledgements; disclose Gemini as the third-party processor receiving bounded locally extracted document text.

## Requirements

- **E02-REQ-01 — Retain drawer state:** the user shall open, minimise, close, and reopen the root-mounted drawer on any active stage without changing the current stage or losing assistant session state.
- **E02-REQ-02 — Require isolated assistant consent:** the system shall record both assistant consent flags in the active session and require both before the first extraction upload.
- **E02-REQ-03 — Keep Stage 4 consent independent:** assistant consent shall never set, satisfy, or replace either mandatory Stage 4 GDPR acknowledgement.
- **E02-REQ-04 — Disclose text processing:** before upload consent, the in-assistant privacy notice shall disclose that bounded normalized text extracted locally from the uploaded document is sent to Gemini for classification and field mapping.

## Invariants & Boundaries

- **INV-1 — One session key:** assistant state belongs to the existing onboarding session.
- **INV-2 — No draft persistence:** drawer, transcript, and consent state are session-only.
- **INV-3 — Consent separation:** assistant consent and Stage 4 consent remain separate fields and validation paths.
- **INV-4 — Limited processor disclosure:** Gemini receives only consented, bounded normalized document text and the allowlisted schema; no raw document bytes, transcript, authentication material, or unrelated onboarding fields are sent.
- Provider-side retention, logging, and training settings must align with the in-assistant privacy notice and bootcamp privacy constraints.
- Do not introduce a separate assistant identity, session, or authentication mechanism.

## Stories

- [Story 03 — Persistent assistant drawer and isolated consent](../stories/story-03-assistant-drawer-consent.md)

## Done when

- The drawer is mounted at the application root, retains Open/Minimised/Closed state and session data across stages 1–5, and does not navigate the wizard.
- Both assistant acknowledgements are required before upload and retained for the session; subsequent uploads do not repeat consent.
- The notice discloses Gemini text processing before consent, and the configured Gemini product settings align with that disclosure.
- Stage 4 remains blocked until its own two acknowledgements are selected.
- AC-01–AC-03, AC-08–AC-11, and AC-22–AC-24 pass through the UI and API.

## References

- assistant PRD — `docs/reference/prd-assistant.md`, AC-01–AC-03, AC-08–AC-11, AC-22–AC-24, Sections 3.1–3.2
- client PRD — `docs/reference/prd-client.md`, AC-36–AC-40, Section 3.5
- architecture — `docs/architecture.md`, Sections 4, 5.2, 5.4, 5.8, 6
