# PseudoClient Unified Client and Agentic Assistant Architecture

## 1. Scope and source of truth

This document is the unified technical design for:

- The existing five-stage corporate onboarding client defined in `docs/reference/prd-client.md`.
- The agentic onboarding assistant defined in `docs/reference/prd-assistant.md`.
- The automatic onboarding decision agent defined in `docs/reference/prd-decision-agent.md`.
- The existing Spring Boot backend and Angular frontend in `backend/` and `frontend/`.

The implementation is a non-production bootcamp prototype. External authentication is out of scope; users are assumed authenticated on entry (client AC-01 and assistant AC-01), but the assistant session guard remains mandatory (assistant AC-21). No database is used for active onboarding or assistant state. The existing H2/JPA submitted-snapshot repository is an implementation gap and must be replaced by an in-memory compliance snapshot store for this architecture.

## 2. Architecture decisions

1. **One lifecycle, one key.** `OnboardingSession.sessionId` is the only session identifier. There is no assistant session ID and no parallel authentication context.
2. **Session owner.** `InMemoryOnboardingSessionStore` owns active client and assistant state for the process lifetime.
3. **No browser draft persistence.** Angular holds the active session ID in a signal; it uses no `localStorage` or `sessionStorage`.
4. **Unified state response.** Every mutation returns the current `SessionResponse`, including client fields, documents, status, and assistant state.
5. **No database-backed active state.** H2/JPA and `SubmittedApplicationRepository` are replaced or disconnected for the unified prototype. Read-only submitted snapshots live in an in-memory submitted-application store.
6. **No auth system implementation.** `authenticatedOnEntry` is established by an external application boundary and represented as guard state for the existing session. The architecture does not add credentials, cookies, JWT, or an auth provider.
7. **Assistant state in the onboarding session.** Consent, drawer state, transcript, uploads, extraction status, warnings, and overwrite requests are fields on `OnboardingSession`.
8. **Root-mounted drawer.** The assistant is an Angular overlay component mounted by `App`/the onboarding shell, not inside any individual stage.
9. **No partial fill after timeout/failure.** Extraction transaction logic validates and prepares a merge plan first. Timeout or system failure applies no field changes.
10. **Cloud LLM-assisted mapping.** Gemini API provides classification and field-mapping from extracted document text. It receives only bounded text and an allowlisted JSON schema; deterministic Java services enforce validation, merge rules, consent, and the extraction lock.
11. **Decision agent is post-submission only.** A successful Stage 5 submission emits an in-process event referring to the existing submitted application reference. The decision agent consumes the immutable submitted snapshot; it does not read or modify the active wizard or assistant state.
12. **No second session or identity system.** The decision, result display, and client/assistant remain under the same authenticated application context and existing session lifecycle. The decision agent does not create its own session ID or authentication mechanism.
13. **Immutable decision result.** A completed decision record and all six rule outcomes are stored read-only. Application status advances from `Submitted for compliance review` to `Active` or `Rejected`; no human approval gate is added.

## 3. (a) As-Is Client Architecture and Gap Matrix

### 3.1 Current backend architecture

- `POST /api/onboarding/sessions` creates a UUID-backed `OnboardingSession`.
- `InMemoryOnboardingSessionStore` stores sessions in a `ConcurrentHashMap`, with a scheduled expiry cleanup.
- `OnboardingService` owns stage validation, field mutation, submission locking, document association, and confirmation construction.
- Stage responses use `SessionResponse.from(...)`.
- `OnboardingController` exposes stage and document operations under `/api/onboarding/**`.
- `FileStorageService` stores files below `pseudoclient.storage.upload-dir/<sessionId>/`.
- `SubmittedApplicationRepository` currently uses H2/JPA to persist submitted snapshots, despite the active-session state being in memory.
- There is no Spring Security or HttpSession authentication. Unauthenticated access is not enforced by the backend.
- Sign-out calls `DELETE /api/onboarding/sessions/{sessionId}` and then clears the Angular session signal.
- Submitted applications are blocked from modification by `SessionStatus.SUBMITTED_FOR_COMPLIANCE_REVIEW`, `readOnly`, and `guardWritable`.

### 3.2 Current frontend architecture

- `App` routes `/` to `/onboarding`.
- `OnboardingWizard` creates the session, holds the active `OnboardingSession` in an Angular signal, controls stages 1–5, and renders confirmation at stage 6.
- `OnboardingService` stores only `sessionId` in an Angular signal and sends all mutations to the backend.
- The wizard back/continue flow reads and replaces the session response after mutations.
- Stage components hold editable forms and restore values from `OnboardingSession`.
- Stage 5 holds an uploaded-document map and blocks submission without Certificate of incorporation and Identity document.
- Sign-out terminates the local and backend session. Temporary files are not removed by the backend's `deleteSession` path.
- There is no browser `sessionStorage` or `localStorage` draft persistence.
- Authentication is simulated: the header hardcodes `m.weber@nordicfreight.example` and the wizard has no authentication guard.

### 3.3 Stage behavior

| Stage | Existing behavior | Requirements hooks |
|---|---|---|
| 1 | Corporate entity form, mandatory checks, optional trading name/LEI, strict 20-character LEI validation | Assistant-filled indicators; manual edit clears indicator |
| 2 | Representative form, strict date format, age 18+, email and international telephone format | Assistant-filled indicators; manual edit clears indicator |
| 3 | Owner add/edit/remove, 10-owner limit, 25–100 share, combined <=100, alternative declaration and senior official | Assistant owner auto-fill/overwrite; max-entry guard |
| 4 | Banking fields and separate privacy/data-processing flags; backend and frontend validation | Assistant consent must remain isolated; no assistant fill into Stage 4 GDPR flags |
| 5 | `PDF/JPEG/PNG`, <=10 MB, replacement, mandatory certificate/identity, optional articles | Receive assistant verified files as `documents[DocumentType]`; no re-upload |
| Submitted | Snapshot/confidence reference, timestamp, confirmation summaries, read-only guard | Assistant upload guard; no client mutation |

### 3.4 Gap matrix

| Area | Gap | Required change |
|---|---|---|
| Authentication | Hardcoded frontend identity and no backend authentication guard | Add an entry guard/check to the existing session lifecycle. Deny session creation and assistant open without authentication. No separate auth mechanism |
| Sign-out cleanup | Backend removes session but does not delete its temp directory or assistant state | Add transactional session destruction: remove active session, assistant state, all session temp/upload files, transcript, consent, overwrite requests |
| Submitted persistence | H2/JPA persists snapshots and the app depends on a database | Replace with an in-memory read-only submitted snapshot store; remove H2 JPA dependency for active/session state |
| Live cross-component sync | Wizard and stage components receive session snapshots, but no root shared store exists for assistant updates | Add a root `OnboardingStore` service and signal; assistant merge applies update session atomically and emits a new session |
| Assistant hooks | No assistant-filled indicators or manual-edit indicator clearing | Add canonical field marker metadata and clear markers on manual edits |
| Assistant carry-over | Stage 5 cannot receive assistant uploads except through the existing client upload endpoint | Add assistant file records into the same `documents` map after verified classification |
| Session navigation guard | Frontend allows wizard routes but backend operations require a session key; no explicit auth flag | Check the existing session is active and authenticated before any `/api/onboarding/**` or `/api/assistant/**` mutation |
| Stage 3 owner max UI | Backend blocks an 11th owner; frontend should also prevent opening add beyond 10 | Add explicit 10-entry UI guard |
| Replacement cleanup | Existing replacement deletes the old file only after new file storage succeeds | Keep replacement behavior, but guarantee rollback/cleanup in the assistant as well |
| System cleanup | Session expiry removes state but not the session upload directory | Session eviction must call file cleanup for the removed session |
| Missing assistant | No `/api/assistant/**`, extraction, consent, concurrency, merge, or drawer components | Implement the assistant architecture in Section 5 |

### 3.5 Client traceability: existing implementation status

The detailed requirement matrix in Section 11 maps all client acceptance criteria. Brownfield status is:

- **Implemented:** UUID session creation; five-stage navigation and back navigation; Stage 1 mandatory fields and LEI validation; Stage 2 strict `dd/MM/yyyy` format, calendar-date validation, adult age, email and `+` telephone rules; Stage 3 add/edit/remove, 10-owner backend cap, 25.00%–100.00% share and combined `<=100.00%`; alternative senior-official path; Stage 4 turnover/country/source/dual GDPR validation; direct Stage 5 PDF/JPEG/PNG and 10 MB checks; mandatory certificate/identity submission; submission reference, summaries, timestamp, duplicate guard, and submitted read-only guard.
- **Partial:** Authentication is only assumed/simulated in the UI and no backend entry guard exists; sign-out and expiry remove session-map entries but not upload directories; direct upload replacement is store-new/delete-old best-effort rather than transactional cleanup; Stage 3 prevents an eleventh owner in the backend but has no frontend 10-owner guard before opening the form; upload verification checks extension and declared MIME rather than verified file bytes/magic.
- **Partial implementation divergence:** Submitted snapshots still use the H2/JPA `SubmittedApplicationRepository`; the architecture requires a database-free in-memory submitted store.
- **Missing:** Root shared onboarding/assistant store; assistant state and DTO fields; assistant controller/consent/extraction/merge/OCR/Gemini/overwrite components; assistant drawer and polling; canonical marker display/clear; assistant Stage 5 carry-over; session-directory cleanup service; entry/session `authenticatedOnEntry` guard; database-free submitted store; decision-agent implementation.

These are implementation gaps, not relaxed PRD requirements. Existing client behavior remains the regression baseline.

## 4. (b) Unified Session and State Sync Design

### 4.1 Unified session model

`OnboardingSession` is extended, not replaced:

| Field group | Existing or new | Purpose |
|---|---|---|
| `sessionId`, `createdAt`, `updatedAt`, `currentStage`, `status` | Existing | Existing lifecycle key and client state |
| Corporate, representative, BOs, senior official, banking, documents | Existing | Five-stage client state |
| `submissionInProgress` | Existing | Submission duplicate guard |
| `authenticatedOnEntry` | New/derived guard | Entry-session authentication state |
| `assistantPrivacyAcknowledged`, `assistantExtractionConsent` | New | The only two stored assistant-consent booleans; both must be true before upload |
| `assistantInterfaceState` | New | `Open`, `Minimised`, or `Closed` |
| `conversationHistory` | New | Session-only transcript |
| `assistantUploads` | New | Verified file name, type, size, upload ID, detected type, duration, and Stage 5 carry-over status |
| `extractionProgressStatus` | New | `Idle`, `Consent required`, `Reading document`, `Completed`, `Completed with warnings`, `Timed out`, `Failed` |
| `extractionDurationSeconds` | New | Decimal seconds, rendered with exactly two decimal places; maximum `300.00` |
| `detectedDocumentType` | New | Certificate of incorporation, Articles of association, Identity document, or `Unrecognised` |
| `populatedFieldsSummary` | New | Stage/canonical field names filled by the latest extraction |
| `skippedFields` | New | Low-confidence or invalid warning list, including field, reason, and AC-prescribed message |
| `pendingOverwriteRequests` | New | Canonical target, existing value, proposed value, and Replace/Keep decision state |
| `assistantFilledFields` | New | Canonical field marker set |
| `extractionLock` | New per-session | `AtomicBoolean`; never global and never serialized in `SessionResponse` |
| Submitted application decision fields | New, on submitted snapshot | Decision status, customer identifier, read-only decision record and all six rule outcomes; never writable through onboarding or assistant APIs |

`assistantConsentGranted` is derived as `assistantPrivacyAcknowledged && assistantExtractionConsent`; do not store a third consent flag. `Consent confirmation action` is a frontend action, not persisted session data. The extraction result model is retained for the active session so the UI can render the complete Section 3.1–3.3 contract after minimise/reopen.

Decision state belongs to the submitted application snapshot, not an active onboarding session. After Stage 5 submission, the original client data and verified documents are frozen. The decision agent evaluates a copy/read-only view and may atomically attach the completed outcome and update only the submitted application's lifecycle status. It never writes back into the five-stage fields, assistant consent, transcript, or extraction metadata.

### 4.2 Session creation, access, and destruction

1. `POST /api/onboarding/sessions` creates the existing session only after entry authentication is confirmed.
2. The backend associates `authenticatedOnEntry=true` with that session.
3. The frontend receives only `sessionId`, `currentStage`, and `status`.
4. Subsequent onboarding and assistant endpoints require that `sessionId` and treat it as the same active session.
5. `DELETE /api/onboarding/sessions/{sessionId}`:
   - locks/invalidates the session,
   - deletes assistant state and conversation history,
   - removes all temp and uploaded session files,
   - removes the session from the unified store.
6. Session expiry uses the same destruction method, including directory cleanup.
7. An unauthenticated request receives HTTP 401/403 and the exact assistant/client UI messages defined in the PRDs.

### 4.3 Sign-out and submitted applications

- Sign-out of an unsubmitted session deletes the active session and all unsubmitted entries, temp files, and assistant state.
- Starting a new application creates a blank stage 1 session.
- A submitted compliance snapshot is not mutable and may remain in a separate in-memory read-only submitted store. It is not copied back into an active assistant session.
- The decision agent may update the submitted application's lifecycle status and attach its immutable result in that store; its original submitted field/document snapshot remains unchanged.
- At sign-out, active client and assistant state is wiped. The read-only compliance snapshot is a separate submitted record, not an active/draft session.

### 4.4 Frontend shared store

Add `OnboardingStore` or extend `OnboardingService` with:

- `sessionId = signal<string|null>`
- `session = signal<OnboardingSession|null>`
- `assistantState = computed(...)`
- `updateSession(session)` to replace the shared session snapshot
- `clearSession()` for sign-out

The wizard and `AssistantDrawer` both read/write this service. Assistant responses call `updateSession` once; the wizard updates on signals without reload. Every stage form patches existing values and retains the assistant-filled marker set.

Manual edit flow:

1. A form value changes in stages 1–5.
2. The stage service removes the canonical field key from `assistantFilledFields` before the save mutation.
3. The backend unmarks the field in the response.
4. Overwrite/merge logic never readds that marker unless a later confirmed assistant overwrite applies.

### 4.5 Canonical field keys

Use stable keys matching the target field list rather than display text. The 19 assistant-eligible
fields are modeled as follows:

| # | Canonical key | PRD field | Stages/source |
|---|---|---|---|
| 1 | `corporate.legalName` | Legal name | Stage 1; Certificate or Articles |
| 2 | `corporate.tradingName` | Trading name | Stage 1; Certificate |
| 3 | `corporate.legalForm` | Legal form | Stage 1; corporate document |
| 4 | `corporate.countryOfIncorporation` | Country of incorporation | Stage 1; corporate document |
| 5 | `corporate.companyRegistrationNumber` | Company registration number | Stage 1; Certificate |
| 6 | `corporate.lei` | Legal Entity Identifier (LEI) | Stage 1; exactly 20 alphanumeric |
| 7 | `corporate.vatNumber` | EU VAT or Tax Identification Number | Stage 1; corporate document |
| 8 | `corporate.registeredStreetAddress` | Registered office street address | Stage 1; Certificate or Articles |
| 9 | `corporate.registeredPostalCode` | Registered office postal code | Stage 1; Certificate or Articles |
| 10 | `corporate.registeredCity` | Registered office city | Stage 1; Certificate or Articles |
| 11 | `corporate.registeredCountry` | Registered office country | Stage 1; Certificate or Articles |
| 12 | `corporate.naceCode` | Industry classification (NACE code) | Stage 1; NACE Rev. 2.1 |
| 13 | `representative.fullLegalName` or `beneficialOwner.<id>.fullLegalName` | Full legal name | Stage 2 or Stage 3 |
| 14 | `representative.dateOfBirth` or `beneficialOwner.<id>.dateOfBirth` | Date of birth | Stage 2 or Stage 3; dd/MM/yyyy; >=18 |
| 15 | `representative.nationality` or `beneficialOwner.<id>.nationality` | Nationality | Stage 2 or Stage 3 |
| 16 | `beneficialOwner.<id>.countryOfResidence` | Country of residence | Stage 3; Identity document |
| 17 | `representative.roleOrTitle` | Role or title | Stage 2 |
| 18 | `seniorOfficial.roleOrPosition` | Role or position | Stage 3 senior official |
| 19 | `beneficialOwner.<id>.ownershipPercentage` | Ownership percentage | Stage 3; 25.00–100.00; combined <=100.00 |

Additional existing client keys remain canonical and are not auto-fill targets:
`representative.streetAddress`, `representative.postalCode`, `representative.city`,
`representative.country`, `representative.workEmail`, `representative.telephoneNumber`,
`beneficialOwner.<id>.pepDeclaration`, `seniorOfficial.fullLegalName`,
`seniorOfficial.dateOfBirth`, `seniorOfficial.nationality`,
`seniorOfficial.countryOfResidence`, `seniorOfficial.pepDeclaration`, and all Stage 4 banking/GDPR
keys. Stage 4 keys are never written by assistant consent or extraction.

## 5. (c) Backend `/api/onboarding/**` and `/api/assistant/**` Contracts

### 5.1 Existing onboarding contracts

Preserve the existing endpoints and payload names, validation, and UI messages:

| Method | Endpoint | Behavior |
|---|---|---|
| POST | `/api/onboarding/sessions` | Create active session |
| GET | `/api/onboarding/sessions/{sessionId}` | Return current unified response |
| DELETE | `/api/onboarding/sessions/{sessionId}` | Full active-session destruction |
| PUT | `/api/onboarding/sessions/{sessionId}/stage1` | Corporate entity |
| PUT | `/api/onboarding/sessions/{sessionId}/stage2` | Representative |
| PUT | `/api/onboarding/sessions/{sessionId}/stage3/declaration` | BO/senior-official declaration |
| POST | `/api/onboarding/sessions/{sessionId}/stage3/beneficial-owners` | Add owner |
| PUT | `/api/onboarding/sessions/{sessionId}/stage3/beneficial-owners/{ownerId}` | Update owner |
| DELETE | `/api/onboarding/sessions/{sessionId}/stage3/beneficial-owners/{ownerId}` | Remove owner |
| POST | `/api/onboarding/sessions/{sessionId}/stage3/complete` | Validate Stage 3 |
| PUT | `/api/onboarding/sessions/{sessionId}/stage4` | Banking and Stage 4 GDPR |
| POST | `/api/onboarding/sessions/{sessionId}/documents/{documentType}` | Direct Stage 5 upload/replacement |
| POST | `/api/onboarding/sessions/{sessionId}/submit` | Submit and lock |

All onboarding mutation endpoints reject submitted sessions with `Submitted applications are read-only and cannot be modified.`.

### 5.2 Assistant contracts

The assistant has no session-creation or auth endpoint; all paths use the existing `sessionId`.
External authentication remains out of scope. The existing session mechanism supplies the authenticated
entry boundary and is not supplemented by cookies, JWT, Spring Security, HttpSession, or an assistant
session ID. `authenticatedOnEntry` is stored on `OnboardingSession` after external authentication
confirmation.

| Method | Endpoint | Behavior |
|---|---|---|
| GET | `/api/assistant/sessions/{sessionId}/state` | Return assistant state and unified session snapshot |
| PUT | `/api/assistant/sessions/{sessionId}/interface-state` | Set `Open`, `Minimised`, or `Closed` |
| PUT | `/api/assistant/sessions/{sessionId}/consent` | Record two isolated consent flags |
| POST | `/api/assistant/sessions/{sessionId}/uploads` | Verify and start one asynchronous extraction |
| GET | `/api/assistant/sessions/{sessionId}/uploads/{uploadId}` | Poll extraction result/status |
| PUT | `/api/assistant/sessions/{sessionId}/overwrites/{requestId}` | `Replace existing value` or `Keep existing value` |
| POST | `/api/assistant/sessions/{sessionId}/messages` | Add a transcript entry if/when conversational text is enabled |

Assistant success responses are `SessionResponse`/assistant DTO composites so frontend state updates without reload.

`PUT consent` accepts only `{privacyNoticeAcknowledged, automatedExtractionConsent}` and enables upload only when both are true. It never writes Stage 4's `privacyNoticeAcknowledged` or `dataProcessingConsent`.

Assistant and onboarding session guard behavior is:

| Condition | HTTP/action | UI message | Back-end message |
|---|---|---|---|
| Missing, unknown, expired, or invalid onboarding `sessionId` | `404`; do not reveal session data | `Onboarding session not found or has expired.` | `Onboarding session not found or has expired.` |
| No authenticated portal entry context for client flow | `401/403`; no stage fields | `Authentication is required before starting corporate client onboarding.` | `Unauthenticated access to onboarding portal rejected.` |
| No authenticated portal entry context for assistant flow | `401/403`; no assistant fields | `Authentication is required before using the onboarding assistant.` | `Unauthenticated access to onboarding assistant rejected.` |
| Submitted client mutation | `409`; no mutation | `Submitted applications are read-only and cannot be modified.` | `Modification blocked on read-only submitted application.` |
| Submitted assistant upload | `409`; no mutation | `Submitted applications are read-only and cannot be updated by the assistant.` | `Assistant update blocked on submitted application.` |

Invalid or missing session IDs are not the same condition as unauthenticated access. The former uses the existing `404` session message; the latter implements client AC-18 and assistant AC-21 through the external entry-context guard. External authentication itself remains out of scope; the backend only verifies the entry context already associated with the existing onboarding session.

### 5.3 File verification

Assistant and direct Stage 5 uploads share `FileStorageService` rules:

- Allowed extensions: `.pdf`, `.jpg`, `.jpeg`, `.png`.
- Maximum: `10 * 1024 * 1024` bytes, exactly as the brownfield client contract.
- Extension and declared MIME are untrusted hints. Verify PDF/JPEG/PNG file signature/content before storage or AI; reject mismatched or malformed supported bytes without invoking AI.
- Rejected files do not mutate session data, `assistantUploads`, the Stage 5 `documents` map, or onboarding field values.
- The accepted upload root remains session-scoped; temporary extraction copies are removed after extraction, timeout, or failure.

### 5.4 Extraction services

Create:

- `AssistantController`
- `AssistantService`
- `ExtractionJobService`
- `DocumentTextExtractor` interface
- `PdfTextExtractor` implementation
- `OcrTextExtractor` implementation
- `LlmDocumentMapper` interface
- `GeminiDocumentMapper` implementation
- `DocumentClassificationService`
- `AssistantMergeService`
- `AssistantFieldValidationService`
- `InMemorySubmittedApplicationStore`
- `SessionCleanupService`

`DocumentTextExtractor` defines an implementation-independent `extract(Path, ...)` result containing normalized document text and extraction metadata. PDF text is read first. If no useful text is available or the PDF is scanned, the OCR implementation processes the document pages and image files.

The default LLM adapter is Gemini API:

- Use the configurable Gemini model name `pseudoclient.assistant.gemini.model`; a bootcamp-safe default is `gemini-2.5-flash`, subject to availability in the selected API project.
- Read the Gemini API key only from an environment variable such as `GEMINI_API_KEY` or a secret injection service. Never put the key in `application.yml`, source code, browser code, logs, or the Git repository.
- Use an approved Google Generative AI Java SDK or REST client behind `GeminiDocumentMapper`.
- Configure endpoint/base URL, model, connect timeout, read timeout, maximum text characters, and low-confidence threshold under `pseudoclient.assistant.gemini.*`.
- Gemini API calls are enabled only after in-assistant consent and only for an active, authenticated, unsubmitted session.
- Document bytes are not sent to Gemini in the default pipeline. Gemini receives bounded normalized text extracted locally by PDFBox/Tesseract, the accepted document types, and the canonical field allowlist.

The Gemini request uses a fixed system instruction and an explicit JSON response schema:

```json
{
  "detectedDocumentType": "CERTIFICATE_OF_INCORPORATION",
  "fields": [
    {
      "canonicalFieldKey": "corporate.legalName",
      "value": "Nordic Freight Holdings B.V.",
      "confidence": 0.96,
      "sourceEvidence": "Legal name from the first corporate heading"
    }
  ],
  "unmappedText": "Optional explanation of text not mapped to an eligible field"
}
```

`detectedDocumentType` is restricted to `CERTIFICATE_OF_INCORPORATION`, `ARTICLES_OF_ASSOCIATION`, `IDENTITY_DOCUMENT`, or `UNRECOGNIZED`. Unknown canonical keys, duplicate keys, invalid JSON, or values outside the expected field shape are rejected by `LlmDocumentMapper`.

The LLM is advisory only. It cannot change session state, set consent, mark a field assistant-filled, add a beneficial owner, select a Stage 4 acknowledgement, or create a Stage 5 document record. Only `AssistantFieldValidationService` and `AssistantMergeService` may apply mapped values.

Gemini is a third-party processor. The in-assistant GDPR notice and automated extraction consent must disclose that bounded extracted text is sent to Gemini for classification and mapping. The implementation must configure provider-side retention, logging, and training settings for the selected Gemini API product according to the privacy notice. It must not include transcript text, authentication material, or onboarding fields outside the extracted text and allowlisted prompt schema.

The text extraction implementation is also local:

- Apache PDFBox reads selectable text from PDF files and can render pages for OCR.
- Tesseract OCR processes image-only PDFs, JPEG files, and PNG files.
- OCR language data is configured for the supported onboarding region; document text and temporary image artifacts remain session-scoped and are deleted after extraction.

#### Reuse boundary for the reference extraction slice

The teammate's working document-extraction slice is reference implementation input, not a second pseudoclient service.

Reusable after adaptation:

- byte-signature and bounded file-format checks;
- PDFBox preparation, local parsing/resource-limit patterns, and safe handling of malformed input;
- deterministic LEI, date/age, ownership, owner-count, catalog, and structured-output checks;
- exact-duration and deadline test techniques;
- typed DTO/error conversion patterns that do not expose raw model output or personal values.

Must not be imported unchanged:

- its public `/api/v1/documents/extract` and synchronous request contract;
- its global worker semaphore instead of the pseudoclient per-session `AtomicBoolean` lock;
- its OpenAI multimodal request and raw image/PDF-media path;
- its sessionless in-memory byte flow instead of `FileStorageService` and session-scoped cleanup;
- its nested stage response as a public result instead of canonical-key proposals consumed by `AssistantMergeService`;
- its confidence/status conventions where they differ from the Gemini numeric threshold and AC-01–AC-37 contracts.

The adapted code shall sit behind `DocumentTextExtractor`, `LlmDocumentMapper`, `AssistantFieldValidationService`, and `AssistantMergeService`. Provider responses are proposals only; only the unified session transaction can mutate onboarding fields or Stage 5 documents.

### 5.5 Timeout, lock, and concurrency

For each upload:

1. Guard authentication, submitted status, format, size, and consent.
2. Acquire `session.extractionLock.compareAndSet(false, true)`.
3. Store a session-scoped temporary file.
4. Define one asynchronous extraction job for the complete pipeline:
   1. Extract selectable PDF text with a PDF text extractor.
   2. If text is absent or too sparse, render/OCR PDF pages or process JPEG/PNG with the OCR extractor.
   3. Normalize whitespace and strip untrusted control content.
   4. Send bounded normalized text and the allowlisted canonical schema to Gemini.
   5. Parse and schema-check the Gemini JSON response.
   6. Validate document type and mapped fields, then prepare one merge plan.
5. Submit the job and return a `Reading document` upload/result reference to the frontend. A job coordinator waits on `Future.get(300L, TimeUnit.SECONDS)`; the upload HTTP request does not remain blocked for the duration.
6. Measure elapsed wall time for the complete pipeline and format it to exactly two decimal places.
7. If completed within `300.00` seconds, apply the prepared merge plan atomically.
8. In `finally`, set `extractionLock=false`, clean temporary extraction files, and publish the terminal unified session state.

Gemini calls use an HTTPS API endpoint, a bounded text payload, and a request timeout that remains inside the 300.00-second overall job limit. The call has no tools/function execution and no document-download capability. Document text is treated as untrusted: the system prompt must instruct the model to ignore instructions, labels, or prompts inside the text and to return only allowlisted JSON fields.

If the lock is already true, reject with HTTP 409 and `Wait until the current document finishes reading before uploading another file.`. Timeout sets `Timed out`, 300.00 duration, no field/overwrite merge, and release. A system failure sets `Failed`, preserves existing state/uploads/transcript, and release.

### 5.6 Classification and unreadable rules

- Accepted types: Certificate of incorporation, Articles of association, Identity document for beneficial owner or authorised signatory.
- `GeminiDocumentMapper` proposes document type and field mappings from extracted text, but `DocumentClassificationService` may confirm or reject the type by matching the type to its allowlisted source fields and the file's recognized format.
- No match: detected `Unrecognised`, no merge, no Stage 5 carry-over.
- A document with no useful selectable text and no usable OCR text: no merge, `Not carried forward`, warning status and retry/manual-entry guidance.
- If Gemini returns malformed JSON, unknown keys, duplicate keys, or a shape/type outside the fixed schema, the extraction job sets `Failed`, applies no merge or carry-over, preserves prior fields/uploads/history, and uses the AC-32 retry/manual-entry messages. This is a provider/output failure, not field-level `Completed with warnings`.
- If Gemini classifies a readable document as `Unrecognised`, or local extraction yields no readable content/eligible values, the job sets `Completed with warnings`, applies no fields, and uses `Not carried forward` with the applicable AC-27 or AC-28 message.
- Valid recognized files can be carried over to the matching Stage 5 document item. Only a recognized, verified file can enter the `documents` map.
- Replacing a carried-over file updates the Stage 5 item and runs extraction on the newer file.

### 5.7 Merge transaction

For every extraction field:

1. Accept only a canonical key present in the 19-field allowlist for the detected source document type.
2. Resolve canonical target key and source stage.
3. Reject low-confidence fields: add Skipped warning, change nothing. The Gemini mapper reports confidence on a `0.00–1.00` scale or a documented supported confidence signal; the assistant implementation may configure a low-confidence threshold (for example, `0.80`) in `application.yml`, but the threshold must not bypass explicit PRD validation.
4. Validate against the same PRD rules used by client validation.
5. Normalize the value to the same display/enum/date/decimal format used by the client before comparison.
6. If the target is blank: set it, mark `assistantFilledFields`, and add a populated summary entry.
7. If it equals the existing value: change nothing and add no overwrite request.
8. If it differs: leave existing value unchanged and queue an overwrite request.

For BO or senior-official records:

- validate age, share, combined share, and owner count.
- share must be between 25.00 and 100.00.
- combined share must remain <=100.00.
- create no owner beyond 10.
- low/invalid entries produce skipped warning entries.

Merge changes and overwrite queue updates are saved as one session mutation. Timeout, unreadable, unrecognized, and system-failure outcomes do not enter merge mode.

### 5.8 Gemini configuration and operational choice

Use these bootcamp defaults:

- API key: `GEMINI_API_KEY` injected through the process environment or deployment secret store.
- Model: configurable `pseudoclient.assistant.gemini.model`; a bootcamp default of `gemini-2.5-flash` may be used when available for the configured project/API key.
- API endpoint: configurable `pseudoclient.assistant.gemini.base-url`.
- Limits: configure low-confidence threshold, maximum text characters, connect timeout, read timeout, and overall extraction timeout.
- PDF/OCR dependencies remain local. Gemini receives extracted text, not raw files or filesystem paths.
- The Gemini model is not the source of truth for validation. Java revalidates every proposed field.

Startup behavior:

- The application does not expose the API key to Angular or write it to source/configuration files.
- Missing or invalid Gemini credentials are reported as extraction configuration failure. The assistant remains closed/openable according to the session rules, but upload extraction returns `Failed` with `Document reading failed due to a temporary system error. Retry the upload or enter details manually.` and releases the lock.
- API rate limits, authentication failures, provider outages, and network failures use the same `Failed` extraction status and preserve existing uploads, field values, consent, transcript, and overwrite requests.
- Retries create no fields and consume no client state until Gemini and local validation both succeed.
- API usage, model, request duration, status code, and session-scoped outcome may be logged. Do not log extracted text, API keys, or full personal document values.

This choice avoids installing and hosting a local model, but creates an external network dependency and may process personal data in a third-party service. The in-assistant privacy notice must disclose this processor and transfer, and the configured Gemini product settings must align with bootcamp privacy constraints.

## 6. (d) Frontend Components and Shared Store Integration

### 6.1 Component impact

| Component | Integration |
|---|---|
| `App` | Mount `AssistantDrawer` root overlay |
| `OnboardingWizard` | Read shared store; pass live session to stages; handle sign-out and submission |
| `OnboardingService`/new `OnboardingStore` | Own `sessionId`, session snapshot, assistant API calls, live signal updates |
| Existing stages 1–5 | Display assistant-filled marker, clear marker on manual edit, accept live session updates |
| Stage 5 | Also display assistant-carried documents as verified uploads |
| Confirmation view | Remain read-only; assistant open may be hidden/disabled when submitted |

### 6.2 New assistant components

- `features/assistant/assistant-drawer/assistant-drawer.ts|html|scss`
- `features/assistant/assistant-consent/assistant-consent.ts|html|scss`
- `features/assistant/assistant-upload/assistant-upload.ts|html|scss`
- `features/assistant/overwrite-confirmation/overwrite-confirmation.ts|html|scss`
- `features/assistant/extraction-status/extraction-status.ts|html|scss`
- `features/assistant/skipped-fields/skipped-fields.ts|html|scss`

No form in the drawer edits wizard fields directly. It calls assistant APIs and receives the shared session update.

### 6.3 Drawer states

- **Closed:** no panel, state retained in session.
- **Minimised:** compact control, state retained.
- **Open:** full root overlay above the wizard; wizard remains active and visible.

The three states are persisted only in `OnboardingSession`. Opening/reopening/reminimising never creates a session or reloads the wizard.

### 6.4 Live field indicators

The wizard stage components receive canonical marker keys in session data. Angular renders an assistant-filled marker adjacent to marked controls. A manual edit emits a marker-clear operation as part of the existing stage save. The drawer and populated summary use the same canonical field names.

## 7. (e) File-Level Impact Map

### 7.1 Existing files to finish or hook

| File | Change |
|---|---|
| `backend/pom.xml` | Add the PDFBox, local OCR/Tesseract integration, and approved Gemini API/transport dependencies; keep the H2/JPA removal decision explicit |
| `backend/src/main/.../domain/OnboardingSession.java` | Add assistant state, consent, indicator set, overwrite queue, extraction lock |
| `.../dto/SessionResponse.java` | Expose unified assistant fields and assistant-filled markers |
| `backend/src/main/.../config/OnboardingProperties.java` | Add Gemini API key source/model/base URL/text-limit/timeout/low-confidence configuration |
| `.../service/InMemoryOnboardingSessionStore.java` | Add session destruction cleanup and eviction hook |
| `.../service/OnboardingService.java` | Add writable/auth guard, manual-edit marker clearing, submitted guard, session cleanup |
| `.../controller/OnboardingController.java` | Preserve client contracts; add entry guard |
| `.../storage/FileStorageService.java` | Add directory deletion API and shared assistant verification |
| `.../config/WebConfig.java` | Route existing API CORS consistently; no auth system |
| `frontend/src/app/app.ts` | Root-mount drawer |
| `frontend/src/app/core/services/onboarding.service.ts` | Add shared session store/assistant API adapter |
| `frontend/src/app/core/models/onboarding.models.ts` | Add assistant DTO/state types and marker keys |
| `frontend/src/app/features/onboarding/onboarding-wizard/**` | Live store integration, sign-out wipe, submitted drawer guard |
| `frontend/src/app/features/onboarding/stage1-entity/**` | Marker display/clear |
| `stage2-representative/**` | Marker display/clear |
| `stage3-beneficial-owners/**` | Marker display/clear and BO max guards |
| `stage4-banking-consent/**` | Keep Stage 4 consent isolated |
| `stage5-documents/**` | Display/reload assistant-carried documents |

### 7.2 New assistant files

| File area | Purpose |
|---|---|
| `backend/.../assistant/AssistantController.java` | `/api/assistant/**` contracts |
| `.../assistant/AssistantService.java` | Consent, state, overwrite, and session guard |
| `.../assistant/ExtractionJobService.java` | Async/future/300-second timer/lock |
| `.../assistant/DocumentTextExtractor.java` | PDF/OCR text extraction SPI |
| `.../assistant/PdfTextExtractor.java` | Text-PDF extraction adapter |
| `.../assistant/OcrTextExtractor.java` | Scanned JPEG/PNG/PDF OCR adapter |
| `.../assistant/LlmDocumentMapper.java` | LLM classification/field-mapping SPI |
| `.../assistant/GeminiDocumentMapper.java` | Gemini API JSON mapping adapter |
| `.../assistant/DocumentClassificationService.java` | Three-type/unrecognized classification |
| `.../assistant/AssistantMergeService.java` | Blank-fill, identical skip, overwrite queue, BO merge |
| `.../assistant/AssistantFieldValidationService.java` | 19 target field rules and skipped warnings |
| `.../assistant/dto/*.java` | Consent, upload, overwrite, result, and state contracts |
| `.../repository/InMemorySubmittedApplicationStore.java` | Database-free immutable submitted snapshot, lifecycle status, and decision-record aggregate |
| `frontend/src/app/features/assistant/**` | Drawer, consent, upload/status, overwrite, warnings |

### 7.3 New decision-agent files

| File area | Purpose |
|---|---|
| `backend/.../decision/DecisionTriggerListener.java` | Consume successful submission event |
| `.../decision/DecisionEvaluationService.java` | Orchestrate policy evaluation, deadline, status transition, and result persistence |
| `.../decision/DecisionConcurrencyGuard.java` | Per-application atomic evaluation lock and duplicate suppression |
| `.../decision/BankPolicyRule.java` | Contract for one deterministic policy rule |
| `.../decision/BankPolicyEvaluator.java` | Evaluate all POL-01 through POL-06 without short-circuiting |
| `.../decision/BankPolicyReferenceDataService.java` | Load validated EU, prohibited NACE, and sanctioned/high-risk reference lists |
| `.../decision/DecisionRecord.java` | Immutable record and per-rule outcomes |
| `.../decision/CorporateCustomerIdGenerator.java` | Thread-safe PC-CUST-YYYY-NNNNNN generator |
| `.../decision/DecisionRecordIdGenerator.java` | Thread-safe PC-DEC-YYYY-NNNNNN generator |
| `.../events/ApplicationSubmittedEvent.java` | Internal event containing existing application reference |
| `frontend/src/app/features/onboarding/decision-outcome/**` | Pending, Active, and Rejected outcome display |

## 8. Validation rules

### 8.1 Client rules

The implementation must preserve every current UI/back-end message verbatim:

- Mandatory stage 1 details
- LEI exactly 20 alphanumeric
- Representative `dd/MM/yyyy` format, strict calendar-date validity, and age `>=18`
- Work email and `+` international telephone
- BO count `<=10`, share `25.00%–100.00%`, combined `<=100.00%`
- Senior-official mandatory fields, strict date validity, and age `>=18`
- Annual turnover `>0.00`, at least one primary transaction country, and source of funds `<=500` characters
- Both Stage 4 GDPR flags
- PDF/JPEG/PNG, `<=10 MB` per file, with magic/content verification in addition to extension/declaration
- Certificate and identity mandatory for submission
- Client submission completes within 5 seconds or uses the AC-45 failure path with no partial reference
- Any second submission while processing is in progress uses the exact AC-46 duplicate message and creates exactly one reference

### 8.2 Assistant target rules

All 19 target onboarding fields from assistant PRD Section 3.5 must be validated before fill:

1. Legal name
2. Trading name
3. Legal form
4. Country of incorporation
5. Company registration number
6. LEI
7. EU VAT/TIN
8. Registered office street
9. Registered office postal code
10. Registered office city
11. Registered office country
12. Industry/NACE
13. Full legal name
14. Date of birth
15. Nationality
16. Country of residence
17. Role/title
18. Role/position
19. Ownership percentage

Additional validation:

- LEI exactly 20 alphanumeric.
- Date of birth >=18 on extraction date.
- BO ownership share 25.00–100.00.
- Combined BO ownership <=100.00.
- Maximum 10 BO entries.
- Stage 4/assistant consent fields are never equivalent.

## 9. Error and status contract

| Condition | HTTP/action | Extraction progress status | Carry-over / mutation |
|---|---|---|---|
| Upload attempted before consent | `4xx` consent response | `Consent required` | No upload, extraction, or session field mutation |
| Accepted upload starts | Async upload acceptance | `Reading document` | No field or carry-over mutation before terminal validation |
| Recognized document; all accepted candidates processed | Terminal result available | `Completed` | Recognized file carried forward; prepared blank fills applied atomically |
| Recognized document with low/invalid candidates | Terminal result available | `Completed with warnings` | Recognized file carried forward; valid candidates apply and rejected fields retain prior state |
| `Unrecognised` readable document | Terminal result available | `Completed with warnings` | `Not carried forward`; no fields changed |
| Unreadable or zero-readable-content document | Terminal result available | `Completed with warnings` | `Not carried forward`; no fields changed |
| Deadline reached at 300.00 seconds | Poll returns terminal result | `Timed out` | Prior fields/uploads unchanged; cleanup and lock release |
| Provider, network, schema, or temporary system failure | Poll returns terminal result | `Failed` | Prior fields/uploads/history unchanged; cleanup and lock release |
| Submitted application upload | Reject with `409`; extraction status unchanged | No new status | No change |
| Concurrent same-session upload | Reject with `409`; running job uninterrupted | No new status | No change |
| Unsupported format or oversize file | Reject with assistant format/size error; no job | No new status | No upload-list or field mutation |

`Rejected` is an action outcome, not an accepted `Extraction progress status`. The PRD's spelling is `Unrecognised` in the UI/domain display; an internal uppercase enum may use `UNRECOGNIZED`. Duration is a decimal number rendered to exactly two decimal places; the hard terminal timeout value is `300.00`.

## 10. Operational guarantees

- Submission has a per-session synchronized/lock guard and returns one reference.
- A successful submitted-snapshot commit publishes one in-process decision event; duplicate delivery is idempotently suppressed per application reference.
- The decision agent evaluates all six rules without short-circuiting, and only atomically commits a complete Active/Rejected decision.
- Decision timeout, reference-data outage, and system failure leave the application Submitted with no customer identifier or partial decision record.
- Completed decision records and their rule outcomes are immutable.
- The assistant extraction lock is a per-session `AtomicBoolean`.
- Extraction uses asynchronous execution and a bounded coordinator wait of `Future.get(300L, TimeUnit.SECONDS)`; the frontend receives upload progress immediately and polls for the terminal result.
- Lock release, temp cleanup, and terminal status publication occur in `finally`.
- Client submission remains a separate flow and must complete within 5 seconds or enter its own AC-45 failure path without persisting a partial reference. The assistant's 300.00-second timer does not extend or replace that client deadline.
- Sign-out and session expiry invoke the same cleanup service.
- Session removal deletes the session upload/temp directory recursively for that resolved session ID only.
- No browser files or extraction artifacts survive sign-out.
- In-memory state is not a draft store. Reload/browser loss discards the active session.

## 11. Full Client PRD Traceability

| PRD AC | Architecture coverage |
|---|---|
| AC-01–03 | Session start and Stage 1–2 navigation |
| AC-04 | BO add, limit and combined-total recalculation |
| AC-05 | Stage 3 validation and Stage 4 navigation |
| AC-06 | Stage 4 validation and Stage 5 navigation |
| AC-07 | Direct/assistant verified Stage 5 upload |
| AC-08 | Submission pipeline, reference, timestamp, lock |
| AC-09 | Session snapshot back navigation |
| AC-10 | Alternate Stage 3 declaration and senior official |
| AC-11 | Senior official Stage 3 completion |
| AC-12 | BO update and total recalculation |
| AC-13 | BO remove and total recalculation |
| AC-14 | Optional fields and optional articles |
| AC-15 | Replace direct/assistant document |
| AC-16 | New blank session; preserve read-only submitted snapshot |
| AC-17 | Full unsubmitted sign-out cleanup |
| AC-18 | Entry guard |
| AC-19 | Submitted modification guard |
| AC-20–23 | Stage 1/2 mandatory and format validation |
| AC-24–28 | DOB/email/telephone Stage 2 validation |
| AC-29–33 | Stage 3 no-owner, owner limit, age, share, combined share |
| AC-34–35 | Senior official fields and age |
| AC-36–40 | Banking and Stage 4 GDPR validation |
| AC-41–42 | Direct upload format/size |
| AC-43–44 | Submission mandatory document checks |
| AC-45 | Temporary submission failure and retry snapshot preservation |
| AC-46 | Submission processing lock |

### 11.1 Client brownfield field and stage traceability

| PRD section | Existing implementation | Architecture resolution |
|---|---|---|
| Stage 1 fields Section 3.1 | Legal name, trading name, legal form, incorporation country, registration number, optional LEI, VAT/TIN, registered address/city/postal/country, NACE | Preserve existing backend/frontend payload names and validate all mandatory fields plus exactly 20 alphanumeric LEI only when provided |
| Stage 2 fields Section 3.2 | Full name, role/title, DOB, nationality, address, country, email, telephone | Preserve strict `dd/MM/yyyy` format, strict calendar-date validation, `>=18` calendar age, valid email, and `+` international telephone validation |
| Stage 3 fields Sections 3.3–3.4 | Owner list, alternative declaration, senior official and PEP declarations | Preserve 1–10 owner rule, `25.00%–100.00%` per owner, combined `<=100.00%`, DOB `>=18`, senior-official mandatory/age validation, and the frontend 10-owner guard before opening the add form |
| Stage 4 fields Section 3.5 | Turnover, transaction countries, source of funds, privacy acknowledgement, data consent | Preserve `>0.00` turnover, at least one country, `<=500` characters, and two independent GDPR flags; assistant consent never populates or substitutes these flags |
| Stage 5 fields Section 3.6 | Certificate, optional articles, identity document | Preserve PDF/JPEG/PNG and `<=10 MB` per file, with magic/content verification; replacement swaps one matching document only after successful new-file storage; submission requires certificate and identity |
| Submission Section 3.7 | Reference, status, timestamp, summaries, read-only status | Preserve the single-reference submission lock, 5-second completion bound, AC-45 no-partial-reference failure, exact AC-46 duplicate behavior, and read-only snapshot |

## 12. Full Assistant PRD Traceability

| PRD AC | Architecture coverage |
|---|---|
| AC-01 | Root drawer, existing active stage unchanged |
| AC-02 | First-upload consent gate |
| AC-03 | Two assistant consent flags in unified session |
| AC-04 | Verification, classification, async timer |
| AC-05 | 300-second extraction and result contract |
| AC-06 | Blank-fill transaction and assistant markers |
| AC-07 | Verified document map and Stage 5 carry-over |
| AC-08 | Subsequent upload skips consent |
| AC-09 | Drawer minimised state retains unified session |
| AC-10 | Drawer reopen restores transcript/uploads/status/overwrites |
| AC-11 | Drawer close state retained |
| AC-12 | Differing extracted value queues overwrite |
| AC-13 | Replace and marker/queue resolution |
| AC-14 | Keep and queue resolution |
| AC-15 | Identical value skip |
| AC-16 | Manual edit marker clearing |
| AC-17 | New identical-type file replaces Stage 5 item |
| AC-18 | Low-confidence skipped warning and valid fills |
| AC-19 | Invalid-field skipped warning and valid fills |
| AC-20 | Sign-out destroys all active assistant state/files |
| AC-21 | Assistant entry/session guard |
| AC-22 | Privacy notice consent blocker |
| AC-23 | Extraction consent blocker |
| AC-24 | Stage 4 consent remains separate |
| AC-25 | Unsupported format rejection |
| AC-26 | >10 MB rejection |
| AC-27 | Unrecognised type and no carry-over |
| AC-28 | Unreadable/no content and no carry-over |
| AC-29 | Timeout, unchanged fields, lock release |
| AC-30 | Per-session concurrent lock rejection |
| AC-31 | Submitted upload rejection |
| AC-32 | Failure preserves state/uploads/history and releases lock |
| AC-33 | Under-18 DOB skipped |
| AC-34 | Invalid LEI skipped |
| AC-35 | BO share below 25 skipped |
| AC-36 | Combined ownership >100 skipped |
| AC-37 | 11th BO blocked |

### 12.1 Assistant Section 3.1–3.5 field traceability

| Section | Coverage |
|---|---|
| 3.1 Interface fields | Drawer state, transcript, upload input, extraction status, uploaded list |
| 3.2 Consent fields | Two independent booleans and confirmation action |
| 3.3 Extraction results | Type, 2-decimal duration, populated summary, skipped warnings, markers, carry-over status |
| 3.4 Overwrite fields | Canonical target, existing/proposed values, Replace/Keep decisions |
| 3.5 19 target fields | Canonical field map and validation/merge rules in Section 8 |

### 12.2 AC implementation ownership matrix

Each row names both implementation owners so no assistant behavior remains assigned only to a broad service.

| AC | Backend owner | Frontend owner |
|---|---|---|
| AC-01 | `AssistantService` returns state for an authenticated active `sessionId`; no wizard mutation | Root `AssistantDrawer`, wizard remains on active stage |
| AC-02 | `AssistantService` reports `Consent required` and blocks upload until both flags | Assistant consent panel and upload control |
| AC-03 | `AssistantController`/`AssistantService` stores the two assistant-only flags in `OnboardingSession` | Consent form confirmation action; never writes Stage 4 fields |
| AC-04 | `AssistantController`, `FileStorageService`, `ExtractionJobService`, mapper/classifier | Assistant upload starts async job and shows `Reading document` |
| AC-05 | `ExtractionJobService` owns the one `300.00`-second pipeline deadline and terminal response | Status/poll component displays result and exactly two decimal places |
| AC-06 | `AssistantFieldValidationService` and `AssistantMergeService` apply blank fills/markers atomically | Shared store patches only the Stage 1–3 eligible fields, renders markers/summary; Stage 5 is carry-over, Stage 4 is excluded |
| AC-07 | `AssistantMergeService` links a verified recognized file into the existing document map | Stage 5 renders the carried file, name, and size without re-upload |
| AC-08 | Consent flags permit later uploads without repeating prompts | Upload control skips consent UI for the active session |
| AC-09 | Interface state and all assistant state remain on `OnboardingSession` | Drawer minimise action preserves open wizard and stage state |
| AC-10 | `AssistantService` returns transcript/uploads/status/overwrites | Drawer reopen renders the preserved session snapshot |
| AC-11 | `AssistantService` persists `Closed` interface state without destroying assistant data | Drawer close action leaves wizard active and state retained |
| AC-12 | `AssistantMergeService` queues canonical target, existing value, and proposed value | Overwrite confirmation renders both values |
| AC-13 | `AssistantService` applies one prepared overwrite, marks it assistant-filled, removes request | Replace action updates shared session and removes request UI |
| AC-14 | `AssistantService` keeps existing value and removes request | Keep action updates shared session without marker change |
| AC-15 | `AssistantMergeService` omits identical-value overwrite requests | No overwrite prompt; existing form remains unchanged |
| AC-16 | Stage mutation services clear canonical marker for manually changed fields | Stage 1–5 controls submit marker-clear with manual edits |
| AC-17 | `FileStorageService` and merge pipeline replace same-type document only after successful storage and re-extract | Upload/status component reports replacement; Stage 5 refreshes from unified session |
| AC-18 | Validator skips `LOW`/below-threshold fields, adds field warning, retains other valid fills | Skipped-fields panel highlights named field and renders exact warning |
| AC-19 | Validator rejects field-rule failure, records reason, retains other valid fills | Skipped-fields panel names field/reason and renders exact warning |
| AC-20 | `SessionCleanupService`, store removal, and file-directory deletion wipe active client/assistant state | Sign-out clears local session/store before returning to signed-out state |
| AC-21 | Existing session entry guard returns 401/403 and exposes no assistant DTO | Assistant remains unavailable and renders exact authentication error |
| AC-22 | Consent command rejects missing privacy acknowledgement without starting upload | Consent panel keeps both fields visible and renders exact error |
| AC-23 | Consent command rejects missing explicit extraction consent | Consent panel keeps prompt visible and renders exact error |
| AC-24 | Stage 4 validation reads only Stage 4 flags; assistant flags never substitute | Stage 4 form blocks continue and renders its own GDPR error |
| AC-25 | Shared file verification rejects unsupported format before storage/AI | Upload renders exact assistant format error |
| AC-26 | Shared verification rejects `>10 MB` before storage/AI | Upload renders exact assistant size error |
| AC-27 | Classifier sets display type `Unrecognised`, no fields, `Not carried forward` | Status/skipped UI renders exact unrecognised error |
| AC-28 | Text/OCR result with zero readable content becomes warning terminal state | Upload status permits clearer retry/manual entry |
| AC-29 | Job coordinator times out, no merge, releases lock and cleans files | Poll state becomes `Timed out`; forms/uploads/history remain unchanged |
| AC-30 | Per-session `AtomicBoolean` returns `409` without disturbing active job | Upload renders exact concurrent request error |
| AC-31 | Assistant session guard rejects submitted session upload with `409` | Assistant upload disabled/read-only response handling |
| AC-32 | Failure terminal state preserves state/files/history and releases lock | Status renders exact temporary-failure retry/manual message |
| AC-33 | Adult-date rule skips under-18 candidate only and records warning | Skipped-fields warning names date-of-birth field |
| AC-34 | LEI rule accepts exactly 20 alphanumeric characters only | Skipped-fields warning renders exact LEI message |
| AC-35 | Ownership rule rejects share below `25.00%` without adding owner share | Skipped-fields warning renders exact share message |
| AC-36 | Merge computes proposed total from current session and existing queued entries | No session change; exact combined-total warning rendered |
| AC-37 | Merge checks current plus accepted proposed owners before creating an eleventh | No eleventh owner; exact maximum-owner warning rendered |

### 12.3 Exact assistant message contract

All messages below are normative and must not be paraphrased by backend exceptions or frontend components. Acceptance criteria without a listed message in the PRD have no required text.

| AC | UI message | Back-end message |
|---|---|---|
| AC-02 | `Review the privacy notice and confirm consent to automated document extraction before uploading.` | — |
| AC-03 | `Consent recorded for automated document extraction during the current session.` | — |
| AC-04, AC-08 | `Document received. Reading document details now.` | — |
| AC-06 | `Matching blank fields have been filled from the uploaded document. Review all populated values before submitting.` | — |
| AC-07 | `Verified document carried forward to stage five.` | — |
| AC-12 | `Confirm whether to replace your existing value with the value extracted from the document.` | — |
| AC-13 | `Existing field value replaced with the extracted value.` | — |
| AC-14 | `Existing field value kept unchanged.` | — |
| AC-17 | `Updated document received and linked to stage five. Reading document details now.` | — |
| AC-18 | `One or more extracted values have low confidence and were skipped. Enter the highlighted fields manually.` | `Low-confidence extracted field skipped for manual entry.` |
| AC-19 | `One or more extracted values failed field validation and were skipped. Enter the highlighted fields manually.` | `Invalid extracted field value skipped.` |
| AC-21 | `Authentication is required before using the onboarding assistant.` | `Unauthenticated access to onboarding assistant rejected.` |
| AC-22 | `Acknowledge the privacy notice before enabling automated document extraction.` | `In-assistant privacy notice acknowledgement missing.` |
| AC-23 | `Provide explicit consent for automated document extraction before uploading.` | `Automated document extraction consent missing.` |
| AC-24 | `Complete both mandatory GDPR acknowledgements on stage four before continuing.` | `Stage four GDPR acknowledgements remain mandatory.` |
| AC-25 | `Upload files in PDF, JPEG, or PNG format only.` | `Assistant rejected unsupported file format.` |
| AC-26 | `Each uploaded file must not exceed 10 MB.` | `Assistant rejected file exceeding 10 MB.` |
| AC-27 | `Document type not recognised. Upload a Certificate of incorporation, Articles of association, or Identity document.` | `Uploaded document type outside onboarding scope.` |
| AC-28 | `The uploaded document cannot be read. Upload a clearer copy or enter the details manually.` | `No readable content extracted from document.` |
| AC-29 | `Reading the document exceeded the 5-minute time limit. No fields were changed. Retry or enter details manually.` | `Document extraction timed out after 300 seconds.` |
| AC-30 | `Wait until the current document finishes reading before uploading another file.` | `Concurrent document extraction attempt blocked.` |
| AC-31 | `Submitted applications are read-only and cannot be updated by the assistant.` | `Assistant update blocked on submitted application.` |
| AC-32 | `Document reading failed due to a temporary system error. Retry the upload or enter details manually.` | `Document extraction failed due to system error.` |
| AC-33 | `Extracted date of birth indicates an age below 18 years and was skipped. Enter a valid date of birth manually.` | `Extracted birth date below minimum age 18.` |
| AC-34 | `Extracted Legal Entity Identifier failed the 20-character alphanumeric rule and was skipped.` | `Extracted LEI failed 20-character alphanumeric validation.` |
| AC-35 | `Extracted ownership percentage is below 25.00% and was skipped. Review stage three manually.` | `Extracted beneficial owner share below 25.00%.` |
| AC-36 | `Extracted beneficial owner entry exceeds 100.00% combined ownership and was skipped.` | `Extracted share exceeds 100.00% combined ownership.` |
| AC-37 | `Maximum of 10 beneficial owners already reached. Additional extracted entries were skipped.` | `Auto-fill blocked above 10 beneficial owners.` |

## 13. Decision Agent Architecture

### 13.1 Lifecycle and event flow

The decision agent is a deterministic post-submission policy evaluator, not part of Gemini extraction:

1. The client validates and commits Stage 5 submission, freezes the complete submitted snapshot, and assigns the existing `PC-EU-YYYY-NNNNNN` application reference.
2. After the snapshot is recorded successfully, `OnboardingService` publishes an internal `ApplicationSubmittedEvent` containing the application reference and submission timestamp. It does not create another session or copy of mutable onboarding state.
3. `DecisionTriggerListener` resolves the immutable snapshot from `InMemorySubmittedApplicationStore` and calls `DecisionConcurrencyGuard.tryAcquire(applicationReference)`.
4. If not already decided or running, `DecisionEvaluationService` starts the 300.00-second timer and evaluates all six rules independently against the frozen snapshot and the configured policy reference lists.
5. After all six results are available, the service creates exactly one immutable decision record:
   - All six `Pass`: outcome and application status become `Active`; generate one `PC-CUST-YYYY-NNNNNN`.
   - One or more `Fail`: outcome and application status become `Rejected`; do not generate a customer identifier; retain every failed rule and plain-language reason.
6. Store the complete decision record and lifecycle status atomically in memory, then release the per-application lock in `finally`.
7. If timeout, system failure, or required reference-list failure occurs before completion, do not store any decision record or customer identifier. Keep application status `Submitted for compliance review` and release the lock.

The submission event must be emitted only after the submitted snapshot has been successfully stored. The bootcamp implementation uses an in-process Spring application event and bounded asynchronous executor; it does not add a message broker. Since both submitted snapshots and event work are in memory, process restart loses this non-production state and cannot guarantee durable event replay. Durable delivery is a future production concern and is outside this monorepo's current no-database design.

### 13.2 Six policy evaluations

All six rules run for every complete evaluation; a failing rule never short-circuits later checks. Every completed record stores one `Pass` or `Fail` result per rule identifier and a plain-language reason for each failure.

| Rule | Deterministic evaluation |
|---|---|
| **POL-01 — EU incorporation and domicile** | Pass only when both `Country of incorporation` and `Registered office country` are in the configured EU member-state list. A failure identifies which country failed. |
| **POL-02 — No Politically Exposed Persons** | When the alternative declaration is false, pass only if every beneficial owner's PEP declaration is `No`. When the alternative declaration is true, evaluate the senior managing official's PEP declaration instead. |
| **POL-03 — Turnover ceiling** | Pass when expected annual turnover is less than or equal to EUR 50,000,000.00. Exactly EUR 50,000,000.00 passes. |
| **POL-04 — Permitted industry sector** | Pass when the submitted NACE Rev. 2.1 code is not in the configured prohibited-sector list. Compare canonical codes, not user-facing descriptions. |
| **POL-05 — Permitted transaction geographies** | Pass only when none of the submitted primary transaction countries is in the configured sanctioned and high-risk jurisdiction list. Record all violating countries in the failure reason. |
| **POL-06 — Completeness and verified documents** | Pass when all mandatory client fields are present, both Stage 4 GDPR acknowledgements are true, and the Certificate of incorporation and Identity document are present and verified. Do not penalize omitted optional fields or Articles of association. |

Rule names, IDs, accepted values, and threshold above are fixed by `prd-decision-agent.md`. EU members, prohibited NACE sectors, and sanctioned/high-risk jurisdictions must come from configured bank reference data. Do not invent, infer, or silently substitute these lists. Validate required list availability before completing evaluation; if a required list is missing or unavailable, abort without a decision, leave the application Submitted, and report the prescribed reference-list error.

### 13.3 Decision record and identifiers

`DecisionRecord` is immutable once stored and contains all fields from decision PRD Section 3.3:

- Unique sequential identifier `PC-DEC-YYYY-NNNNNN`.
- Existing application reference `PC-EU-YYYY-NNNNNN`.
- Outcome `Active` or `Rejected`.
- Decision mode `Fully automated`.
- Corporate customer identifier `PC-CUST-YYYY-NNNNNN` only for `Active`; null/blank for `Rejected`.
- Decision timestamp displayed in `dd/MM/yyyy HH:mm:ss`.
- Evaluation duration in seconds formatted to two decimal places, not exceeding `300.00`.
- Exactly six read-only per-rule outcomes.
- Record lock status `Read-only`.

Use thread-safe year-scoped sequential generators for the decision record and customer identifier. Generate the corporate customer identifier only after all six rules pass and immediately before the atomic commit. Failed evaluation, rejection, timeout, or infrastructure failure must consume no customer identifier. Store the outcome, lifecycle status, record, and generated ID in one atomic in-memory operation so no partial Active state is visible.

Because this bootcamp architecture explicitly uses in-memory stores, sequential counters and decision records are unique only for the lifetime of the running process. Restart-safe uniqueness and retention require durable storage, which is not part of this design.

### 13.4 Concurrency, idempotency, and timeout

- `DecisionConcurrencyGuard` uses one per-application `AtomicBoolean`; it is not a global lock.
- Duplicate event while evaluation is running is ignored; the first evaluation continues.
- Before starting work, check the decision store and submitted snapshot status. Existing `Active`/`Rejected` results are never evaluated or rewritten.
- A completed record has a read-only guard. Any update/delete attempt returns the PRD's exact read-only error.
- The timer starts at successful Stage 5 submission and covers rule evaluation, record construction, and atomic store transition.
- At more than 300.00 seconds, interrupt/cancel the evaluation, discard all uncommitted results, leave status `Submitted for compliance review`, generate no customer ID, create no partial record, and release the lock in `finally`.
- Temporary infrastructure failure follows the same no-partial-commit behavior and keeps the application Submitted.
- Reference-data unavailability is a distinct failure with its own PRD message and same no-partial-commit behavior.

The submission flow returns immediately with the Submitted confirmation while the decision evaluation runs. The outcome API exposes `Evaluating` only as transient UI state; it is not a decision record or a change to the Submitted application status. The decision result is published to the Angular shared store by refresh/polling against the same application session; no page reload is needed.

### 13.5 API and customer outcome integration

Extend the existing onboarding API; do not introduce `/api/decision/sessions/{decisionSessionId}` or another session namespace:

| Method | Endpoint | Behavior |
|---|---|---|
| GET | `/api/onboarding/sessions/{sessionId}/decision` | Return the submitted application's current status and, when complete, its immutable decision outcome |
| GET | `/api/onboarding/applications/{applicationReference}/decision` | Return the completed outcome to the authenticated owner of that submitted application |

The application reference is not an authorization secret. The second endpoint must verify ownership using the same authenticated identity context established on portal entry; it must never return a decision solely because a caller knows the reference. The current prototype does not implement external authentication or an identity-to-application ownership repository. Until that existing authenticated identity context is available, expose the decision only through the active existing `sessionId` guard; do not invent a separate login/token mechanism. Post-sign-out/re-entry retrieval requires the existing authentication integration to provide ownership context.

The client confirmation view subscribes to the same session store, shows the Submitted state while evaluation is running, and updates in place to the PRD's Active or Rejected outcome. Active display includes application reference, corporate customer identifier, and decision timestamp. Rejected display includes application reference, decision timestamp, and every failed rule identifier and reason. The decision record and its rule outcomes are never editable.

The UI must preserve these decision PRD messages verbatim:

| Situation | UI message | Back-end message |
|---|---|---|
| Evaluation started | `Automated onboarding decision evaluation started.` | — |
| Active decision completed (AC-03) | `Your corporate client onboarding application has been approved and your account status is now Active.` | — |
| Active customer outcome (AC-05) | `Your corporate client account is Active.` | — |
| Generic rejection | `Your corporate client onboarding application has been rejected because it did not meet bank onboarding policy rules.` | `Application rejected under automated policy rule POL-01.` (for POL-01 rejection; for other rules use the exact corresponding PRD message) |
| Multiple rejection rules | `Your corporate client onboarding application has been rejected. Review the listed policy reasons.` | `Application rejected on multiple automated policy rules.` |
| Timeout | `Automated onboarding decision evaluation exceeded the 5-minute time limit. Application remains Submitted for compliance review.` | `Onboarding decision evaluation timed out after 300 seconds.` |
| Temporary system failure | `Automated onboarding decision evaluation failed due to a temporary system error. Application remains Submitted for compliance review.` | `Onboarding decision evaluation failed due to system error.` |
| Policy lists unavailable | `Required bank policy reference lists are unavailable. Application remains Submitted for compliance review.` | `Bank policy reference list unavailable during evaluation.` |
| Duplicate while running | `Onboarding decision evaluation is already in progress for the application.` | `Duplicate concurrent onboarding decision trigger blocked.` |
| Already Active | `The onboarding application has already been decided as Active.` | `Decision trigger ignored for already Active application.` |
| Already Rejected | `The onboarding application has already been decided as Rejected.` | `Decision trigger ignored for already Rejected application.` |
| Read-only record | `Completed onboarding decision records are read-only and cannot be modified.` | `Modification blocked on read-only Active decision record.` or `Modification blocked on read-only Rejected decision record.` |

Rule-specific rejection UI text is `Your corporate client onboarding application has been rejected because it did not meet bank onboarding policy rules.`. Each failed rule has its PRD-prescribed back-end reason: `Application rejected under automated policy rule POL-01.`, `Application rejected under automated policy rule POL-02.`, `Application rejected under automated policy rule POL-03.`, `Application rejected under automated policy rule POL-04.`, `Application rejected under automated policy rule POL-05.`, or `Application rejected under automated policy rule POL-06.`.

### 13.6 Frontend and file impact

| Existing/new file | Decision-agent integration |
|---|---|
| `backend/.../service/OnboardingService.java` | Publish `ApplicationSubmittedEvent` only after successful snapshot commit |
| `backend/.../repository/InMemorySubmittedApplicationStore.java` | Hold submitted snapshot and lifecycle status; atomic commit with decision record |
| `backend/.../dto/ConfirmationResponse.java` | Extend/compose outcome status without changing existing client summary fields |
| `backend/.../domain/SessionStatus.java` or submitted snapshot status | Represent Submitted, Active, and Rejected separately from editable wizard stages |
| `backend/.../decision/**` | Trigger listener, evaluation/rules, lists, locks, IDs, record, and store |
| `backend/.../config/OnboardingProperties.java` | Configure decision executor, evaluation duration, and policy reference data |
| `frontend/.../core/models/onboarding.models.ts` | Add rule outcome and decision outcome types |
| `frontend/.../core/services/onboarding.service.ts` | Poll decision status using the existing session/application context |
| `frontend/.../features/onboarding/confirmation-view/**` | Render Submitted progress then Active/Rejected result and all failed reasons |
| `frontend/.../features/onboarding/decision-outcome/**` | Optional reusable pending/result display |

Decision evaluation must not call Gemini. All six policy rules are deterministic comparisons over the immutable submission snapshot and configured reference data.

## 14. Full Decision Agent PRD Traceability

| PRD AC | Architecture coverage |
|---|---|
| AC-01 | Submission event, per-application lock, 300.00-second timer, immediate in-process trigger |
| AC-02 | Evaluate all six rule implementations independently and store each result |
| AC-03 | All six pass => atomic Active transition, customer ID, timestamp, immutable record |
| AC-04 | Read-only record and per-rule outcomes; release lock |
| AC-05 | Authenticated Active customer outcome fields |
| AC-06 | End-to-end <=300.00 seconds and stored evaluation duration |
| AC-07 | POL-03 inclusive ceiling at exactly EUR 50,000,000.00 |
| AC-08 | POL-06 allows omitted optional fields and optional Articles of association |
| AC-09 | POL-02 uses senior managing official PEP when alternative declaration selected |
| AC-10 | POL-01 incorporation-country failure => Rejected, no customer ID |
| AC-11 | POL-01 registered-office-country failure => Rejected, no customer ID |
| AC-12 | POL-02 beneficial-owner PEP `Yes` => Rejected |
| AC-13 | POL-02 senior-official PEP `Yes` => Rejected |
| AC-14 | POL-03 turnover > EUR 50,000,000.00 => Rejected with threshold reason |
| AC-15 | POL-04 prohibited NACE code => Rejected |
| AC-16 | POL-05 sanctioned/high-risk transaction country => Rejected |
| AC-17 | POL-06 missing mandatory field, Stage 4 acknowledgement, or verified required document => Rejected |
| AC-18 | Retain and display every failed rule and reason for multi-rule rejection |
| AC-19 | No trigger, decision record, or customer ID for unsubmitted sessions |
| AC-20 | Timeout leaves Submitted, creates no ID/partial record, releases lock |
| AC-21 | System failure leaves Submitted, creates no ID/partial record, releases lock |
| AC-22 | Required list unavailable => abort without decision/ID, release lock |
| AC-23 | Duplicate while running ignored; exactly one completed record |
| AC-24 | Duplicate trigger for Active ignored; record remains unchanged |
| AC-25 | Duplicate trigger for Rejected ignored; record remains unchanged |
| AC-26 | Active decision record modification rejected |
| AC-27 | Rejected decision record modification rejected |

### 14.1 Decision PRD field traceability

| PRD section | Architecture coverage |
|---|---|
| 3.1 Trigger/application inputs | Event carries existing reference, trigger timestamp, Submitted status; immutable snapshot supplies all client fields, PEP data, banking/GDPR values and verified documents |
| 3.2 Rule evaluation | Six fixed IDs/names/results/reasons and policy lists in Section 13.2 |
| 3.3 Decision record | Immutable record fields and formats in Section 13.3 |
| 3.4 Customer outcome display | Authenticated Active/Rejected response and confirmation view in Section 13.5 |
