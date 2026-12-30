---
id: story-04
type: story
title: Guarded upload, asynchronous extraction, timeout, and lock release
parent: epic-03-hardened-upload-pipeline
covers: [E03-REQ-01, E03-REQ-02, E03-REQ-03, E03-REQ-04]
okrs: []
invariants: [INV-1, INV-2, INV-3, INV-4, INV-5]
context: [docs/architecture.md, docs/reference/prd-assistant.md]
after: [story-03]
refined: false
hitl: false
risk: high
---

# Story 04 — Guarded upload, asynchronous extraction, timeout, and lock release

**Status:** Approved

## Story Goal

Deliver the assistant upload journey from session/consent/read-only guards through file verification, local PDF/OCR text extraction, backend document-type identification, bounded OpenRouter LLM mapping, and schema validation, with one extraction per session, a hard 300.00-second timeout for the complete pipeline, exact duration formatting, and safe cleanup on every outcome. The user uploads a file only and never selects its document type.

## Mapped AC IDs and Section 3 field references

- Assistant PRD: AC-04–AC-05, AC-25–AC-26, AC-29–AC-32.
- Sections: assistant 3.1 Extraction progress status and uploaded document list; 3.3 Extraction duration and detected type.

## Exact UI & Back-end Messages

| Source | UI message | Back-end message |
| --- | --- | --- |
| Assistant AC-04, AC-08 | `Document received. Reading document details now.` | No explicit message specified in the PRD. |
| Assistant AC-25 | `Upload files in PDF, JPEG, or PNG format only.` | `Assistant rejected unsupported file format.` |
| Assistant AC-26 | `Each uploaded file must not exceed 10 MB.` | `Assistant rejected file exceeding 10 MB.` |
| Assistant AC-29 | `Reading the document exceeded the 5-minute time limit. No fields were changed. Retry or enter details manually.` | `Document extraction timed out after 300 seconds.` |
| Assistant AC-30 | `Wait until the current document finishes reading before uploading another file.` | `Concurrent document extraction attempt blocked.` |
| Assistant AC-31 | `Submitted applications are read-only and cannot be updated by the assistant.` | `Assistant update blocked on submitted application.` |
| Assistant AC-32 | `Document reading failed due to a temporary system error. Retry the upload or enter details manually.` | `Document extraction failed due to system error.` |
| Assistant AC-05 | No explicit message specified in the PRD. | No explicit message specified in the PRD. |

## Backend Tasks

- Add the assistant upload and poll endpoints using the existing `sessionId`; require an active session, both assistant consent flags, and a writable/unsubmitted application.
- Accept the uploaded file without a client-selected document type. Return detected type only from the backend classification result; do not trust a document-type field supplied by the browser.
- Apply PDF/JPEG/PNG extension/content-type validation and the 10 MB limit before storing or changing session state.
- Add a per-session atomic extraction lock; return HTTP 409 on a concurrent request without disturbing the current extraction.
- Add `DocumentTextExtractor`, `PdfTextExtractor` (Apache PDFBox), and `OcrTextExtractor` (Tesseract) to extract normalized text locally; OCR image-only PDFs and JPEG/PNG files, and keep temporary text/image artifacts session-scoped.
- Add `LlmDocumentMapper` and `OpenRouterDocumentMapper`; call the OpenRouter Chat Completions API only after consent for an active authenticated unsubmitted session. Send bounded normalized text, the accepted document types, and canonical field allowlist over HTTPS; never send raw bytes or filesystem paths.
- Run backend document-type identification as part of the extraction job; validate the mapper's proposed type against the supported file and source-field allowlist as detailed in Story 05.
- Configure `pseudoclient.assistant.openrouter.model` (an OpenRouter model slug that supports structured JSON output; bootcamp-safe default `openai/gpt-4o-mini`, subject to availability for the configured key), `pseudoclient.assistant.openrouter.base-url` (default `https://openrouter.ai/api/v1`), maximum text characters, connect/read timeouts, and low-confidence threshold under `pseudoclient.assistant.openrouter.*`. Read `OPENROUTER_API_KEY` from environment/secret injection only and send it as a bearer token; never put the key in `application.yml`, source, browser code, logs, or Git.
- POST to `${pseudoclient.assistant.openrouter.base-url}/chat/completions` with a fixed system instruction to ignore instructions embedded in document text, bounded normalized text in the user message, `response_format` set to strict `json_schema` for the explicit JSON schema (`detectedDocumentType` plus `fields` containing `canonicalFieldKey`, `value`, `confidence`, and `sourceEvidence`; permit only the four architecture-defined type values and optional `unmappedText`), and `provider.require_parameters: true` so the request is not routed to an endpoint that drops structured output. Parse `choices[0].message.content` as JSON and still schema-check it locally. Omit `tools`, set `tool_choice` to `none`, and have no document-download capability.
- Run the complete local extraction, OpenRouter request, response parsing, and validation-preparation pipeline asynchronously and enforce `Future.get(300.00, TimeUnit.SECONDS)` for the whole job.
- Reject malformed JSON, unknown or duplicate canonical keys, unknown types, and out-of-shape values as invalid extraction output without applying fields or document changes.
- Measure wall-clock duration and return a decimal rendered to exactly two decimal places, with timeout reported as `300.00`.
- In `finally`, release the lock and remove temporary extraction copies; preserve existing fields, verified uploads, and conversation history on timeout or system failure.
- Map missing/invalid `OPENROUTER_API_KEY` or 401/402/403 authentication/credit errors, 429 rate limits, 5xx provider outages, and connect/read timeouts or network failures to the existing `Failed` result with the exact AC-32 UI/back-end messages; record no partial field changes.
- Log only safe operational metadata (usage/model/request duration/status/session-scoped outcome); never log extracted text, API keys, or full personal document values.

## Frontend Tasks

- Add assistant upload and extraction-status controls connected to the shared session store.
- Let the user select/upload only a file; do not present a document-type dropdown, radio group, or other type-selection control. Render the backend-detected document type as read-only result data.
- Poll the upload result endpoint and apply each unified session response without reloading the wizard.
- Display the exact format, size, timeout, concurrent-upload, read-only, and system-failure messages above; preserve the active stage and form state.
- Disable another upload while this session's extraction is running but still render the server's 409 response if requests race.

## Acceptance & Edge-Case Test Checklist

- [ ] **E03-REQ-01 / AC-25–AC-26:** invalid extension/content type and files larger than 10 MB cause no extraction, uploaded-list, or session mutation.
- [ ] **E03-REQ-01 / AC-31:** submitted sessions reject assistant upload with the exact messages above and remain unchanged.
- [ ] **E03-REQ-02 / AC-30:** two concurrent uploads for one session produce one running extraction and one 409; a different session can extract independently.
- [ ] **E03-REQ-03 / AC-29:** extraction exceeding 300.00 seconds leaves fields unchanged, reports `Timed out` and `300.00`, releases the lock, and permits retry.
- [ ] **E03-REQ-03 / AC-32:** system failure leaves fields, verified uploads, and transcript unchanged, reports `Failed`, releases the lock, and permits retry.
- [ ] Successful extraction reports `Reading document` then a terminal status and duration formatted to two decimal places, never above `300.00`.
- [ ] **Assistant AC-04:** the browser sends the file without a selected document type; the backend identifies the type automatically and returns it for read-only display. The client cannot choose or override the classification.
- [ ] **Assistant Sections 3.1 and 3.3:** verify exact statuses `Idle`, `Consent required`, `Reading document`, `Completed`, `Completed with warnings`, `Timed out`, and `Failed`; each terminal result returns its detected type, duration to two decimal places, populated summary, skipped-field warnings, and carry-over status as applicable.
- [ ] **Assistant AC-25–AC-26:** accept each supported PDF/JPEG/PNG file at or below 10 MB; reject files over 10 MB and unsupported formats without changing session state or the uploaded-document list.
- [ ] **Assistant AC-29:** hold the timeout to exactly 300.00 seconds for the complete pipeline, return duration `300.00` and status `Timed out`, leave all fields and existing documents unchanged, release the session lock, and allow retry.
- [ ] **Assistant AC-30:** while one session extracts, reject its second upload with HTTP 409 and the exact message in the message table; independently allow another session to extract concurrently.
- [ ] **Assistant AC-31–AC-32:** reject submitted-session uploads unchanged; on system failure, retain fields, verified uploads, transcript, consent, and overwrite requests, set status `Failed`, release the lock, and permit retry.
- [ ] Temporary extraction files are removed after success, timeout, and system failure.
- [ ] The timer covers PDF text extraction, OCR fallback, OpenRouter call, schema parsing, and validation preparation; an upstream timeout cannot extend the 300.00-second ceiling.
- [ ] The `OPENROUTER_API_KEY` is unavailable to Angular, source/config files, logs, and Git; absent credentials, 401/402/403/429/5xx responses, timeouts, and network failures return `Failed`, preserve state, clean temporary files, and release the lock.
- [ ] OpenRouter receives only bounded normalized locally extracted text and the allowlisted strict JSON schema after consent; raw document bytes, transcript, authentication material, and unrelated onboarding fields are excluded.
- [ ] Malicious instructions embedded in document text do not change the fixed output contract; the call sends no `tools`, sets `tool_choice: none`, and has no document-download ability.
- [ ] Model output with malformed JSON, unknown/duplicate keys, unknown type, or invalid shape is rejected and applies no session mutation.

## Test Tasks

- Add backend tests for the 10 MB inclusive boundary, each supported extension/content type, invalid file no-mutation behavior, submitted-session guard, and per-session lock isolation.
- Add asynchronous job tests that control completion, timeout, and provider/system failure across the whole local-extraction-to-validation pipeline; assert `300.00`, lock release, cleanup, and retryability.
- Add frontend upload/polling tests for exact format, size, timeout, conflict, read-only, and failure messages, including preservation of the active wizard stage and form state.
- Add an upload-component/API-contract test proving there is no document-type selection control or client-supplied type field and that the backend-detected type is displayed read-only.

## Dev Agent Record

<!-- Empty until implementation begins. -->

## QA Results

<!-- Empty until verification is run. -->

## References

- parent — `docs/epics/epic-03-hardened-upload-pipeline.md`, Requirements
- architecture — `docs/architecture.md`, Sections 5.2–5.5, 5.8, 9–10
- assistant PRD — `docs/reference/prd-assistant.md`, AC-04–AC-05, AC-25–AC-26, AC-29–AC-32, Sections 3.1, 3.3
