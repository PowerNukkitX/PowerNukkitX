# PowerTodiumX

A new, independently designed Minecraft: Bedrock Edition server written in Java.

> **Status: foundation / experimental.** This branch is a clean source-tree restart. It is not yet a playable Bedrock server.

## Goals

- Java 25 and Gradle.
- Bedrock 1.26.70 baseline (protocol 2259).
- Server architecture designed independently; no PowerNukkitX runtime code is used in this source tree.
- Versioned game-data ingestion from [BedrockExtractor](https://github.com/PowerNukkitX/BedrockExtractor).
- Native Java plugin API.
- A JavaScript runtime and a compatibility layer for selected `@minecraft/server` APIs.
- Behavior Pack and Resource Pack loading, entity/component systems, world storage and networking.

## Modules

| Module | Responsibility |
| --- | --- |
| `:server` | Executable and lifecycle |
| `:bedrock-data` | Extractor manifest, hashes and versioned data |
| `:plugin-api` | Stable Java plugin contracts |
| `:script-runtime` | JavaScript runtime boundary and Bedrock Script API bridge |

## Build

Requires JDK 25 and Gradle 9.2.1 or newer.

```sh
gradle clean test build
gradle :server:run
```

## BedrockExtractor integration

The server consumes the published release assets and verifies them against the release manifest. It does not need to run the extractor on every startup. The extractor currently documents block palettes, items, recipes, creative inventory, biomes, tags and other game data. Script API compatibility is a separate runtime implementation; the extractor's game-data output must not be mistaken for an implementation of Mojang's JavaScript APIs.

## Current limitations

This foundation does not yet implement RakNet, the Bedrock login/resource-pack handshake, chunk serialization, gameplay, or a complete `@minecraft/server` surface. Those are explicit engineering milestones, not claimed features.

## License

LGPL-3.0-or-later. See `LICENSE` before distributing derivative components.
