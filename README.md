# Jayver Client

Luxury minimalist Minecraft client and Fabric mod.
Quiet-luxury design language: obsidian canvas `#090a0c`, smoked-glass panels
`rgba(18,20,24,0.78)`, `#f5f5f5` / `#8e94a0` text, a single `#34d399` live
accent — no RGB clutter.

## Modules

| Module | What it is |
| --- | --- |
| `client-core/` | Pure Java 21, zero Minecraft dependencies: frame telemetry (ring buffer, FPS, 1% low, avg frame ms, GC pause delta, heap), typed module settings with atomic JSON persistence, HUD layout model (0–1 anchors, 8px grid, clamping, reset), fair-play rules with restore-on-disconnect, and the JCIP/1.0 IPC client (`java.net.http` WebSocket + Gson only). |
| `fabric-1.21.11/` | Primary adapter (MC 1.21.11, Java 21, yarn). Obsidian splash overlay, custom title screen, six glass-pill HUD widgets, Right Shift click GUI with search + inline settings, drag-and-drop HUD editor, Smooth Zoom, Fullbright and fair-play-aware Freelook. |
| `fabric-26.3/` | Secondary scaffold (MC 26.3, Java 25, unobfuscated loom) sharing `client-core`. |

## Build

Requires JDK 21 and JDK 25 (Gradle toolchains) plus network access to
`maven.fabricmc.net`.

```bash
./gradlew :client-core:test          # Phase 1 — unit tests
./gradlew :fabric-1.21.11:build      # Phase 2 — primary Fabric mod
./gradlew :fabric-26.3:build         # Phase 2 — 26.3 scaffold
./gradlew build                      # everything (CI runs the three gates)
```

CI (`.github/workflows/build.yml`) runs all three gates, then publishes the
jars with `SHA256SUMS.txt`.

## Configuration & IPC

Settings persist to `<gameDir>/config/jayver-client.json` (temp file → flush →
atomic move; a corrupt file is backed up to `.corrupt` and regenerated).

Jayver IPC (`ws://127.0.0.1:<port>/ipc`) activates only with
`-Djayver.ipc.port=…` and `-Djayver.ipc.token=…`; otherwise the client logs a
single `Standalone mode — Jayver IPC disabled` line and never retries.
Protocol: [`docs/JCIP-1.0.md`](docs/JCIP-1.0.md).

## Compliance

Original Fabric + Mixins code only — no Mojang code, Sodium, Entity Culling,
or GPL/PolyForm dependencies. See [`LICENSE`](LICENSE).

Copyright © Mad-Compile. All rights reserved.
