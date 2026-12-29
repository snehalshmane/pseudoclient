# Epic and Story Master Traceability Index

**Status:** Readiness review passed — all ten story files and six epics are Approved; implementation approval is still required.

This index maps the client gaps identified in `docs/architecture.md`, every Client PRD acceptance criterion, every Assistant PRD acceptance criterion (AC-01–AC-37), each of the 19 Assistant PRD Section 3.5 auto-fill fields, and every Decision Agent PRD acceptance criterion (AC-01–AC-27) and Sections 3.1–3.4 field to an implementation story. “Regression” means existing behavior is retained and verified as part of the linked end-to-end slice, not redesigned.

## Epic and story register

| Epic | Scope | Stories |
| --- | --- | --- |
| [Epic 1 — Client Gap Completion & Assistant Integration Hooks](epic-01-client-gap-completion.md) | Remaining client lifecycle work and shared state/field/document hooks | [Story 01](../stories/story-01-session-lifecycle-client-gaps.md), [Story 02](../stories/story-02-shared-state-assistant-hooks.md) |
| [Epic 2 — Persistent Assistant Drawer & Isolated In-Session GDPR Consent](epic-02-assistant-drawer-consent.md) | Root drawer, state retention, Stage 4-isolated consent, Gemini processor disclosure | [Story 03](../stories/story-03-assistant-drawer-consent.md) |
| [Epic 3 — Hardened Upload Pipeline, 300s Timer & Concurrency Lock](epic-03-hardened-upload-pipeline.md) | Read-only/file/size/format guards, local PDF/OCR, bounded Gemini call, per-session lock, timer and cleanup | [Story 04](../stories/story-04-upload-pipeline-timer-lock.md) |
| [Epic 4 — Document Classification, Domain Validation & Blank-Field Auto-Fill](epic-04-classification-validation-autofill.md) | Gemini-proposed classification/mapping, deterministic validation, warnings, and atomic fill of all 19 fields | [Story 05](../stories/story-05-classification-validation-autofill.md) |
| [Epic 5 — Overwrite Confirmation Workflow & Stage 5 Document Carry-Over](epic-05-overwrite-document-carryover.md) | Identical-value skip, explicit overwrite decisions, verified Stage 5 carry-over/replacement | [Story 06](../stories/story-06-overwrite-confirmation.md), [Story 07](../stories/story-07-stage5-document-carryover.md) |
| [Epic 6 — Automatic Post-Submission Onboarding Decision](epic-06-decision-agent.md) | Deterministic six-rule evaluation, immutable Active/Rejected outcome, customer confirmation, and failure/idempotency guarantees | [Story 08](../stories/story-08-decision-active-outcome.md), [Story 09](../stories/story-09-decision-rejection-outcome.md), [Story 10](../stories/story-10-decision-safety-and-access.md) |

## Architecture client-gap traceability

| Architecture gap or remaining item | Owning story |
| --- | --- |
| Authentication/session entry guard; no separate authentication mechanism | [Story 01](../stories/story-01-session-lifecycle-client-gaps.md) |
| Sign-out full state, assistant state, transcript, upload, and temp-file cleanup (Assistant AC-20) | [Story 01](../stories/story-01-session-lifecycle-client-gaps.md) |
| Session expiry cleanup of session files | [Story 01](../stories/story-01-session-lifecycle-client-gaps.md) |
| Database-free in-memory read-only submitted snapshot store | [Story 01](../stories/story-01-session-lifecycle-client-gaps.md) |
| Client/assistant live cross-component shared state and back-navigation refresh | [Story 01](../stories/story-01-session-lifecycle-client-gaps.md), [Story 02](../stories/story-02-shared-state-assistant-hooks.md) |
| Assistant-filled field metadata and manual edit clearing (Assistant AC-16) | [Story 02](../stories/story-02-shared-state-assistant-hooks.md) |
| Stage 3 UI limit preventing an 11th owner | [Story 02](../stories/story-02-shared-state-assistant-hooks.md) |
| Stage 5 carried-forward document slots | [Story 02](../stories/story-02-shared-state-assistant-hooks.md), [Story 07](../stories/story-07-stage5-document-carryover.md) |
| Assistant endpoints, extraction, consent, classification, merge, overwrite, and drawer components | [Stories 03–07](#epic-and-story-register) |
| Assistant upload blocked after submission (Assistant AC-31) | [Story 04](../stories/story-04-upload-pipeline-timer-lock.md) |
| Verified assistant files in shared Stage 5 document map | [Story 07](../stories/story-07-stage5-document-carryover.md) |
| Safe replacement cleanup after successful new-file storage | [Story 07](../stories/story-07-stage5-document-carryover.md) |
| Back navigation refresh and duplicate submission guard (architecture partial items) | [Story 01](../stories/story-01-session-lifecycle-client-gaps.md) |
| LLM-assisted classification and mapping with deterministic validation | [Story 04](../stories/story-04-upload-pipeline-timer-lock.md), [Story 05](../stories/story-05-classification-validation-autofill.md) |
| Local PDF text extraction and OCR fallback; session-scoped artifact cleanup | [Story 04](../stories/story-04-upload-pipeline-timer-lock.md) |

## Updated LLM architecture traceability

These implementation constraints were added to `docs/architecture.md` Sections 5.4–5.8. They do not add or renumber Assistant PRD acceptance criteria; they provide implementation detail for the existing consent, upload, extraction, classification, and merge AC mappings below.

| Architecture requirement | Owning story |
| --- | --- |
| Gemini is the configured third-party mapper; model and endpoint are configurable, with `gemini-2.5-flash` as an availability-dependent bootcamp default | [Story 04](../stories/story-04-upload-pipeline-timer-lock.md) |
| `GEMINI_API_KEY` is injected through environment/secret storage and never enters source, `application.yml`, browser code, logs, or Git | [Story 04](../stories/story-04-upload-pipeline-timer-lock.md) |
| Local Apache PDFBox selectable-text extraction and Tesseract OCR fallback for scanned PDFs/JPEG/PNG; temporary text/image artifacts are session-scoped | [Story 04](../stories/story-04-upload-pipeline-timer-lock.md) |
| Only bounded normalized locally extracted text, accepted document types, and canonical allowlist are sent to Gemini after consent; raw bytes and paths are excluded | [Story 03](../stories/story-03-assistant-drawer-consent.md), [Story 04](../stories/story-04-upload-pipeline-timer-lock.md) |
| Privacy notice and consent disclose Gemini processing; provider retention, logging, and training settings must align with the notice | [Story 03](../stories/story-03-assistant-drawer-consent.md) |
| Fixed instruction treats document text as untrusted; no tools/function execution or document-download capability; response is constrained JSON | [Story 04](../stories/story-04-upload-pipeline-timer-lock.md) |
| Gemini JSON schema accepts only the recognized document type enum and fields containing canonical key, value, confidence, and source evidence; optional unmapped text | [Story 04](../stories/story-04-upload-pipeline-timer-lock.md), [Story 05](../stories/story-05-classification-validation-autofill.md) |
| Malformed JSON, duplicate/unknown keys, unsupported types, and out-of-shape values are rejected without session or document mutation | [Story 04](../stories/story-04-upload-pipeline-timer-lock.md), [Story 05](../stories/story-05-classification-validation-autofill.md) |
| End-to-end 300.00-second budget includes local extraction/OCR, Gemini request, response parsing, and validation preparation | [Story 04](../stories/story-04-upload-pipeline-timer-lock.md) |
| Gemini is advisory only; deterministic Java classification, confidence/field validation, and merge services exclusively decide and apply values | [Story 05](../stories/story-05-classification-validation-autofill.md) |
| Confidence threshold and payload/time limits are configurable; client rules and canonical per-document source allowlists cannot be bypassed | [Story 05](../stories/story-05-classification-validation-autofill.md) |
| Missing credentials and provider/network failures preserve state, return `Failed`, clean artifacts, and release the lock; logs contain safe operational metadata only | [Story 04](../stories/story-04-upload-pipeline-timer-lock.md) |

## Client PRD acceptance criteria traceability

Client items described by the architecture as implemented or partial are mapped for regression coverage; architecture-identified changes are mapped as implementation requirements in the linked story.

| Client AC | Requirement summary | Story |
| --- | --- | --- |
| AC-01 | Start session and render Stage 1 | [Story 01](../stories/story-01-session-lifecycle-client-gaps.md) |
| AC-02 | Validate Stage 1 and advance | [Story 01](../stories/story-01-session-lifecycle-client-gaps.md) |
| AC-03 | Validate Stage 2 and advance | [Story 01](../stories/story-01-session-lifecycle-client-gaps.md) |
| AC-04 | Add owner, enforce owner limit, recalculate total | [Story 02](../stories/story-02-shared-state-assistant-hooks.md) |
| AC-05 | Complete Stage 3 with owners | [Story 02](../stories/story-02-shared-state-assistant-hooks.md) |
| AC-06 | Complete Stage 4 with required acknowledgements | [Story 03](../stories/story-03-assistant-drawer-consent.md) |
| AC-07 | Upload and verify supporting document | [Story 07](../stories/story-07-stage5-document-carryover.md) |
| AC-08 | Submit and display confirmation | [Story 01](../stories/story-01-session-lifecycle-client-gaps.md) |
| AC-09 | Back navigation restores prior stage values | [Story 01](../stories/story-01-session-lifecycle-client-gaps.md) |
| AC-10 | Alternative ownership declaration | [Story 02](../stories/story-02-shared-state-assistant-hooks.md) |
| AC-11 | Complete Stage 3 with senior official | [Story 02](../stories/story-02-shared-state-assistant-hooks.md) |
| AC-12 | Update owner and recalculate total | [Story 02](../stories/story-02-shared-state-assistant-hooks.md) |
| AC-13 | Remove owner and recalculate total | [Story 02](../stories/story-02-shared-state-assistant-hooks.md) |
| AC-14 | Omit optional fields and Articles | [Story 07](../stories/story-07-stage5-document-carryover.md) |
| AC-15 | Replace uploaded supporting document | [Story 07](../stories/story-07-stage5-document-carryover.md) |
| AC-16 | Start blank new application and preserve read-only submission | [Story 01](../stories/story-01-session-lifecycle-client-gaps.md) |
| AC-17 | Sign out and discard incomplete application | [Story 01](../stories/story-01-session-lifecycle-client-gaps.md) |
| AC-18 | Block unauthenticated portal access | [Story 01](../stories/story-01-session-lifecycle-client-gaps.md) |
| AC-19 | Reject modification of submitted application | [Story 01](../stories/story-01-session-lifecycle-client-gaps.md) |
| AC-20 | Reject blank Stage 1 mandatory fields | [Story 02](../stories/story-02-shared-state-assistant-hooks.md) |
| AC-21 | Validate LEI length | [Story 02](../stories/story-02-shared-state-assistant-hooks.md) |
| AC-22 | Validate LEI alphanumeric content | [Story 02](../stories/story-02-shared-state-assistant-hooks.md) |
| AC-23 | Reject blank Stage 2 mandatory fields | [Story 02](../stories/story-02-shared-state-assistant-hooks.md) |
| AC-24 | Validate representative DOB format | [Story 02](../stories/story-02-shared-state-assistant-hooks.md) |
| AC-25 | Validate representative calendar date | [Story 02](../stories/story-02-shared-state-assistant-hooks.md) |
| AC-26 | Enforce representative minimum age | [Story 02](../stories/story-02-shared-state-assistant-hooks.md) |
| AC-27 | Validate work email format | [Story 02](../stories/story-02-shared-state-assistant-hooks.md) |
| AC-28 | Validate international telephone format | [Story 02](../stories/story-02-shared-state-assistant-hooks.md) |
| AC-29 | Require an owner or alternative declaration | [Story 02](../stories/story-02-shared-state-assistant-hooks.md) |
| AC-30 | Enforce maximum of 10 owners | [Story 02](../stories/story-02-shared-state-assistant-hooks.md) |
| AC-31 | Enforce owner minimum age | [Story 02](../stories/story-02-shared-state-assistant-hooks.md) |
| AC-32 | Enforce owner share minimum | [Story 02](../stories/story-02-shared-state-assistant-hooks.md) |
| AC-33 | Enforce combined owner share maximum | [Story 02](../stories/story-02-shared-state-assistant-hooks.md) |
| AC-34 | Require senior official details | [Story 02](../stories/story-02-shared-state-assistant-hooks.md) |
| AC-35 | Enforce senior official minimum age | [Story 02](../stories/story-02-shared-state-assistant-hooks.md) |
| AC-36 | Enforce positive annual turnover | [Story 03](../stories/story-03-assistant-drawer-consent.md) |
| AC-37 | Enforce source-of-funds length | [Story 03](../stories/story-03-assistant-drawer-consent.md) |
| AC-38 | Require primary transaction country | [Story 03](../stories/story-03-assistant-drawer-consent.md) |
| AC-39 | Require Stage 4 privacy acknowledgement | [Story 03](../stories/story-03-assistant-drawer-consent.md) |
| AC-40 | Require Stage 4 data-processing consent | [Story 03](../stories/story-03-assistant-drawer-consent.md) |
| AC-41 | Reject unsupported direct-upload format | [Story 07](../stories/story-07-stage5-document-carryover.md) |
| AC-42 | Reject direct upload over 10 MB | [Story 07](../stories/story-07-stage5-document-carryover.md) |
| AC-43 | Require Certificate of incorporation for submission | [Story 07](../stories/story-07-stage5-document-carryover.md) |
| AC-44 | Require identity document for submission | [Story 07](../stories/story-07-stage5-document-carryover.md) |
| AC-45 | Preserve retry data after temporary submission failure | [Story 01](../stories/story-01-session-lifecycle-client-gaps.md) |
| AC-46 | Prevent duplicate submission | [Story 01](../stories/story-01-session-lifecycle-client-gaps.md) |

## Assistant PRD acceptance criteria traceability

| Assistant AC | Requirement summary | Story |
| --- | --- | --- |
| AC-01 | Open root assistant drawer without changing active stage | [Story 03](../stories/story-03-assistant-drawer-consent.md) |
| AC-02 | Show privacy notice before first assistant upload | [Story 03](../stories/story-03-assistant-drawer-consent.md) |
| AC-03 | Record both isolated assistant consent flags | [Story 03](../stories/story-03-assistant-drawer-consent.md) |
| AC-04 | Verify supported file, identify document type on the backend, and start extraction; user does not select type | [Story 04](../stories/story-04-upload-pipeline-timer-lock.md), [Story 05](../stories/story-05-classification-validation-autofill.md) |
| AC-05 | Complete extraction within 300 seconds | [Story 04](../stories/story-04-upload-pipeline-timer-lock.md) |
| AC-06 | Auto-fill blank matching fields and summarize | [Story 05](../stories/story-05-classification-validation-autofill.md) |
| AC-07 | Carry verified upload to matching Stage 5 item | [Story 07](../stories/story-07-stage5-document-carryover.md) |
| AC-08 | Do not repeat consent after consent is granted | [Story 03](../stories/story-03-assistant-drawer-consent.md), [Story 04](../stories/story-04-upload-pipeline-timer-lock.md) |
| AC-09 | Retain state when minimised | [Story 03](../stories/story-03-assistant-drawer-consent.md) |
| AC-10 | Restore state when reopened | [Story 03](../stories/story-03-assistant-drawer-consent.md) |
| AC-11 | Retain state when closed | [Story 03](../stories/story-03-assistant-drawer-consent.md) |
| AC-12 | Queue confirmation for differing nonblank values | [Story 06](../stories/story-06-overwrite-confirmation.md) |
| AC-13 | Replace value on explicit confirmation | [Story 06](../stories/story-06-overwrite-confirmation.md) |
| AC-14 | Keep existing value on explicit decline | [Story 06](../stories/story-06-overwrite-confirmation.md) |
| AC-15 | Skip identical existing value | [Story 06](../stories/story-06-overwrite-confirmation.md) |
| AC-16 | Clear assistant-filled marker on manual edit | [Story 02](../stories/story-02-shared-state-assistant-hooks.md) |
| AC-17 | Replace carried-forward document with newer same-type document | [Story 07](../stories/story-07-stage5-document-carryover.md) |
| AC-18 | Skip low-confidence field and fill other valid fields | [Story 05](../stories/story-05-classification-validation-autofill.md) |
| AC-19 | Skip invalid field and fill other valid fields | [Story 05](../stories/story-05-classification-validation-autofill.md) |
| AC-20 | Delete all active assistant/client state and files on sign-out | [Story 01](../stories/story-01-session-lifecycle-client-gaps.md) |
| AC-21 | Deny assistant access without authenticated active session | [Story 01](../stories/story-01-session-lifecycle-client-gaps.md) |
| AC-22 | Require privacy notice acknowledgement | [Story 03](../stories/story-03-assistant-drawer-consent.md) |
| AC-23 | Require explicit extraction consent | [Story 03](../stories/story-03-assistant-drawer-consent.md) |
| AC-24 | Keep Stage 4 GDPR acknowledgements mandatory and isolated | [Story 03](../stories/story-03-assistant-drawer-consent.md) |
| AC-25 | Reject unsupported assistant upload format | [Story 04](../stories/story-04-upload-pipeline-timer-lock.md) |
| AC-26 | Reject assistant upload larger than 10 MB | [Story 04](../stories/story-04-upload-pipeline-timer-lock.md) |
| AC-27 | Reject unrecognized type and do not carry forward | [Story 05](../stories/story-05-classification-validation-autofill.md) |
| AC-28 | Reject unreadable/zero-field file and do not carry forward | [Story 05](../stories/story-05-classification-validation-autofill.md) |
| AC-29 | Stop at 300 seconds, preserve fields, release lock | [Story 04](../stories/story-04-upload-pipeline-timer-lock.md) |
| AC-30 | Reject concurrent extraction within one session | [Story 04](../stories/story-04-upload-pipeline-timer-lock.md) |
| AC-31 | Reject upload after submission | [Story 04](../stories/story-04-upload-pipeline-timer-lock.md) |
| AC-32 | Preserve state and release lock on system failure | [Story 04](../stories/story-04-upload-pipeline-timer-lock.md) |
| AC-33 | Skip extracted DOB indicating age under 18 | [Story 05](../stories/story-05-classification-validation-autofill.md) |
| AC-34 | Skip LEI that fails 20-character alphanumeric rule | [Story 05](../stories/story-05-classification-validation-autofill.md) |
| AC-35 | Skip beneficial owner share below 25.00% | [Story 05](../stories/story-05-classification-validation-autofill.md) |
| AC-36 | Skip extracted entry exceeding 100.00% combined ownership | [Story 05](../stories/story-05-classification-validation-autofill.md) |
| AC-37 | Do not create an 11th beneficial owner | [Story 05](../stories/story-05-classification-validation-autofill.md) |

## Assistant Section 3.5 — 19 field traceability

Each field uses the canonical key specified in `docs/architecture.md` Section 4.5. For the shared Full legal name, Date of birth, and Nationality targets, the mapped person is resolved from the source document and onboarding context; it is not written to both representative and owner records by default.

| # | Assistant PRD field | Canonical key(s) | Validation/target boundary | Story |
| --- | --- | --- | --- | --- |
| 1 | Legal name | `corporate.legalName` | Corporate document mapping; fill blank only | [Story 05](../stories/story-05-classification-validation-autofill.md) |
| 2 | Trading name | `corporate.tradingName` | Certificate mapping; fill blank only | [Story 05](../stories/story-05-classification-validation-autofill.md) |
| 3 | Legal form | `corporate.legalForm` | Map to recognized legal form | [Story 05](../stories/story-05-classification-validation-autofill.md) |
| 4 | Country of incorporation | `corporate.countryOfIncorporation` | Map to EU member-state value | [Story 05](../stories/story-05-classification-validation-autofill.md) |
| 5 | Company registration number | `corporate.companyRegistrationNumber` | Corporate document mapping | [Story 05](../stories/story-05-classification-validation-autofill.md) |
| 6 | Legal Entity Identifier (LEI) | `corporate.lei` | Exactly 20 alphanumeric characters | [Story 05](../stories/story-05-classification-validation-autofill.md) |
| 7 | EU VAT or Tax Identification Number (TIN) | `corporate.vatNumber` | Corporate document mapping | [Story 05](../stories/story-05-classification-validation-autofill.md) |
| 8 | Registered office street address | `corporate.registeredStreetAddress` | Corporate document mapping | [Story 05](../stories/story-05-classification-validation-autofill.md) |
| 9 | Registered office postal code | `corporate.registeredPostalCode` | Corporate document mapping | [Story 05](../stories/story-05-classification-validation-autofill.md) |
| 10 | Registered office city | `corporate.registeredCity` | Corporate document mapping | [Story 05](../stories/story-05-classification-validation-autofill.md) |
| 11 | Registered office country | `corporate.registeredCountry` | Corporate document mapping; recognized country | [Story 05](../stories/story-05-classification-validation-autofill.md) |
| 12 | Industry classification (NACE code) | `corporate.naceCode` | Map to NACE Rev. 2.1 | [Story 05](../stories/story-05-classification-validation-autofill.md) |
| 13 | Full legal name | `representative.fullLegalName` or `beneficialOwner.<id>.fullLegalName` | Resolve recipient by source/document context | [Story 05](../stories/story-05-classification-validation-autofill.md) |
| 14 | Date of birth | `representative.dateOfBirth` or `beneficialOwner.<id>.dateOfBirth` | `dd/MM/yyyy`; age at least 18 | [Story 05](../stories/story-05-classification-validation-autofill.md) |
| 15 | Nationality | `representative.nationality` or `beneficialOwner.<id>.nationality` | Resolve recipient; recognized nationality | [Story 05](../stories/story-05-classification-validation-autofill.md) |
| 16 | Country of residence | `beneficialOwner.<id>.countryOfResidence` | Stage 3 owner only; recognized country | [Story 05](../stories/story-05-classification-validation-autofill.md) |
| 17 | Role or title | `representative.roleOrTitle` | Stage 2; only when explicitly named | [Story 05](../stories/story-05-classification-validation-autofill.md) |
| 18 | Role or position | `seniorOfficial.roleOrPosition` | Stage 3 senior official only; explicit source | [Story 05](../stories/story-05-classification-validation-autofill.md) |
| 19 | Ownership percentage | `beneficialOwner.<id>.ownershipPercentage` | 25.00%–100.00%; combined at most 100.00%; max 10 owners | [Story 05](../stories/story-05-classification-validation-autofill.md) |

## Cross-epic dependencies

| Story | Starts after | Reason |
| --- | --- | --- |
| Story 02 | Story 01 | Shared session lifecycle and unified response shape are the state foundation for field hooks. |
| Story 03 | Story 02 | Drawer and consent use the shared store and active session response. |
| Story 04 | Story 03 | Upload requires persisted consent and drawer state. |
| Story 05 | Story 04 | Classification and merge consume the asynchronous extraction result. |
| Story 06 | Story 05 | Overwrite decisions consume validated extraction fields and canonical targets. |
| Story 07 | Story 04 and Story 05 | Stage 5 carry-over requires verified uploaded files and recognized document classification. |

## Source references

- `docs/architecture.md` — client gap matrix and client status (Sections 3.4–3.5), unified session and field keys (Section 4), API, local extraction, Gemini, and merge contracts (Sections 5.2–5.8), frontend integration (Section 6), client/assistant traceability (Sections 11–12).
- `docs/reference/prd-client.md` — all client ACs and Sections 3.1–3.7.
- `docs/reference/prd-assistant.md` — AC-01–AC-37 and Sections 3.1–3.5.
- `docs/reference/prd-decision-agent.md` — AC-01–AC-27 and Sections 3.1–3.4.

## Decision Agent architecture traceability

| Modified architecture decision | Owning story |
| --- | --- |
| Emit in-process submission event only after the immutable submitted snapshot commits | [Story 08](../stories/story-08-decision-active-outcome.md) |
| Evaluate the immutable snapshot; never write into client fields or assistant state | [Stories 08–10](#decision-agent-acceptance-criteria-traceability) |
| Deterministic evaluator is separate from Gemini document extraction | [Epic 6](epic-06-decision-agent.md), [Stories 08–09](#decision-agent-acceptance-criteria-traceability) |
| Per-application lock, duplicate suppression, 300.00-second end-to-end limit | [Story 10](../stories/story-10-decision-safety-and-access.md) |
| Validate configured EU, prohibited NACE, and sanctioned/high-risk reference lists; never invent/fallback | [Stories 08–10](#decision-agent-acceptance-criteria-traceability) |
| Atomic in-memory commit of lifecycle status and immutable decision record, with customer ID only for Active | [Stories 08–09](#decision-agent-acceptance-criteria-traceability) |
| In-memory, process-lifetime decision IDs and results; no durable event broker or restart guarantee | [Epic 6](epic-06-decision-agent.md), [Story 08](../stories/story-08-decision-active-outcome.md) |
| Poll pending and final status through the existing authenticated session; no new session ID or app-reference authorization | [Story 10](../stories/story-10-decision-safety-and-access.md) |
| No outcome retrieval after sign-out/re-entry until the existing authenticated owner context exists | [Epic 6](epic-06-decision-agent.md), [Story 10](../stories/story-10-decision-safety-and-access.md) |

## Decision Agent acceptance criteria traceability

| Decision AC | Requirement summary | Story |
| --- | --- | --- |
| AC-01 | Trigger automatically after Stage 5 commit; acquire per-application guard and start timer | [Story 08](../stories/story-08-decision-active-outcome.md) |
| AC-02 | Evaluate all six rules independently and retain each result | [Stories 08–09](#decision-agent-architecture-traceability) |
| AC-03 | All six pass => Active, customer ID, timestamp, full decision record | [Story 08](../stories/story-08-decision-active-outcome.md) |
| AC-04 | Completed record and rule outcomes are read-only; release lock | [Story 08](../stories/story-08-decision-active-outcome.md), [Story 10](../stories/story-10-decision-safety-and-access.md) |
| AC-05 | Show authenticated Active outcome, customer ID, and timestamp | [Story 08](../stories/story-08-decision-active-outcome.md) |
| AC-06 | Finish and record evaluation duration within 300.00 seconds | [Story 08](../stories/story-08-decision-active-outcome.md), [Story 10](../stories/story-10-decision-safety-and-access.md) |
| AC-07 | POL-03 passes at exactly EUR 50,000,000.00 | [Story 08](../stories/story-08-decision-active-outcome.md) |
| AC-08 | POL-06 passes when optional fields and Articles are omitted | [Story 08](../stories/story-08-decision-active-outcome.md) |
| AC-09 | Use senior managing official PEP for alternative declaration | [Story 08](../stories/story-08-decision-active-outcome.md), [Story 09](../stories/story-09-decision-rejection-outcome.md) |
| AC-10 | Reject on non-EU country of incorporation | [Story 09](../stories/story-09-decision-rejection-outcome.md) |
| AC-11 | Reject on non-EU registered-office country | [Story 09](../stories/story-09-decision-rejection-outcome.md) |
| AC-12 | Reject on beneficial owner PEP `Yes` | [Story 09](../stories/story-09-decision-rejection-outcome.md) |
| AC-13 | Reject on senior managing official PEP `Yes` | [Story 09](../stories/story-09-decision-rejection-outcome.md) |
| AC-14 | Reject turnover over EUR 50,000,000.00 with threshold reason | [Story 09](../stories/story-09-decision-rejection-outcome.md) |
| AC-15 | Reject prohibited NACE Rev. 2.1 sector | [Story 09](../stories/story-09-decision-rejection-outcome.md) |
| AC-16 | Reject sanctioned/high-risk primary transaction geography | [Story 09](../stories/story-09-decision-rejection-outcome.md) |
| AC-17 | Reject completeness/verified-document failure and name missing items | [Story 09](../stories/story-09-decision-rejection-outcome.md) |
| AC-18 | Retain and display every reason when multiple rules fail | [Story 09](../stories/story-09-decision-rejection-outcome.md) |
| AC-19 | Keep agent inactive for unsubmitted sessions | [Story 10](../stories/story-10-decision-safety-and-access.md) |
| AC-20 | Timeout leaves Submitted, creates no partial result/ID, releases lock | [Story 10](../stories/story-10-decision-safety-and-access.md) |
| AC-21 | System failure leaves Submitted, creates no partial result/ID, releases lock | [Story 10](../stories/story-10-decision-safety-and-access.md) |
| AC-22 | Missing required reference list aborts without decision or ID | [Story 10](../stories/story-10-decision-safety-and-access.md) |
| AC-23 | Ignore concurrent duplicate trigger while current run continues | [Story 10](../stories/story-10-decision-safety-and-access.md) |
| AC-24 | Ignore duplicate trigger for already Active application | [Story 10](../stories/story-10-decision-safety-and-access.md) |
| AC-25 | Ignore duplicate trigger for already Rejected application | [Story 10](../stories/story-10-decision-safety-and-access.md) |
| AC-26 | Reject modification of Active decision record | [Story 10](../stories/story-10-decision-safety-and-access.md) |
| AC-27 | Reject modification of Rejected decision record | [Story 10](../stories/story-10-decision-safety-and-access.md) |

## Decision Agent Section 3 field traceability

| Section | PRD field(s) | Story |
| --- | --- | --- |
| 3.1 Trigger/application inputs | Application reference; trigger timestamp; incoming Submitted status | [Story 08](../stories/story-08-decision-active-outcome.md), [Story 10](../stories/story-10-decision-safety-and-access.md) |
| 3.1 Corporate input | Country of incorporation; registered-office country; NACE code; mandatory Stage 1 fields | [Stories 08–09](#decision-agent-acceptance-criteria-traceability) |
| 3.1 Ownership/PEP input | Beneficial-owner list or alternative senior official and PEP declaration | [Stories 08–09](#decision-agent-acceptance-criteria-traceability) |
| 3.1 Banking/GDPR input | Expected annual turnover; transaction countries; both Stage 4 acknowledgements | [Stories 08–09](#decision-agent-acceptance-criteria-traceability) |
| 3.1 Document input | Verified Certificate, verified Identity document, optional Articles | [Stories 08–09](#decision-agent-acceptance-criteria-traceability) |
| 3.2 Rule evaluation | POL-01 EU incorporation and domicile | [Stories 08–09](#decision-agent-acceptance-criteria-traceability) |
| 3.2 Rule evaluation | POL-02 No Politically Exposed Persons | [Stories 08–09](#decision-agent-acceptance-criteria-traceability) |
| 3.2 Rule evaluation | POL-03 Turnover ceiling: maximum EUR 50,000,000.00 | [Stories 08–09](#decision-agent-acceptance-criteria-traceability) |
| 3.2 Rule evaluation | POL-04 Permitted industry sector | [Stories 08–09](#decision-agent-acceptance-criteria-traceability) |
| 3.2 Rule evaluation | POL-05 Permitted transaction geographies | [Stories 08–09](#decision-agent-acceptance-criteria-traceability) |
| 3.2 Rule evaluation | POL-06 Completeness and verified documents | [Stories 08–09](#decision-agent-acceptance-criteria-traceability) |
| 3.2 Rule outcome fields | Rule identifier/name; configured threshold/list; Pass/Fail; failure reason | [Stories 08–09](#decision-agent-acceptance-criteria-traceability) |
| 3.3 Decision record | Decision record identifier; application reference; outcome; mode | [Stories 08–10](#decision-agent-acceptance-criteria-traceability) |
| 3.3 Decision record | Corporate customer identifier; timestamp; duration | [Stories 08–10](#decision-agent-acceptance-criteria-traceability) |
| 3.3 Decision record | Six read-only rule outcomes; read-only lock status | [Stories 08–10](#decision-agent-acceptance-criteria-traceability) |
| 3.4 Customer outcome display | Application reference and Active/Rejected status | [Stories 08–09](#decision-agent-acceptance-criteria-traceability) |
| 3.4 Customer outcome display | Corporate customer identifier when Active | [Story 08](../stories/story-08-decision-active-outcome.md) |
| 3.4 Customer outcome display | Decision timestamp and every rejection rule/reason | [Stories 08–09](#decision-agent-acceptance-criteria-traceability) |

## Decision Agent story dependencies

| Story | Starts after | Reason |
| --- | --- | --- |
| Story 08 | Story 01 | Uses the committed in-memory submitted snapshot and its existing application reference. |
| Story 09 | Story 08 | Extends the deterministic evaluator and record shape for Rejected outcomes. |
| Story 10 | Stories 08 and 09 | Applies lifecycle failure/idempotency and read-only checks to both completed outcomes. |
