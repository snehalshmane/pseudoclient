# Epic 3 — Hardened Upload Pipeline, 300s Timer & Concurrency Lock

**Status:** Approved

## Outcome

Accept only eligible assistant uploads, extract document text locally, send only bounded normalized text to the consented Gemini mapping service, and run the complete pipeline asynchronously with a session-scoped lock and an exact 300.00-second ceiling. Leave the session unchanged on timeout or system failure.

## Requirements

- **E03-REQ-01 — Guard upload eligibility:** the system shall reject submitted sessions, uploads without assistant consent, unsupported formats, and files over 10 MB before extraction starts.
- **E03-REQ-02 — Serialize per-session extraction:** the system shall permit at most one active extraction per onboarding session and reject another upload with HTTP 409 while the first is running.
- **E03-REQ-03 — Bound and clean extraction:** the system shall run local text extraction, OCR, Gemini mapping, response validation, and merge preparation asynchronously for no more than 300.00 seconds, report duration to two decimal places, preserve the pre-extraction fields on timeout/failure, release the lock, and remove temporary extraction files.
- **E03-REQ-04 — Protect the processor boundary:** the system shall call Gemini only after in-assistant consent for an active authenticated unsubmitted session, use HTTPS and a bounded text/schema payload, and keep the API key out of source, application configuration, browser code, logs, and version control.

## Invariants & Boundaries

- **INV-1 — Session-local lock:** extraction concurrency uses a lock on the onboarding session, never a global lock.
- **INV-2 — No partial merge:** validation and merge planning complete before any extracted field mutation; timeout and failure apply no merge.
- **INV-3 — Shared file rules:** supported formats are PDF, JPEG, and PNG; maximum size is 10 MB.
- **INV-4 — Local-first extraction:** PDFBox/Tesseract extract normalized text locally; document bytes and filesystem paths are not sent to Gemini.
- **INV-5 — Secret and request safety:** the Gemini API key is injected from the process environment or secret store; model input treats document text as untrusted, has no tools or document-download capability, and requests only allowlisted JSON.
- Document classification and field merge behavior are delivered by Epic 4; verified Stage 5 replacement behavior is delivered by Epic 5.
- Gemini is the configured third-party mapper; provider configuration and deterministic local validation are part of this upload journey.

## Stories

- [Story 04 — Guarded upload, asynchronous extraction, timeout, and lock release](../stories/story-04-upload-pipeline-timer-lock.md)

## Done when

- AC-04–AC-05, AC-25–AC-26, and AC-29–AC-32 pass through the API and assistant UI.
- Requests are read-only after submission; invalid files do not alter session/uploads.
- Timeout reports `300.00`, changes no onboarding fields, releases the lock, and permits retry.
- System failure preserves prior fields, verified uploads, and conversation history, releases the lock, and cleans temporary files.
- API credentials are server-side only; missing credentials, provider rate limits, authentication errors, outages, and network failures preserve session state and produce the specified failed-extraction outcome.
- The 300.00-second budget covers the whole local PDF/OCR + Gemini + schema/validation preparation pipeline.

## References

- assistant PRD — `docs/reference/prd-assistant.md`, AC-04–AC-05, AC-25–AC-26, AC-29–AC-32, Section 3.3
- architecture — `docs/architecture.md`, Sections 5.3–5.5, 5.8, 9–10
