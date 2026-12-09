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
