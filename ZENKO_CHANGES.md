# Zenko: what changed from AndroidHarness

## Branding
- App name `Zenko`, package `com.zenko.agent` (Kotlin sources, manifest, AIDL, JNI symbols, tests, docs).
- Donation, Discord and Play Store promotion removed from the UI and README.
- LICENSE keeps the original MIT notice (Sanuu7) and adds ours. About screen credits the original author.

## Agent "brain"
- `agent/AgentEngine.kt`: new "Engineering method" block in the Code system prompt (understand, plan, root-cause debugging, minimal scope, no placeholders, proportional verification, stop repeating failing commands, prompt-injection and secret hygiene, reply in the user's language).
- `agent/GoalJudge.kt`: skeptical checker; unverified claims, stale passes, hidden errors and stubs do not count as "met".
- `agent/RetryPolicy.kt`: more transient provider errors are retried (502/503-style gateway messages, truncated streams, busy servers).
- `core/ChatExperience.kt`: Chat checks maths/logic/code before answering and admits uncertainty.

- `assets/skills/quality-gate/SKILL.md` (new): finish-line procedure. Run the project's checks after the last edit, get an independent read-only review of the diff from a subagent (`task` tool), fix root causes, and save reusable lessons with `remember`. The Code prompt tells the agent to load it before any final answer that changed files.
- `llm/FallbackPolicy.kt`: fallback chain up to 8 models. `ui/settings/ProviderSheet.kt`: removed the pinned third-party A2Agent gateway; added NVIDIA NIM and SambaNova presets.

- `data/SettingsRepository.kt`: default reasoning level for Code is now Medium instead of Off. Models without a reasoning control still resolve to Off automatically. Change it in the chat's thinking menu if you want cheaper, faster runs.

## You must do before building
1. Replace `YOUR_GITHUB_USER` with your GitHub username everywhere:
   `grep -rl YOUR_GITHUB_USER . --exclude-dir=.git | xargs sed -i 's/YOUR_GITHUB_USER/yourname/g'`
   (the in-app updater only trusts APKs from that repo's releases).
2. Build: `./gradlew :app:assembleDebug` (JDK 17 + Android SDK). This was NOT compiled in the sandbox.
3. The free keyless provider is a third-party gateway (see `llm/HarnessProvider.kt`), so its limits are outside this repo.
