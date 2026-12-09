# Contributing to DOTD Community Edition

Thanks for helping. DOTD (Diamonds Of The Dark) is a community private server for Genshin Impact **7.2.0**, built on [AstaPS](https://github.com/MeChen618/AstaPS) (Grasscutter). Research and preservation only; not affiliated with HoYoverse / miHoYo.

## Ways to help
- **Report bugs** — open an issue with your UID, client version, what you did, what you expected, and the relevant lines from `logs/latest.log`.
- **Fix bugs / add features** — see [TODO.md](TODO.md) for what is open. 7.2 protocol gaps are in [docs/protocol-7.2-gaps.md](docs/protocol-7.2-gaps.md).
- **Improve data** — drops, spawns, rewards and shop data live in `data/` and `rewards/`.
- **Join the community** — the Discord is the fastest way to reach us; pick the *DOTD* role in onboarding.

## Setup
Requirements: JDK 21, MongoDB, a 7.2.0 resource pack in `resources/` ([AstaPS-Resource](https://github.com/MeChen618/AstaPS-Resource)). See the README.

```
JAVA_HOME=/path/to/jdk21 ./gradlew jar -PskipHandbook=1
```
The protocol sources are large — on a small machine cap Gradle: `--max-workers=1 -Dorg.gradle.jvmargs=-Xmx768m` and `DOTD_JAVAC_HEAP=3g`.

## Pull requests
1. Fork, branch from `main` (`fix/<thing>` or `feat/<thing>`).
2. Keep changes focused; one fix or feature per PR.
3. Make sure `./gradlew jar` compiles and the server boots to `Done!` before opening the PR.
4. Describe what changed and how you tested it in-game.

## Rules
- **Never commit secrets**: tokens, passwords, private keys beyond the public Grasscutter `keys/` already in the tree, player data or database dumps.
- Do not add game client files, ripped assets or anything copyrighted — server code and our own data only.
- Don't rework generated protocol sources by hand; use the protocol generation docs in `docs/`.
- Be respectful. No harassment; keep discussion on the work.

## License
Contributions are licensed under the repository's license (see `LICENSE`).

## PR bot (auto-merge + deploy)
Every non-draft PR to `main` is checked by a bot within seconds:
1. **Trust gate** — author must be a collaborator, or a maintainer adds the `approved` label after reading the diff (forks always need it).
2. **Static scan** — no secrets/tokens/private keys in the diff; changes to build scripts, `lib/`, `keys/`, `.github/`, `tools/`, `client-patch/` or any binary/script file need the `approved` label.
3. **Compile** — the merge result must build (`gradlew jar`).
4. If all pass it **squash-merges and deploys** to the live server, health-checks dispatch, and rolls back automatically if unhealthy. Results are commented on the PR and posted in Discord `#dotd-dev-log`.

Add the `hold` label to stop the bot from touching a PR.
- Target game version lives in `GAME_VERSION`; releases are tagged `<game version>-dotd.<build>` (bump the file when the client updates).
