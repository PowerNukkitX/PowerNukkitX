# PowerTodiumX

Independent Minecraft: Bedrock Edition server foundation in Java.

> **Status: early networking/data foundation.** BedrockExtractor release ingestion and a NetherNet listener are wired in. Full login, packet serialization, world simulation and gameplay are not implemented yet; this is not yet a playable survival server.

## Baseline
- Java 25 / Gradle 9.2.1+
- Bedrock 1.26.70 and 1.26.71: protocol **2259**
- NetherNet (WebRTC) as the primary transport. No RakNet listener is configured.
- BedrockExtractor release assets are downloaded and SHA-256 verified.

## Modules
| Module | Responsibility |
|---|---|
| `:server` | Lifecycle and NetherNet listener |
| `:bedrock-data` | Extractor release downloader and integrity verification |
| `:bedrock-protocol` | Protocol 2259 profile and packet primitives |
| `:plugin-api` | Java plugin contracts |
| `:script-runtime` | JavaScript runtime boundary |

## Build
Requires JDK 25 and Gradle 9.2.1+.
```sh
gradle clean test build
```

## Download BedrockExtractor data
```sh
gradle :server:run --args="--update-data 1.26.70"
```
Use `--update-data latest` for the latest stable extractor release. The updater downloads all release assets into a staging directory, reads the real manifest fields (`bdsVersion`, `releaseTag`, `protocol`, `sha256`), verifies each file, and only then swaps the active data directory.

## Start
```sh
gradle :server:run --args="--data-dir=gamedata --port=19132 --name=PowerTodiumX --max-players=20"
```
NetherNet uses HTTP signaling and WebRTC/ICE/DTLS/SCTP. Open both TCP and UDP on the configured port. The operator key is generated at `identity/nethernet-operator.pem`; keep it between restarts so clients retain the same trust identity.

## Honest protocol status
The listener advertises protocol 2259 and currently reads the first VarInt packet ID for diagnostics. It does not yet implement login JWT validation, encryption handshake, compression negotiation, resource-pack negotiation, chunk delivery or gameplay. These protocol layers are the next implementation work, not claimed features.

See [CloudburstMC Network](https://github.com/CloudburstMC/Network), [NetherNet onboarding guide](https://mojang.github.io/bedrock-protocol-docs/guides/nether-net-onboarding-guide/) and [BedrockExtractor](https://github.com/PowerNukkitX/BedrockExtractor).
