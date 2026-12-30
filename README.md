# EconGrowth

A standalone Fabric mod for Minecraft 1.21.1.

## Development requirements

- Java 21
- Gradle Wrapper (included)
- Minecraft 1.21.1
- Fabric Loader and Fabric API

## Build

Linux/macOS:

```bash
./gradlew build
```

Windows:

```bat
gradlew.bat build
```

The remapped mod JAR is produced in `build/libs/`.

## Project layout

- `src/main/java` — common/server-safe mod code.
- `src/client/java` — client-only initialization and UI/rendering.
- `src/main/resources` — Fabric metadata and shared resources.

The economic domain layer is intended to remain separate from Minecraft world,
entity, and UI code. No code or runtime dependency is taken from other mod
repositories.
