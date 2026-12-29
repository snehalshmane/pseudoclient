---
id: story-07
type: story
title: Verified Stage 5 carry-over and same-type replacement
parent: epic-05-overwrite-document-carryover
covers: [E05-REQ-03]
okrs: []
invariants: [INV-2, INV-3]
context: [docs/architecture.md, docs/reference/prd-assistant.md, docs/reference/prd-client.md]
after: [story-04, story-05]
refined: false
hitl: false
risk: high
---

# Story 07 — Verified Stage 5 carry-over and same-type replacement

**Status:** Approved

## Story Goal

Show recognized and verified assistant uploads in the matching existing Stage 5 document slot, satisfying its document requirement without re-upload, and safely replace a previously carried-forward file with a newer verified file of the same type.

## Mapped AC IDs and Section 3 field references

- Assistant PRD: AC-07, AC-17.
- Client PRD: AC-07, AC-14–AC-15, AC-41–AC-44.
- Sections: client 3.6 Supporting document upload fields; assistant 3.3 Stage five carry-over status.

## Exact UI & Back-end Messages

| Source | UI message | Back-end message |
| --- | --- | --- |
| Assistant AC-07 | `Verified document carried forward to stage five.` | No explicit message specified in the PRD. |
| Assistant AC-17 | `Updated document received and linked to stage five. Reading document details now.` | No explicit message specified in the PRD. |
| Client AC-07 | `Document uploaded and verified.` | No explicit message specified in the PRD. |
| Client AC-15 | `Document replaced and verified.` | No explicit message specified in the PRD. |
| Client AC-41 | `Upload files in PDF, JPEG, or PNG format only.` | `Uploaded file format rejected.` |
| Client AC-42 | `Each uploaded file must not exceed 10 MB.` | `Uploaded file exceeded 10 MB limit.` |
| Client AC-43 | `Upload the Certificate of incorporation before submitting.` | `Mandatory Certificate of incorporation missing.` |
| Client AC-44 | `Upload an identity document for a beneficial owner or authorised signatory before submitting.` | `Mandatory identity document missing.` |

## Backend Tasks

- Map recognized document types to Certificate of incorporation, Articles of association, or Identity document Stage 5 slots and associate the verified file metadata with the same `documents[DocumentType]` map used by direct uploads.
- Preserve mandatory/optional status: certificate and identity are mandatory; articles are optional.
- For same-type replacement, store and verify the new file before switching session metadata; delete the prior file only after successful replacement and clean up a newly stored file if the session mutation fails.
- Keep Stage 5 direct upload and submission validation behavior and messages unchanged.

## Frontend Tasks

- Display carried-forward file name, size, verified status, and source in its matching Stage 5 slot without requiring another file selection.
- Refresh the Stage 5 document view from shared session updates, including when the user navigates there after extraction.
- On a newer same-type assistant document, show the new file metadata and extraction status in the same slot; do not display a stale old file as current.
- Preserve the existing direct upload replace action, optional Articles slot, mandatory submission checks, and exact client messages above.

## Acceptance & Edge-Case Test Checklist

- [ ] **Client AC-07:** a valid direct upload stores verified file name and size in the active session and displays `Document uploaded and verified.`
- [ ] **Client AC-14:** submission succeeds with optional corporate fields blank and Articles of association omitted, provided mandatory fields/documents are valid; confirmation uses `Your corporate client onboarding application has been submitted for compliance review.`
- [ ] **Client AC-15:** a valid same-slot direct replacement becomes current only after verification and displays `Document replaced and verified.`
- [ ] **E05-REQ-03 / AC-07:** a recognized verified assistant file appears in the matching Stage 5 slot with exact file name and size and satisfies that slot without re-upload.
- [ ] **E05-REQ-03 / AC-17:** a newer same-type file replaces the displayed document metadata and extraction follows Story 05/06 merge behavior.
- [ ] Unrecognized and unreadable files never appear as carried-forward documents.
- [ ] **Client AC-41–AC-42:** unsupported direct upload and a supported file over 10 MB leave the existing document slot unchanged and return the exact message pairs in the table above.
- [ ] **Client AC-43–AC-44:** submission is blocked when either Certificate of incorporation or identity document is absent, with the exact UI/back-end messages in the table above; Articles remains optional.
- [ ] If storing or switching a replacement fails, the previous document remains usable and no orphaned new file remains.
- [ ] Direct upload, replacement, optional Articles, and required Certificate/Identity checks retain the existing client AC messages.
- [ ] Assistant consent remains separate from the mandatory Stage 4 GDPR acknowledgements.

## Test Tasks

- Add backend integration tests for recognized assistant document-to-slot mapping, mandatory/optional document validation, direct upload and same-type replacement, and rollback/cleanup if a replacement mutation fails.
- Add Stage 5 frontend tests for verified name/size/source, no-reupload requirement satisfaction, current-file display after replacement, optional Articles, and mandatory-document blocking.
- Exercise both direct and assistant upload paths with the existing session ID and shared `documents[DocumentType]` state; verify unrecognized/unreadable assistant uploads do not create or replace a Stage 5 document.

## Dev Agent Record

<!-- Empty until implementation begins. -->

## QA Results

<!-- Empty until verification is run. -->

## References

- parent — `docs/epics/epic-05-overwrite-document-carryover.md`, Requirements
- architecture — `docs/architecture.md`, Sections 3.3, 5.3, 5.6, 6.1, 7.1, 10
- assistant PRD — `docs/reference/prd-assistant.md`, AC-07, AC-17, Sections 3.3, 4
- client PRD — `docs/reference/prd-client.md`, AC-07, AC-14–AC-15, AC-41–AC-44, Section 3.6
