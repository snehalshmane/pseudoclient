---
id: story-06
type: story
title: Identical-value skip and overwrite confirmation decisions
parent: epic-05-overwrite-document-carryover
covers: [E05-REQ-01, E05-REQ-02]
okrs: []
invariants: [INV-1, INV-2]
context: [docs/architecture.md, docs/reference/prd-assistant.md]
after: [story-05]
refined: false
hitl: false
risk: high
---

# Story 06 — Identical-value skip and overwrite confirmation decisions

**Status:** Approved

## Story Goal

Compare extracted values with current onboarding values, skip identical values, and require an explicit Replace existing value or Keep existing value decision for every valid differing nonblank value.

## Mapped AC IDs and Section 3 field references

- Assistant PRD: AC-12–AC-15.
- Assistant PRD Sections 3.4 Overwrite confirmation fields and 3.5 target onboarding fields.
- Client PRD: the Section 3.1–3.4 values being confirmed remain under existing client validation.

## Exact UI & Back-end Messages

| Source | UI message | Back-end message |
| --- | --- | --- |
| Assistant AC-12 | `Confirm whether to replace your existing value with the value extracted from the document.` | No explicit message specified in the PRD. |
| Assistant AC-13 | `Existing field value replaced with the extracted value.` | No explicit message specified in the PRD. |
| Assistant AC-14 | `Existing field value kept unchanged.` | No explicit message specified in the PRD. |
| Assistant AC-15 | No explicit message specified in the PRD. | No explicit message specified in the PRD. |

## Backend Tasks

- Store each pending request with the target stage and canonical field name, existing user-entered value, proposed extracted value, and unresolved decision state.
- Compare normalized extracted and current values without mutating a target field when values are identical.
- For a differing nonblank value, create a session-scoped request containing canonical field key, stage/field name, existing value, and proposed value; leave the onboarding field unchanged.
- Implement the overwrite decision endpoint for `Replace existing value` and `Keep existing value`; reject unknown, already-resolved, or mismatched requests without changing the field.
- On Replace, update the field, add its assistant-filled marker, and remove the pending request atomically. On Keep, preserve the field and its marker state and remove only the request.

## Frontend Tasks

- Render the pending overwrite queue with target stage/field, existing value, proposed extracted value, and the two exact decision labels.
- Submit each decision through the assistant API and update the shared session signal from the response.
- Remove a resolved request from the visible list; show the matching exact UI message above.
- Preserve unrelated pending requests and field values while one request is resolved.

## Acceptance & Edge-Case Test Checklist

- [ ] **Assistant Section 3.4 / AC-12:** each pending request displays the target stage and field name, existing user-entered value, proposed extracted value, and only the decisions `Replace existing value` and `Keep existing value`; the existing field stays unchanged while pending.
- [ ] **E05-REQ-01 / AC-15:** an identical extracted value changes nothing and creates no overwrite request.
- [ ] **E05-REQ-02 / AC-12:** a differing nonblank value remains unchanged and is displayed with both existing and proposed values.
- [ ] **E05-REQ-02 / AC-13:** Replace changes only the target value, marks it assistant-filled, removes its request, and returns the exact message above.
- [ ] **E05-REQ-02 / AC-14:** Keep leaves the value and marker unchanged, removes its request, and returns the exact message above.
- [ ] A stale or duplicate decision cannot change a field or remove a different pending request.
- [ ] Blank fields continue through auto-fill; low-confidence and validation-failing fields remain under Story 05's skipped-warning behavior.

## Test Tasks

- Add backend tests for missing, stale, duplicate, and mismatched request IDs; assert each rejected decision leaves the target field and other pending requests unchanged.
- Add atomicity tests proving Replace updates only the target value, adds its marker, and removes only its request, while Keep preserves both value and marker state and removes only its request.
- Add frontend tests for displaying the exact Section 3.4 values and decision labels, submitting each choice, rendering its exact PRD UI message, and retaining unrelated requests.

## Dev Agent Record

<!-- Empty until implementation begins. -->

## QA Results

<!-- Empty until verification is run. -->

## References

- parent — `docs/epics/epic-05-overwrite-document-carryover.md`, Requirements
- architecture — `docs/architecture.md`, Sections 4.1, 4.5, 5.2, 5.7, 6.4
- assistant PRD — `docs/reference/prd-assistant.md`, AC-12–AC-15, Sections 3.4–3.5
