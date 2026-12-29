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
refined: true
hitl: false
risk: high
---

# Story 03 — Persistent assistant drawer and isolated consent

**Status:** Ready for Review

## Story Goal

Mount the assistant as a root overlay available throughout stages 1–5, retain drawer and assistant session state across Open/Minimised/Closed transitions, and gate the first upload through the PRD consent flow: an upload attempt with no recorded consent opens the consent prompt and does not select, accept, upload, or analyze a document. The notice must disclose that bounded locally extracted document text is sent to Gemini for classification and mapping.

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
- Record consent only when both flags are submitted through the confirmation action; retain the flags only for the active session.
- Reject any upload API request unless both consent flags have been confirmed and persisted; do not store the file, enqueue a job, or begin document analysis when consent is missing.
- Return the exact AC-22 message when privacy acknowledgement is missing and the exact AC-23 message when extraction consent is missing; do not set either consent flag on a rejected confirmation.
- Update the in-assistant privacy notice so it identifies Gemini as a third-party processor and says bounded normalized text extracted locally from the uploaded document is sent for classification and mapping. Do not invent a separate exact UI message where the PRD does not specify one.
- Configure the selected Gemini API product's retention, logging, and training settings to match the privacy notice and bootcamp privacy constraints.
- Preserve Stage 4 `privacyNoticeAcknowledged` and `dataProcessingConsent` as independent values and keep the existing Stage 4 validator authoritative.

## Frontend Tasks

- Mount `AssistantDrawer` from the application root, above—not inside—each stage component.
- Implement Open, Minimised, and Closed states using the server session state; reopening restores consent, transcript, uploads, extraction status, and pending overwrite list.
- Keep the current stage and stage form values unchanged while the drawer opens, minimizes, closes, or reopens.
- Follow this first-upload UI path in order:
  1. Render an Upload document action in the open drawer.
  2. When the user initiates the first upload without both consent flags already recorded, keep the file picker closed and display the in-assistant privacy notice, both independent consent checkboxes, and the exact AC-02 message: `Review the privacy notice and confirm consent to automated document extraction before uploading.`
  3. Do not select, accept, queue, upload, or analyze a file while the consent prompt is open or until the backend confirms both flags.
  4. Keep Confirm consent disabled until both checkboxes are selected, as required by Assistant Section 3.2. Submit both flags together only when the user confirms.
  5. If the consent API returns AC-22 or AC-23, keep the prompt open and display the corresponding exact UI message. The normal UI cannot submit an incomplete confirmation because the action remains disabled.
  6. On successful consent response, update the shared session, show the AC-03 confirmation message, dismiss the prompt, and enable the Upload document action. Do not auto-open the file picker or auto-submit a pending file; the user initiates upload again and selects a file only. Do not present a document-type selection control or send a client-selected type; document-type identification is backend-owned as detailed in Stories 04–05.
  7. For later uploads in the same session, open the file picker directly and do not show the consent prompt again; the user selects a file only, with no document-type selection.
- Show the Gemini processor/text disclosure before either assistant consent is recorded; do not imply that raw files or all onboarding data are sent to Gemini.
- Do not automatically upload a file or infer consent from opening the drawer, selecting a file, or Stage 4 acknowledgements. Do not set Stage 4 checkboxes from assistant consent.

## Acceptance & Edge-Case Test Checklist

- [ ] **Assistant Sections 3.1–3.2:** persist exactly the interface values `Open`, `Minimised`, and `Closed`; persist separate `assistantPrivacyAcknowledged` and `assistantExtractionConsent` flags and the consent confirmation action; retain drawer state, transcript, upload list, status, consent, and overwrite requests for the active session only.
- [ ] **E02-REQ-01 / AC-01, AC-09–AC-11:** drawer opens on any stage 1–5; transitions among all three states retain session data and do not change the stage.
- [ ] **Assistant AC-02:** clicking Upload document without recorded consent opens the notice/consent prompt and shows `Review the privacy notice and confirm consent to automated document extraction before uploading.` verbatim; the file picker does not open and no upload or analysis request is sent.
- [ ] **Assistant AC-03:** selecting both checkboxes and confirming persists both assistant consent flags, leaves both Stage 4 flags unchanged, displays `Consent recorded for automated document extraction during the current session.`, and enables upload; the user must then initiate upload and choose a file only, without selecting its type.
- [ ] **Assistant AC-22–AC-23 backend guard:** a request missing privacy acknowledgement returns `In-assistant privacy notice acknowledgement missing.`; a request missing extraction consent returns `Automated document extraction consent missing.`; neither request records consent or starts upload/analysis.
- [ ] **Assistant AC-22–AC-23 frontend path:** Confirm consent is disabled until both checkboxes are selected. If an invalid confirmation response is returned, the prompt stays open and displays `Acknowledge the privacy notice before enabling automated document extraction.` or `Provide explicit consent for automated document extraction before uploading.` as applicable.
- [ ] **Assistant AC-08:** after both flags are recorded, subsequent upload opens the file picker directly and does not show the consent prompt again; no document-type selection is offered.
- [ ] **E02-REQ-02:** consent flags are recorded only after the user confirms both selections; upload API rejects requests unless both are persisted.
- [ ] **E02-REQ-04:** before consent, the notice discloses Gemini processing of bounded normalized extracted text for classification and mapping; the configured provider retention/logging/training settings are consistent with that notice.
- [ ] Consent flags and transcript are returned from the existing session and disappear on session destruction.
- [ ] **E02-REQ-03 / AC-24:** Stage 4 cannot advance without both Stage 4 acknowledgements, regardless of assistant consent.
- [ ] **Client AC-06, AC-36–AC-40:** valid Stage 4 values advance to Stage 5; turnover `0.00` and negative values return `Expected annual turnover must be greater than 0.00 EUR.` / `Annual turnover must exceed 0.00 EUR.`; source of funds over 500 characters returns `Source of funds must not exceed 500 characters.` / `Source of funds exceeded 500 characters.`; no transaction country returns `Select at least one primary transaction country.` / `Primary transaction country selection is empty.`; missing Stage 4 privacy acknowledgement returns `Acknowledge the GDPR privacy notice before continuing.` / `GDPR privacy notice acknowledgement missing.`; missing data-processing consent returns `Provide explicit data processing consent before continuing.` / `GDPR data processing consent missing.`
- [ ] The assistant drawer is inaccessible if AC-21's active authenticated session guard fails.

## Test Tasks

- [ ] Add API tests proving both assistant flags are recorded only on valid confirmation, either missing flag blocks upload, and assistant consent never changes either Stage 4 flag.
- [ ] Add component tests for Open/Minimised/Closed transitions and reopening after each transition while the current stage and form values remain unchanged.
- [ ] Add a component test proving first click on Upload document without stored consent opens the prompt, displays the exact AC-02 message, leaves the file picker closed, and makes no upload, extraction, or consent request.
- [ ] Add a consent-flow component test proving the confirm action remains disabled unless both boxes are selected; successful confirmation shows the exact AC-03 message and enables a fresh user-initiated upload without auto-opening the picker.
- [ ] Add frontend/API error tests proving AC-22 and AC-23 failures keep the consent prompt open, display the matching exact UI message, record no consent, and start no upload or analysis.
- [ ] Add a subsequent-upload component test proving recorded consent skips the prompt, opens the file picker directly, and offers no document-type selection.
- [ ] Add Stage 4 UI/API integration tests for Client AC-06 and AC-36–AC-40, including exact validation messages and successful continuation only after both distinct Stage 4 acknowledgements are selected.
- [ ] Verify the first-upload disclosure appears before either assistant consent is recorded and that raw document bytes, transcript, authentication material, and unrelated onboarding fields are excluded from Gemini requests.

## Dev Agent Record

**Implementation started:** 2026-12-29

- Baseline revision: `eab30e17824eaeaa014f7582f5ffe4c6fddd034f`
- Implemented the first-upload consent prompt as a user-initiated action; the drawer no longer exposes consent fields until Upload document is clicked.
- Added exact AC-22/AC-23 frontend mappings for backend consent failures.
- Updated assistant upload guard to distinguish missing privacy acknowledgement from missing extraction consent.
- Removed the stored third consent flag and derive consent from the two independent flags.
- Removed document-type selection and client-selected document types from the assistant upload flow.
- Persisted successful assistant upload metadata in `assistantUploads`.
- Verification: `mvn -q test` passed; `cd frontend && npm run build` passed; live backend consent guard and file-only upload verified.

## QA Results

**Status:** Ready for Review

**QA date:** 2026-12-29

- **Failed:** Exact Stage 4 backend error messages are bypassed by Bean Validation for expected annual turnover, primary transaction countries, and source of funds. `@DecimalMin`, `@NotEmpty`, and `@Size` return UI messages such as `Expected annual turnover must be greater than 0.00 EUR.`, `Select at least one primary transaction country.`, and `Source of funds must not exceed 500 characters.` before `OnboardingService.validateBankingRequest` can return the required back-end messages `Annual turnover must exceed 0.00 EUR.`, `Primary transaction country selection is empty.`, and `Source of funds exceeded 500 characters.`.
- **Required fix:** Remove or adjust the conflicting Bean Validation constraints so Stage 4 validation is handled authoritatively by `OnboardingService` for exact back-end messages, or map those validation failures to the exact back-end messages while preserving the exact UI messages. Keep the existing UI validation unchanged.
- **Added coverage:** `OnboardingFlowIntegrationTest` now checks the missing extraction-consent upload guard and Stage 4 turnover, source-of-funds, transaction-country, privacy, and data-processing cases. `AssistantDrawer` specs now assert exact AC-02 disclosure/text and confirm-button disabled behavior plus exact AC-03 success text.
- **Test result:** `mvn -q test` was run and the new Stage 4 back-end-message assertion exposed the validation conflict above. `npm run build -- --configuration development` passed.
- **Browser test result:** `npm test -- --watch=false --browsers=ChromeHeadless` could not launch because Chrome/Chromium is not installed or available through `CHROME_BIN`; Karma component execution remains not verified in this environment.

## References

- parent — `docs/epics/epic-02-assistant-drawer-consent.md`, Requirements
- architecture — `docs/architecture.md`, Sections 4.1–4.4, 5.2, 5.4, 5.8, 6
- assistant PRD — `docs/reference/prd-assistant.md`, AC-01–AC-03, AC-08–AC-11, AC-21–AC-24, Sections 3.1–3.2
- client PRD — `docs/reference/prd-client.md`, AC-36–AC-40, Section 3.5
