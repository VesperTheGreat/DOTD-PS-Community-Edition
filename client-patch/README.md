# DOTD client patch

Fork of [KitsukiDev/hk4e-patch-universal](https://github.com/KitsukiDev/hk4e-patch-universal) (GPL-3.0, derived from reversedrooms/hk4e-patch). Pattern-scans the client, swaps the RSA keys for ours (they match `src/main/resources/keys` of the server), and redirects all HoYo web traffic to the DOTD dispatch as plain HTTP.

**Change vs upstream:** the server is no longer hard-coded to `127.0.0.1:8088`. It is read from `diamonds-server.txt` (`host` or `host:port`) next to the game exe, default `82.22.77.169:10004` (`src/util.rs`).

Build (Linux cross or Windows): `rustup target add x86_64-pc-windows-gnu && cargo build --release --target x86_64-pc-windows-gnu` → `ext.dll`, installed as `Astrolabe.dll` beside `GenshinImpact.exe` (keep the original as `Astrolabe_orig.dll`).

Status: builds; **not yet tested against a real 7.2.0 client**. Unknown: whether the game's exe imports Astrolabe_* exports (the old DOTD build exported 47 of them) — if the client fails to start, that is the first suspect.
