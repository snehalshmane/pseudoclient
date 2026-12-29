# Mandatory BMAD Method Rules
Every response MUST start with:
`[BMAD Active | Role: <Agent> | Skill Read: <exact .agents/... path> | Target: <file>]`

## Source of Truth
1. Existing codebase (`backend/`, `frontend/`, `pseudoclient/`) — Ground truth for the 5-stage client form.
2. `docs/prd-client.md` — 5-stage onboarding client requirements.
3. `docs/prd-assistant.md` — Agentic Onboarding Assistant requirements (`AC-01`–`AC-37`).
4. `docs/architecture.md` — Unified technical design.
5. `docs/stories/*.md` — Scoped implementation tasks.

## Rules
- Never write or modify application code unless implementing an approved story in `docs/stories/`.
- Preserve all field names, validation thresholds, and UI/back-end messages from `docs/prd-assistant.md` verbatim.