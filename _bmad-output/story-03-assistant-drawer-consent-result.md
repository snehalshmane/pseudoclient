---
title: "Persistent assistant drawer and isolated consent"
ticket: "story-03"
source: "docs/stories/story-03-assistant-drawer-consent.md"
status: built
interactive: true
review: "medium"
baseline_revision: "30a1d417bd9dffcc61cfa41a811ed6be91fc1572"
---

## Verification & AC Proof

| ID | Implementation (file:line) | Executed Test / Command | Observed Result |
|---|---|---|---|
| Assistant Sections 3.1-3.2 | `backend/src/main/java/com/pseudoclient/onboarding/domain/OnboardingSession.java`; `frontend/src/app/features/assistant/assistant-drawer/assistant-drawer.ts` | `mvn test -q`; live HTTP state/consent calls | Passed; three interface states and separate consent flags returned and retained |
| E02-REQ-01 / AC-01, AC-09-AC-11 | `frontend/src/app/features/assistant/assistant-drawer/assistant-drawer.ts`; `frontend/src/app/app.ts` | Angular component spec; Angular build | Implemented; stage is not changed by drawer transitions |
| E02-REQ-02 / AC-02-AC-03, AC-08 | `backend/src/main/java/com/pseudoclient/onboarding/assistant/AssistantService.java`; drawer component | `OnboardingFlowIntegrationTest` | Passed; both flags are required before upload |
| E02-REQ-03 / AC-22-AC-24 | `backend/src/main/java/com/pseudoclient/onboarding/assistant/AssistantService.java` | `mvn test -q` | Passed; assistant consent does not populate Stage 4 fields |
| AC-21 | `OnboardingSession`; `AssistantService`; drawer component | Live HTTP guard/state checks | Implemented entry guard and exact UI fallback; full external authentication remains out of scope |
| Root drawer | `frontend/src/app/app.ts` | `npm run build -- --configuration development`; live frontend HTTP check | Passed |
| Gemini provider configuration | `backend/src/main/resources/application.yml` | Configuration and diff review | Partial; bootcamp-safe model, limits, and provider constraints configured; extraction pipeline is not implemented in this story |

## Review

Executed medium depth with one independent code-review pass, then a focused fix re-review.

The review found and the implementation addressed:
- Session expiry now removes session upload files.
- Accepted uploads add the exact AC-08 receipt message.
- AC-21 backend text now matches the PRD and the drawer maps auth failures to the exact UI text.
- Sessions now start unauthenticated and the onboarding session entry sets `authenticatedOnEntry=true`.

Coverage gap: The repository did not have Chrome/Google Chrome available, so browser Karma component tests and live browser automation were NOT VERIFIED. The Angular build, backend suite, live HTTP boundaries, and live frontend HTTP response were verified.
