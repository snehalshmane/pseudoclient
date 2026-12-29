# Epic 5 — Overwrite Confirmation Workflow & Stage 5 Document Carry-Over

**Status:** Approved

## Outcome

Skip identical extracted values, require an explicit Replace or Keep decision for differing existing values, and show verified assistant documents in the matching Stage 5 slot with safe same-type replacement.

## Requirements

- **E05-REQ-01 — Avoid redundant overwrite requests:** the system shall leave identical existing values unchanged and shall not create a pending overwrite request for them.
- **E05-REQ-02 — Resolve differing values explicitly:** the system shall preserve the existing value until the user chooses Replace existing value or Keep existing value, then update the field marker and remove the resolved request consistently.
- **E05-REQ-03 — Carry verified files forward:** the system shall associate a verified recognized assistant upload with its matching Stage 5 document slot and replace a prior same-type file only after the new upload is stored successfully.

## Invariants & Boundaries

- **INV-1 — No silent overwrite:** a differing nonblank user-entered value remains unchanged until Replace is explicitly chosen.
- **INV-2 — Session consistency:** field value, assistant-filled marker, overwrite queue, Stage 5 document map, and file storage represent the same successful mutation.
- **INV-3 — Existing direct-upload behavior:** direct Stage 5 upload, mandatory document checks, supported formats, and client messages remain unchanged.

## Stories

- [Story 06 — Identical-value skip and overwrite confirmation decisions](../stories/story-06-overwrite-confirmation.md)
- [Story 07 — Verified Stage 5 carry-over and same-type replacement](../stories/story-07-stage5-document-carryover.md)

## Done when

- AC-12–AC-15 expose the exact existing/proposed values and correctly resolve both user actions.
- AC-07 and AC-17 display matching verified files in Stage 5 without re-upload and replace them safely.
- Client AC-07, AC-15, AC-41–AC-44 remain valid with exact existing messages and mandatory-document behavior.

## References

- assistant PRD — `docs/reference/prd-assistant.md`, AC-07, AC-12–AC-15, AC-17, Sections 3.3–3.5
- client PRD — `docs/reference/prd-client.md`, AC-07, AC-14–AC-15, AC-41–AC-44, Section 3.6
- architecture — `docs/architecture.md`, Sections 5.3, 5.7, 6.1–6.4, 10
