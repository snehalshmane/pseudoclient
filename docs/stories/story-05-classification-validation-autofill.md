---
id: story-05
type: story
title: Classification, field validation, and atomic blank-field auto-fill
parent: epic-04-classification-validation-autofill
covers: [E04-REQ-01, E04-REQ-02, E04-REQ-03]
okrs: []
invariants: [INV-1, INV-2, INV-3, INV-4]
context: [docs/architecture.md, docs/reference/prd-assistant.md, docs/reference/prd-client.md]
after: [story-04]
refined: false
hitl: false
risk: high
---

# Story 05 — Classification, field validation, and atomic blank-field auto-fill

**Status:** Approved

## Story Goal

Turn Gemini's proposed mapping of locally extracted document text into a safe, reviewable session mutation: confirm the document type and source-field allowlist, reject unrecognized or unreadable documents, validate confidence and onboarding constraints deterministically, and fill matching blank fields from the complete Section 3.5 target set.

## Mapped AC IDs and Section 3 field references

- Assistant PRD: AC-04, AC-06, AC-18–AC-19, AC-27–AC-28, AC-33–AC-37.
- Assistant PRD Section 3.5: all 19 eligible targets (indexed individually in `docs/epics/epic-index.md`).
- Client PRD: relevant validation boundaries in Sections 3.1–3.4.

## Exact UI & Back-end Messages

| Source | UI message | Back-end message |
| --- | --- | --- |
| Assistant AC-06 | `Matching blank fields have been filled from the uploaded document. Review all populated values before submitting.` | No explicit message specified in the PRD. |
| Assistant AC-18 | `One or more extracted values have low confidence and were skipped. Enter the highlighted fields manually.` | `Low-confidence extracted field skipped for manual entry.` |
| Assistant AC-19 | `One or more extracted values failed field validation and were skipped. Enter the highlighted fields manually.` | `Invalid extracted field value skipped.` |
| Assistant AC-27 | `Document type not recognised. Upload a Certificate of incorporation, Articles of association, or Identity document.` | `Uploaded document type outside onboarding scope.` |
| Assistant AC-28 | `The uploaded document cannot be read. Upload a clearer copy or enter the details manually.` | `No readable content extracted from document.` |
| Assistant AC-33 | `Extracted date of birth indicates an age below 18 years and was skipped. Enter a valid date of birth manually.` | `Extracted birth date below minimum age 18.` |
| Assistant AC-34 | `Extracted Legal Entity Identifier failed the 20-character alphanumeric rule and was skipped.` | `Extracted LEI failed 20-character alphanumeric validation.` |
| Assistant AC-35 | `Extracted ownership percentage is below 25.00% and was skipped. Review stage three manually.` | `Extracted beneficial owner share below 25.00%.` |
| Assistant AC-36 | `Extracted beneficial owner entry exceeds 100.00% combined ownership and was skipped.` | `Extracted share exceeds 100.00% combined ownership.` |
| Assistant AC-37 | `Maximum of 10 beneficial owners already reached. Additional extracted entries were skipped.` | `Auto-fill blocked above 10 beneficial owners.` |

## Backend Tasks

- Implement document classification for Certificate of incorporation, Articles of association, Identity document for beneficial owner or authorised signatory, and `Unrecognised`.
- Treat `GeminiDocumentMapper` as an advisory proposal only. Accept only the architecture-defined JSON response shape and the four detected type enum values; reject malformed JSON, unknown/duplicate canonical keys, unsupported type values, or out-of-shape values without field or document mutation.
- Determine and validate the document type on the backend; the upload request contains no user-selected type, and the frontend displays the detected type as read-only result data.
- Confirm each proposed type against the supported file format and the canonical source-field allowlist for that type; the LLM proposal alone does not establish a recognized document.
- Treat zero readable content or zero extractable fields as unreadable; set carry-over status to `Not carried forward` and do not enter merge.
- Map all 19 Section 3.5 target fields to stable canonical field keys; never target Stage 4 banking or GDPR fields.
- Validate the mapper confidence signal (0.00–1.00 or documented supported signal) against the configured confidence threshold, then independently validate applicable field rules before preparing a merge plan: LEI exactly 20 alphanumeric characters; date of birth age at least 18; each beneficial-owner share 25.00%–100.00%; combined ownership at most 100.00%; no more than 10 owners.
- Normalize proposed values to the client display/enum/date/decimal formats before value comparison; allow only canonical keys that are eligible for the detected source document type.
- Prepare all field changes, populated summaries, skipped warnings, and assistant-filled markers before committing them as one session mutation; preserve the prior state on failure.
- Leave nonblank differing values unchanged and send them to the overwrite workflow in Story 06.

### Section 3.5 field contract

The mapper and merge plan shall use these 19 targets only; the resolver shall identify whether a person value belongs to the representative, a specific beneficial owner, or the senior official before mutation.

| # | Target field | Canonical key | Mapping rule |
| --- | --- | --- | --- |
| 1 | Legal name | `corporate.legalName` | Certificate of incorporation or Articles of association |
| 2 | Trading name | `corporate.tradingName` | Certificate of incorporation |
| 3 | Legal form | `corporate.legalForm` | Map to a European Union recognised legal form |
| 4 | Country of incorporation | `corporate.countryOfIncorporation` | Map to a European Union member state |
| 5 | Company registration number | `corporate.companyRegistrationNumber` | Certificate of incorporation |
| 6 | Legal Entity Identifier (LEI) | `corporate.lei` | Exactly 20 alphanumeric characters |
| 7 | EU VAT or Tax Identification Number (TIN) | `corporate.vatNumber` | Supported corporate document |
| 8 | Registered office street address | `corporate.registeredStreetAddress` | Certificate of incorporation or Articles of association |
| 9 | Registered office postal code | `corporate.registeredPostalCode` | Certificate of incorporation or Articles of association |
| 10 | Registered office city | `corporate.registeredCity` | Certificate of incorporation or Articles of association |
| 11 | Registered office country | `corporate.registeredCountry` | Certificate of incorporation or Articles of association; recognized country |
| 12 | Industry classification (NACE code) | `corporate.naceCode` | Map to NACE Rev. 2.1 |
| 13 | Full legal name | `representative.fullLegalName` or `beneficialOwner.<id>.fullLegalName` | Identity document or Articles of association; resolve one target person |
| 14 | Date of birth | `representative.dateOfBirth` or `beneficialOwner.<id>.dateOfBirth` | Identity document; `dd/MM/yyyy`; age at least 18 |
| 15 | Nationality | `representative.nationality` or `beneficialOwner.<id>.nationality` | Identity document; resolve one target person |
| 16 | Country of residence | `beneficialOwner.<id>.countryOfResidence` | Identity document; Stage 3 beneficial owner only |
| 17 | Role or title | `representative.roleOrTitle` | Articles of association or registry extract; explicitly named |
| 18 | Role or position | `seniorOfficial.roleOrPosition` | Articles of association; explicitly named; Stage 3 senior official only |
| 19 | Ownership percentage | `beneficialOwner.<id>.ownershipPercentage` | Stage 3 beneficial owner only; 25.00%–100.00% per owner; combined at most 100.00%; maximum 10 owners |

No Stage 4 banking, in-assistant consent, Stage 4 GDPR acknowledgement, PEP declaration, representative address, or other non-listed field is a mapper or merge target. Source-document eligibility follows the PRD: corporate fields come from supported corporate documents, personal identity fields from an identity document (or Articles where specified), and role/ownership fields only from their permitted source and target record.

## Frontend Tasks

- Show detected document type, extraction duration, populated-field summary, skipped-field warning list, and carry-over status from the session response.
- Do not ask the user to select or confirm a document type; display only the backend-detected type and classification outcome.
- Patch every filled value into the appropriate Stage 1, 2, or 3 form and render its assistant-filled marker.
- Name each skipped field and validation/confidence reason; retain valid fills when another extracted field is skipped.
- Keep Stage 4 fields and assistant consent flags out of the extraction mapping and rendered populated summary.

## Acceptance & Edge-Case Test Checklist

- [ ] **Assistant AC-06 / Section 3.5:** test each of the 19 listed canonical targets against a matching blank eligible field; verify the correct target only is filled, gets an assistant-filled marker, and appears by stage and field name in the populated-fields summary.
- [ ] A repeated person field from an identity document is resolved to the applicable representative or beneficial-owner record; it is never copied to both. Ownership percentage targets a beneficial-owner record only; role or position targets a senior official only.
- [ ] Validate an LEI only when it is exactly 20 alphanumeric characters; age must be at least 18; each ownership share must be 25.00%–100.00%; combined ownership must be at most 100.00%; no more than 10 beneficial owners may be created.
- [ ] **E04-REQ-01 / AC-27:** an unrecognized file is `Unrecognised`, fills zero fields, and is `Not carried forward`.
- [ ] **AC-04:** recognized type identification is produced by the backend from file/text analysis; no type-selection field is sent by the frontend or accepted as a client classification.
- [ ] **E04-REQ-01 / AC-28:** unreadable/zero-field file does not mutate onboarding fields and is `Not carried forward`.
- [ ] **E04-REQ-02 / AC-18–AC-19:** low-confidence and invalid fields stay unchanged with field-specific warnings while other valid fields fill.
- [ ] **E04-REQ-02 / AC-33–AC-37:** under-18 DOB, invalid LEI, share below 25.00%, combined ownership above 100.00%, and an 11th owner are skipped with the exact messages above.
- [ ] **E04-REQ-03 / AC-06:** every matching blank field in the 19-target set is filled, marked assistant-filled, and included in the populated-fields summary.
- [ ] Run boundary checks for age 18, 20 alphanumeric LEI characters, 25.00% and 100.00% owner share, combined 100.00%, and exactly 10 owners.
- [ ] A Gemini-proposed type is confirmed against supported format and source-field allowlist; an unsupported/mismatched type is rejected as `Unrecognised`.
- [ ] Malformed/unknown JSON fields, duplicate keys, unsupported type values, and low-confidence values cannot bypass deterministic Java validation or mutate the session.
- [ ] Mapper input is bounded normalized text from local PDFBox/Tesseract extraction and excludes raw document bytes, filesystem paths, transcript, authentication material, and unrelated onboarding fields.
- [ ] No timeout, unreadable, unrecognized, or system-failure outcome partially applies the prepared merge.

## Test Tasks

- Add mapper/validation unit tests for every canonical target, its allowed source document, recipient resolution, enum/list normalization, confidence threshold, and the explicit exclusion of Stage 4 and non-target fields.
- Add merge integration tests for blank fill, valid fields alongside skipped fields, identical-value no-op, nonblank differing-value deferral to Story 06, and one atomic response containing values, markers, populated summary, warnings, and carry-over status.
- Add boundary tests for age 18, 19- and 20-character LEIs, non-alphanumeric LEI, share 25.00% and 100.00%, combined share 100.00% and over 100.00%, and owner counts 10 and 11; assert all source AC messages verbatim.

## Dev Agent Record

<!-- Empty until implementation begins. -->

## QA Results

<!-- Empty until verification is run. -->

## References

- parent — `docs/epics/epic-04-classification-validation-autofill.md`, Requirements
- architecture — `docs/architecture.md`, Sections 4.5, 5.4, 5.6–5.8, 8.2, 9
- assistant PRD — `docs/reference/prd-assistant.md`, AC-04, AC-06, AC-18–AC-19, AC-27–AC-28, AC-33–AC-37, Sections 3.3, 3.5
- client PRD — `docs/reference/prd-client.md`, Sections 3.1–3.4
