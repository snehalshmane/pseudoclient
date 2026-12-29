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

## Short Story Workflow Triggers
When the user prompt starts with `RUN DEV` followed by a story file path:
1. Read `.agents/skills/bmad-dev/SKILL.md` (adopt the BMad Developer persona strictly).
2. Read `docs/architecture.md`, `docs/reference/prd-client.md`, `docs/reference/prd-assistant.md`, `docs/reference/prd-decision-agent.md`, and the specified story file.
3. Inspect existing code first so you extend the current 5-stage client session and components without duplicating endpoints or breaking existing features.
4. Implement all Backend and Frontend tasks in the story using exact field names, validation thresholds, and verbatim UI/back-end messages from the PRDs.
5. Check off each `[x]` task box in the story file as you complete it.
6. Write and run automated unit and integration tests for every mapped AC and edge case.
7. Update the story's **Dev Agent Record** section and set its status to `Ready for Review`.
8. **Do NOT commit or push changes:** Leave all modified and newly created files uncommitted in the working tree for manual review. Never run `git commit`, `git push`, or `git add`.

When the user prompt starts with `RUN QA` followed by a story file path:
1. Read `.agents/skills/bmad-qa/SKILL.md` (adopt the BMad QA persona strictly).
2. Read `docs/reference/prd-client.md`, `docs/reference/prd-assistant.md`, `docs/reference/prd-decision-agent.md`, `docs/architecture.md`, and the specified story file.
3. Audit the implementation and tests against every mapped Acceptance Criterion, exact UI/back-end message, validation threshold, session isolation rule, and lock cleanup requirement.
4. Run the test suite to verify everything builds and passes, adding any missing edge-case tests if needed.
5. Record findings in the story's **QA Results** section. If all checks pass, set the story status to `Done`; otherwise list the exact fixes needed. 