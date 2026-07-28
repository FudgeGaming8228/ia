# IA

IA is a Minecraft Java Edition 26.1 Forge mod for CurseForge ModJam 2026.

## Global winter foundation

The Overworld now has one server-authoritative winter timeline. It advances from
0 to 1 over 120 minutes of active play, pauses when no real non-spectator player
is online, persists with the world, and never uses daylight time as its clock.
Snow periods become longer and more common across eight named stages. At maximum
severity the default configuration maintains permanent heavy snow and a
seven-block outdoor whiteout.

During a snow period, the client uses Minecraft's supported replaceable weather
renderer to render snow in warm and dry biomes without changing biome registry
data. Precipitation columns start at the motion-blocking heightmap, keeping them
above solid roofs. Bounded local snowflake particles add late-stage intensity.
The fog layer uses Forge viewport events, sampled outdoor exposure, and gradual
client smoothing. Water, lava, powder snow, Blindness, and Darkness remain under
their specialized vanilla fog handling.

## Administration

All commands require game-master permission:

- `/winter status`
- `/winter setprogress <0.0-1.0>`
- `/winter setstage <0-7>`
- `/winter addtime <minutes>`
- `/winter pause <true|false>`
- `/winter reset`

## Server configuration

The world server config is generated at `serverconfig/ia-server.toml`.

- `durationMinutes = 120`
- `pauseWithoutPlayers = true`
- `affectedDimensions = ["minecraft:overworld"]`
- `forceAllPrecipitationToSnow = true`
- `finalFogEndDistance = 7.0`
- `permanentSnowAtMaximum = true`

## Development

This project requires Java 25.

```text
gradlew.bat clean build
```

The `check` lifecycle includes the dependency-free `winterCoreTest` task, which
verifies stage boundaries, persistence clamping and deterministic weather RNG,
coverage targets, and ambient-cold foundation behavior.
