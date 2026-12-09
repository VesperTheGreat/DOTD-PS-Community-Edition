# TODO

## Next
- [ ] Client patch for 7.2.0 pointing at `https://genshin-dispatch-failure.os.failure.fail` (patch + launcher/patcher source still to be added to the repo)
- [ ] First real client login test (account create, enter world, relog)
- [ ] Re-enable DOTD boosted rates (EXP/Mora x5, drops/ley lines x3, resin +1/min) — currently x1.00
- [ ] Pin AstaPS-Resource to the commit this build was tuned for (`6cfecfb5`) and compare against latest
- [ ] CI: restore a GitHub Actions build (`.github/workflows`) so every push produces a jar

## Upstream
- [ ] Port AstaPS fixes after `a49f51aa` up to `abb1ac9d` (Stygian Onslaught 7.2, quest weather/dailytask vars, 7.2 public-stability branch) — a blind merge broke the build (duplicate methods), so port file by file
- [ ] Remaining 7.2 protocol gaps: [docs/protocol-7.2-gaps.md](docs/protocol-7.2-gaps.md), [docs/open-issues-7.2.md](docs/open-issues-7.2.md)
- [ ] `SetSceneWeatherAreaReq` field numbers still from 7.1

## Server / ops
- [ ] Command gate + abuse guard verification on the new deployment (progression + unstuck commands only)
- [ ] Backups of the Mongo database
- [ ] Optional: custom domain for dispatch (e.g. `genshin.failure.fail`)

## Docs
- [ ] Player install guide (patch, `diamonds-server.txt`, account creation)
- [ ] Document the rewards/ file format
