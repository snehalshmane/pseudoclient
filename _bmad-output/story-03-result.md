---
title: "Persistent assistant drawer and isolated consent"
ticket: "story-03"
source: "docs/stories/story-03-assistant-drawer-consent.md"
status: built
interactive: true
review: "medium"
baseline_revision: "55971a4548d42e5d408a3c38df6ee8d8c455577b"
---

## Verification & AC Proof

| ID | Implementation | Executed Test / Command | Observed Result |
|---|---|---|---|
| AC-02 / AC-03 / AC-22 / AC-23 | Two independent consent flags; exact consent UI mappings; no third derived consent flag. | `mvn -q test`; live consent and upload API calls | Backend and build passed; missing privacy returned HTTP 400; valid consent returned HTTP 200. |
| AC-08 | Frontend upload service sends only the file; no document-type control or parameter exists. | `cd frontend && npm run build`; live multipart upload | Frontend build passed; file-only assistant upload returned HTTP 200 after consent. |
| AC-09 / AC-10 / AC-11 | Assistant upload metadata is persisted in `assistantUploads` and returned by the unified session response. | `mvn -q test` | Backend integration suite passed with persisted upload metadata assertions. |
| E02-REQ-02 | Upload guards check both independent flags before storage. | `mvn -q test`; live API test | Missing privacy blocked before storage; valid consent enabled file-only upload. |

## Review

Executed medium-depth final review with the code-review agent. Verdict: no significant issues found after fixing the verified upload-retention finding. The final pass confirmed no third consent flag, no document-type control or client-selected type, exact consent flow, and persisted upload metadata. Angular Karma browser execution remains NOT VERIFIED because Chrome is unavailable.
