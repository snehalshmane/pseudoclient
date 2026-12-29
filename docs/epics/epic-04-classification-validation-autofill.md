# Epic 4 — Document Classification, Domain Validation & Blank-Field Auto-Fill

**Status:** Approved

## Outcome

Use Gemini as an advisory classifier and mapper over bounded locally extracted text, then deterministically validate its allowlisted result, reject unrecognized or unreadable files without carrying them forward, and atomically fill eligible blank fields with review summaries.

## Requirements

- **E04-REQ-01 — Reject unusable documents:** the system shall accept a Gemini-proposed type only from the three recognized document types and the fixed response schema, confirm it against supported file format and allowlisted source fields, and not merge or carry forward unrecognized or zero-field/unreadable files.
- **E04-REQ-02 — Validate extracted values:** the system shall skip low-confidence or invalid values with field-specific reasons and apply age, LEI, ownership, combined-ownership, and beneficial-owner count rules.
- **E04-REQ-03 — Fill eligible blanks:** the system shall accept only unique canonical keys from the 19-field allowlist for the detected source type, fill matching blank values, mark each filled field, and return a populated-fields summary and skipped-fields warning list in one session mutation.

## Invariants & Boundaries

- **INV-1 — Atomic merge:** invalid, unreadable, and low-confidence data does not corrupt pre-extraction state.
- **INV-2 — Client rules apply:** age is at least 18; LEI is exactly 20 alphanumeric characters; each beneficial-owner share is 25.00%–100.00%; combined ownership is at most 100.00%; maximum owners is 10.
- **INV-3 — Target boundary:** only the 19 Assistant PRD Section 3.5 fields are extraction targets; Stage 4 fields and consent flags are excluded.
- **INV-4 — Advisory LLM:** Gemini proposes document type and values but cannot mutate session state; deterministic Java validation and merge services remain the only writers.
- Malformed JSON, duplicate/unknown keys, unsupported type values, or values outside the expected response shape are rejected without applying fields or document changes.
- Existing user-entered values are never overwritten in this epic; differing values are queued for Epic 5.

## Stories

- [Story 05 — Classification, field validation, and atomic blank-field auto-fill](../stories/story-05-classification-validation-autofill.md)

## Done when

- All 19 fields map to stable canonical keys and are validated before fill.
- AC-06, AC-18–AC-19, AC-27–AC-28, and AC-33–AC-37 pass, including valid-field fill alongside warnings for invalid fields.
- Unrecognised and unreadable documents result in `Not carried forward` and no field mutation.
- Gemini output is schema-checked, confidence-gated, field-allowlisted by source document type, and revalidated locally against client rules before merge.

## References

- assistant PRD — `docs/reference/prd-assistant.md`, AC-06, AC-18–AC-19, AC-27–AC-28, AC-33–AC-37, Sections 3.3, 3.5
- client PRD — `docs/reference/prd-client.md`, Sections 3.1–3.4
- architecture — `docs/architecture.md`, Sections 4.5, 5.4, 5.6–5.7, 8.2
