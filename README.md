# kotlin-swing-tips

kotlin-swing-tips is a project that ports the sample code from https://github.com/aterai/java-swing-tips to Kotlin.

## AI coding agents

- [AGENTS.md](AGENTS.md): instructions for AI coding agents (Japanese, with an English summary).
- `.claude/`: shared [Claude Code](https://code.claude.com/docs) settings. A `PostToolUse` hook compiles and ktlint-formats an example after each edit. It needs `sh`, `jq`, `gradle` and `ktlint` on `PATH`, and does nothing if any of them is missing.
