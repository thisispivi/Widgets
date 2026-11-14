@AGENTS.md
@CODING_GUIDELINES.md

Claude-specific notes only. Shared rules live in the two files imported above.

- `.claude/settings.json` allows the verification commands (`./gradlew check`,
  `spotlessApply`, `scripts/dead_code.py`) and read-only git and `gh` calls, so
  they run without a prompt.
- `.claude/agents/guidelines-reviewer.md` reviews a branch against
  `CODING_GUIDELINES.md` before a pull request; run it after `check` passes.
