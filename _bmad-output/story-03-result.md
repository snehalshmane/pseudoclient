---
title: "Persistent assistant drawer and isolated consent"
ticket: "story-03"
source: "docs/stories/story-03-assistant-drawer-consent.md"
status: built
interactive: true
review: "medium"
baseline_revision: "eab30e17824eaeaa014f7582f5ffe4c6fddd034f"
---

## Verification & AC Proof

| ID | Implementation | Executed Test / Command | Observed Result |
|---|---|---|---|
| AC-02 | `assistant-drawer.ts` and `assistant-drawer.html` keep the consent prompt closed until Upload document is clicked and never open the picker in that transition. | Angular component spec and `cd frontend && npm run build` | Component test source added; production build passed. Browser execution NOT VERIFIED because Chrome is unavailable. |
| AC-03 / AC-22 / AC-23 | Consent confirmation remains disabled until both independent flags are selected; API failures map to exact UI messages in `assistant-drawer.ts`. | Backend integration suite and live `POST /api/onboarding/sessions` plus `PUT /api/assistant/sessions/{id}/consent` | Maven suite passed; live AC-22 returned HTTP 400 with the exact backend message. |
| AC-08 | The consented drawer opens the file picker directly through `initiateUpload()`. | Angular component spec and production build | Component test source added; build passed. Browser execution NOT VERIFIED. |
| AC-09 / AC-10 / AC-11 | Existing server-backed `assistantInterfaceState` transitions retain session state. | Backend integration suite | Maven suite passed. |
| E02-REQ-02 | `AssistantService.uploadDocument` rejects missing privacy or extraction consent before file storage. | `mvn -q test` | Passed. |
| E02-REQ-03 / AC-24 | Stage 4 retains separate GDPR fields and its existing backend validator remains authoritative. | Existing backend integration suite | Maven suite passed. |

## Review

Executed medium-depth review with the code-review agent. Verdict: one confirmed defect found and fixed: consent API failures now map to the exact AC-22/AC-23 UI messages instead of backend messages. Rejected findings: none. Remaining coverage gap: Angular Karma component execution was NOT VERIFIED because the configured Chrome binary is unavailable.
