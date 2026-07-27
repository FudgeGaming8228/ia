# IA

IA is a Minecraft Forge mod for **Minecraft: Java Edition 26.1**.

This repository currently contains a small, working foundation for future
features. It has a Forge entry point, development run configurations, a Gradle
wrapper, and an automatic GitHub build check.

## Requirements

- JDK 25
- Minecraft: Java Edition 26.1
- Minecraft Forge 62.0.9

Minecraft changed its version numbering in 2026. The requested version
is officially named `26.1`.

## Build on Windows

Open PowerShell in this folder and run:

```powershell
.\gradlew.bat build
```

The finished mod JAR will be in `build\libs`.

## Run a development client

With JDK 25 selected, run:

```powershell
.\gradlew.bat runClient
```

Forge creates a separate test game folder named `run`, so normal Minecraft
worlds and settings are not touched.

## Project layout

- `src/main/java` contains the mod's Java code.
- `src/main/resources/META-INF/mods.toml` contains the Forge mod metadata.
- `src/main/resources` will also contain future assets and data.
- `build.gradle` contains the Minecraft and Forge development setup.

## ModJam 2026

This base targets Minecraft 26.1, satisfying the contest requirement that Java
mods support Minecraft 26.1 or higher. The eventual entry should follow the
**Echoes of the Past** theme and must be published on CurseForge with a visible
GitHub repository or shared private repository for judging.

## License

No license has been granted yet. The project is currently all rights reserved
until the owner chooses a license.
