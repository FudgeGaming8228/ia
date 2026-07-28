# IA

IA is a Minecraft Java Edition 26.2 Forge mod for CurseForge ModJam 2026.

## Dire Wolf

The Dire Wolf is a rare creature in cold and taiga biomes. Wild wolves watch
nearby players, bark a warning, and flee from unsafe movement instead of
becoming hostile. Staying crouched or nearly motionless gives them time to calm
down. A bone has a one-in-three chance to tame one; tamed Dire Wolves can sit,
follow and defend their owner, heal and breed with wolf food, and persist with
their owner data.

The entity uses the supplied Blockbench geometry, animations, and 128×128
texture through GeckoLib 5.5.3. Its laying, warning, fleeing, and wet-weather
shake choices are server-authoritative and synchronized to clients.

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

The `check` lifecycle includes dependency-free winter and Dire Wolf validation
tasks. They verify winter stage math, persistence and deterministic weather,
plus Dire Wolf safety classification, its exact 20% laying threshold, action
exclusivity, required resource paths, animation keys, texture dimensions, and
the integrity of the supplied assets.
