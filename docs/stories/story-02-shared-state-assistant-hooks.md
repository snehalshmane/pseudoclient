---
id: story-02
type: story
title: Shared client state and assistant-filled hooks
parent: epic-01-client-gap-completion
covers: [E01-REQ-04, E01-REQ-05]
okrs: []
invariants: [INV-1, INV-2]
context: [docs/architecture.md, docs/reference/prd-client.md, docs/reference/prd-assistant.md]
after: [story-01]
refined: false
hitl: false
risk: medium
---

# Story 02 — Shared client state and assistant-filled hooks

**Status:** Approved

## Story Goal

Make client stages and assistant mutations consume one live session snapshot, show canonical assistant-filled indicators beside eligible fields, clear a marker when a user edits that field, and expose Stage 3/Stage 5 integration affordances.

## Mapped AC IDs and Section 3 field references

- Client PRD: AC-04, AC-10–AC-13, AC-30; preserve stage fields and owner behavior in Sections 3.1–3.7.
- Assistant PRD: AC-06, AC-16.
- Assistant PRD Section 3.5: all eligible targets are defined in Story 05; this story provides indicators and edit clearing for those targets.

## Exact UI & Back-end Messages

| Source | UI message | Back-end message |
| --- | --- | --- |
| Client AC-30 | `A maximum of 10 beneficial owners can be declared.` | `Beneficial owner count exceeded limit of 10.` |
| Assistant AC-16 | No explicit message specified in the PRD. | No explicit message specified in the PRD. |

## Backend Tasks

- Extend the unified session response and stage mutation paths with the canonical `assistantFilledFields` set.
- Clear only the edited canonical key on a manual client mutation; do not clear unrelated markers.
- Ensure successful assistant mutations replace the shared session atomically and that later manual edits do not regain an assistant marker without a new confirmed assistant write.
- Preserve the Stage 3 ten-owner backend limit and the existing owner add/edit/remove and combined-total rules.

## Frontend Tasks

- Extend `OnboardingService` or add `OnboardingStore` signals for the session ID, current session, and derived assistant state; use `updateSession` for every client and assistant API result.
- Render the assistant-filled indicator adjacent to a marked field in stages 1–3; clear it when that field is edited and synchronize the clear with the backend.
- Disable opening the Stage 3 add-owner form when 10 entries exist, while retaining the backend rejection for stale or concurrent requests.
- Add Stage 5 carried-forward status/metadata slots to the existing three document items; the actual verified document carry-over behavior is Story 07.
- Keep Stage 4 banking/GDPR controls outside the assistant-fill target set.

## Acceptance & Edge-Case Test Checklist

- [ ] **Client AC-04:** add a valid owner below the 10-entry limit; verify the owner is stored and combined ownership is recalculated, with `Beneficial owner added to the onboarding application.`
- [ ] **Client AC-05:** one to 10 valid owners totaling at most 100.00% advance to Stage 4 and remain in the active session.
- [ ] **Client AC-10–AC-11:** selecting the alternative declaration shows senior-official fields and removes the owner requirement; valid senior-official values advance to Stage 4.
- [ ] **Client AC-12–AC-13:** editing an owner replaces only that entry and recalculates totals; removal deletes only that entry and recalculates totals. Verify `Beneficial owner updated.` and `Beneficial owner removed.`
- [ ] **Client AC-20:** blank/whitespace mandatory Stage 1 input blocks Stage 2, preserves values, and returns `Complete all mandatory corporate entity details before continuing.` / `Stage one mandatory field missing.`
- [ ] **Client AC-21–AC-22:** LEI with a length other than 20 returns `Legal Entity Identifier must contain exactly 20 alphanumeric characters.` / `LEI length failed 20-character validation.`; a 20-character non-alphanumeric LEI returns `Legal Entity Identifier must contain letters and digits only.` / `LEI failed alphanumeric character validation.`
- [ ] **Client AC-23:** blank/whitespace mandatory Stage 2 input blocks Stage 3, preserves values, and returns `Complete all mandatory authorised representative details before continuing.` / `Stage two mandatory field missing.`
- [ ] **Client AC-24–AC-25:** malformed DOB returns `Enter the date of birth in dd/MM/yyyy format.` / `Authorised representative birth date format invalid.`; a nonexistent calendar date returns `Enter a valid calendar date for the date of birth.` / `Authorised representative birth date is non-existent.`
- [ ] **Client AC-26–AC-28:** representative under 18, invalid work email, and invalid international telephone are rejected with their respective PRD UI/back-end messages: `The authorised representative must be at least 18 years old.` / `Authorised representative below minimum age 18.`; `Enter a valid work email address.` / `Authorised representative email format invalid.`; `Enter the telephone number in international format starting with \+.` / `Authorised representative telephone format invalid.`
- [ ] **Client AC-29:** zero owners without the alternative declaration blocks Stage 4 and returns `Add at least one beneficial owner or declare that no natural person holds 25.00% or more ownership.` / `Zero beneficial owners without alternative declaration.`
- [ ] **Client AC-30:** an eleventh owner is not created and returns `A maximum of 10 beneficial owners can be declared.` / `Beneficial owner count exceeded limit of 10.`
- [ ] **Client AC-31–AC-33:** owner under 18, share below 25.00%, or combined share above 100.00% is rejected without changing the owner list or total and returns the respective PRD UI/back-end messages: `Each beneficial owner must be at least 18 years old.` / `Beneficial owner below minimum age 18.`; `Each declared beneficial owner must hold at least 25.00% ownership or control.` / `Beneficial owner share below 25.00% minimum.`; `Combined ownership across all beneficial owners must not exceed 100.00%.` / `Combined beneficial ownership exceeded 100.00%.`
- [ ] **Client AC-34–AC-35:** missing mandatory senior-official input blocks Stage 4 with `Complete all mandatory senior managing official details before continuing.` / `Senior managing official mandatory field missing.`; age below 18 is rejected with `The senior managing official must be at least 18 years old.` / `Senior managing official below minimum age 18.`
- [ ] **E01-REQ-04:** an assistant response updates every mounted stage through the shared session signal without a reload.
- [ ] **Assistant AC-06:** each populated-field response updates the same live session snapshot used by the wizard; every returned field value and assistant-filled marker is available to its target stage for review without reload.
- [ ] **E01-REQ-05 / Assistant AC-16:** a manual edit removes the marker for that exact canonical key in both API response and UI; unrelated markers remain.
- [ ] **E01-REQ-05 / Client AC-30:** the add-owner action is unavailable at 10 entries and the API still rejects a stale 11th-owner request with the exact existing messages.
- [ ] Stage 5 slots display either no carried file or a carried-forward status without changing direct upload behavior.
- [ ] Stage 4's two GDPR flags are never rendered as assistant-filled fields.
- [ ] Stage 3 back/forward navigation and owner edit/remove totals remain correct.

## Test Tasks

- Add client API tests for Stage 1/2 required fields and validation boundaries, alternative ownership declaration, owner add/edit/remove/count/share/age/combined-share rules, and exact UI/back-end message pairs above.
- Add frontend journey tests for the owner and senior-official branches, owner form disablement at 10 entries, and marker clearing on a manual edit without clearing other canonical markers.
- Add a shared-store integration test that applies one assistant response and verifies the wizard, every mounted stage form, and Stage 5 slots receive the same session snapshot without navigation or reload.

## Dev Agent Record

<!-- Empty until implementation begins. -->

## QA Results

<!-- Empty until verification is run. -->

## References

- parent — `docs/epics/epic-01-client-gap-completion.md`, Requirements
- architecture — `docs/architecture.md`, Sections 4.4–4.5, 6.1, 6.4, 7.1
- client PRD — `docs/reference/prd-client.md`, AC-04, AC-10–AC-13, AC-30, Sections 3.1–3.7
- assistant PRD — `docs/reference/prd-assistant.md`, AC-06, AC-16, Sections 3.3, 3.5
