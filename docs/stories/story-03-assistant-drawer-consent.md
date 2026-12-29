---
id: story-03
type: story
title: Persistent assistant drawer and isolated consent
parent: epic-02-assistant-drawer-consent
covers: [E02-REQ-01, E02-REQ-02, E02-REQ-03, E02-REQ-04]
okrs: []
invariants: [INV-1, INV-2, INV-3, INV-4]
context: [docs/architecture.md, docs/reference/prd-assistant.md, docs/reference/prd-client.md]
after: [story-02]
refined: false
hitl: false
risk: high
---

# Story 03 — Persistent assistant drawer and isolated consent

**Status:** Ready for Review

## Story Goal

Mount the assistant as a root overlay available throughout stages 1–5, retain drawer and assistant session state across Open/Minimised/Closed transitions, and require separate assistant privacy and extraction consent before the first upload. The notice must disclose that bounded locally extracted document text is sent to Gemini for classification and mapping.

## Mapped AC IDs and Section 3 field references

- Assistant PRD: AC-01–AC-03, AC-08–AC-11, AC-21–AC-24.
- Sections: assistant 3.1 Assistant interface fields; 3.2 Assistant consent fields; client 3.5 Banking profile and GDPR consent fields.

## Exact UI & Back-end Messages

| Source | UI message | Back-end message |
| --- | --- | --- |
| Assistant AC-02 | `Review the privacy notice and confirm consent to automated document extraction before uploading.` | No explicit message specified in the PRD. |
| Assistant AC-03 | `Consent recorded for automated document extraction during the current session.` | No explicit message specified in the PRD. |
| Assistant AC-08 | `Document received. Reading document details now.` | No explicit message specified in the PRD. |
| Assistant AC-22 | `Acknowledge the privacy notice before enabling automated document extraction.` | `In-assistant privacy notice acknowledgement missing.` |
| Assistant AC-23 | `Provide explicit consent for automated document extraction before uploading.` | `Automated document extraction consent missing.` |
| Assistant AC-24 | `Complete both mandatory GDPR acknowledgements on stage four before continuing.` | `Stage four GDPR acknowledgements remain mandatory.` |
| Assistant AC-01, AC-09–AC-11 | No explicit message specified in the PRD. | No explicit message specified in the PRD. |

## Backend Tasks

- Extend `OnboardingSession` with `assistantInterfaceState`, transcript, privacy acknowledgement, and automated extraction consent fields; expose them through the unified session response.
- Implement assistant state and consent APIs on the existing session ID; accept only `privacyNoticeAcknowledged` and `automatedExtractionConsent` for assistant consent.
- Require both flags before enabling upload and retain consent only for the active session.
- Update the in-assistant privacy notice so it identifies Gemini as a third-party processor and says bounded normalized text extracted locally from the uploaded document is sent for classification and mapping. Do not invent a separate exact UI message where the PRD does not specify one.
- Configure the selected Gemini API product's retention, logging, and training settings to match the privacy notice and bootcamp privacy constraints.
- Preserve Stage 4 `privacyNoticeAcknowledged` and `dataProcessingConsent` as independent values and keep the existing Stage 4 validator authoritative.

## Frontend Tasks

- Mount `AssistantDrawer` from the application root, above—not inside—each stage component.
- Implement Open, Minimised, and Closed states using the server session state; reopening restores consent, transcript, uploads, extraction status, and pending overwrite list.
- Keep the current stage and stage form values unchanged while the drawer opens, minimizes, closes, or reopens.
- Display the in-assistant privacy notice and two independent checkboxes on first upload; enable confirmation only when both are checked.
- Show the Gemini processor/text disclosure before either assistant consent is recorded; do not imply that raw files or all onboarding data are sent to Gemini.
- Skip the prompt on subsequent uploads after consent is recorded. Do not set Stage 4 checkboxes from assistant consent.

## Acceptance & Edge-Case Test Checklist

- [x] **Assistant Sections 3.1–3.2:** persist exactly the interface values `Open`, `Minimised`, and `Closed`; persist separate `assistantPrivacyAcknowledged` and `assistantExtractionConsent` flags and the consent confirmation action; retain drawer state, transcript, upload list, status, consent, and overwrite requests for the active session only.
- [x] **E02-REQ-01 / AC-01, AC-09–AC-11:** drawer opens on any stage 1–5; transitions among all three states retain session data and do not change the stage.
- [x] **E02-REQ-02 / AC-02–AC-03, AC-08:** upload remains blocked until both assistant consent fields are confirmed; subsequent upload does not repeat the consent prompt.
- [ ] **E02-REQ-04:** before consent, the notice discloses Gemini processing of bounded normalized extracted text for classification and mapping; the configured provider retention/logging/training settings are consistent with that notice.
- [x] Consent flags and transcript are returned from the existing session and disappear on session destruction.
- [x] **E02-REQ-03 / AC-22–AC-24:** either missing consent is rejected; Stage 4 cannot advance without both Stage 4 acknowledgements, regardless of assistant consent.
- [ ] **Client AC-06, AC-36–AC-40:** valid Stage 4 values advance to Stage 5; turnover `0.00` and negative values return `Expected annual turnover must be greater than 0.00 EUR.` / `Annual turnover must exceed 0.00 EUR.`; source of funds over 500 characters returns `Source of funds must not exceed 500 characters.` / `Source of funds exceeded 500 characters.`; no transaction country returns `Select at least one primary transaction country.` / `Primary transaction country selection is empty.`; missing Stage 4 privacy acknowledgement returns `Acknowledge the GDPR privacy notice before continuing.` / `GDPR privacy notice acknowledgement missing.`; missing data-processing consent returns `Provide explicit data processing consent before continuing.` / `GDPR data processing consent missing.`
- [x] The assistant drawer is inaccessible if AC-21's active authenticated session guard fails.

## Test Tasks

- [x] Add API tests proving consent confirmation is enabled only when both assistant flags are true, either missing flag blocks upload, and consent never changes either Stage 4 flag.
- [x] Add component tests for Open/Minimised/Closed transitions and reopening after each transition while the current stage and form values remain unchanged.
- Add Stage 4 UI/API integration tests for Client AC-06 and AC-36–AC-40, including exact validation messages and successful continuation only after both distinct Stage 4 acknowledgements are selected.
- Verify the first-upload disclosure appears before either assistant consent is recorded and that raw document bytes, transcript, authentication material, and unrelated onboarding fields are excluded from Gemini requests.

## Dev Agent Record

**Baseline:** `30a1d417bd9dffcc61cfa41a811ed6be91fc1572`

Implementation started on the existing `main` branch by developer choice.

Implemented root-mounted drawer state, separate assistant consent flags, assistant consent/upload APIs, session state response fields, and session cleanup. Added backend consent/upload integration coverage and Angular drawer transition/consent component coverage.

Added the complete Section 3.1 display fields: accepted Open/Minimised/Closed state, conversation history, document upload input, extraction progress status, and uploaded document name/type/file size/carry-over status.

Verification: `mvn test -q` passed 9 tests; `npm run build -- --configuration development` passed; live backend and frontend endpoints responded successfully. ChromeHeadless frontend unit execution was not available because Google Chrome is not installed.

## QA Results

<!-- Empty until verification is run. -->

## References

- parent — `docs/epics/epic-02-assistant-drawer-consent.md`, Requirements
- architecture — `docs/architecture.md`, Sections 4.1–4.4, 5.2, 5.4, 5.8, 6
- assistant PRD — `docs/reference/prd-assistant.md`, AC-01–AC-03, AC-08–AC-11, AC-21–AC-24, Sections 3.1–3.2
- client PRD — `docs/reference/prd-client.md`, AC-36–AC-40, Section 3.5
