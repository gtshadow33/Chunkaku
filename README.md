# ChunkKeeper

Server-side NeoForge mod for Minecraft **1.21.1** that progressively generates missing chunks around the last known positions of players, even while they are offline.

Existing chunks are never regenerated or modified.

## Features

- Generates chunks around online players and around players who logged out in the last 24 hours.
- Skips chunks that are already generated (checked on disk without loading them).
- Works from the center outwards, one small batch at a time, to keep TPS stable.
- Uses chunk tickets with a timeout; no chunk is left force-loaded.
- Optional pause when no players are online, or when too many are online.
- Supports all dimensions (Overworld, Nether, End).
- Server-side only.

## Requirements

| Component | Version |
|-----------|---------|
| Minecraft | 1.21.1 |
| NeoForge  | 21.1.268 or newer |
| Java      | 21 |

## Installation

1. Download `chunkkeeper-<version>.jar` from the releases page.
2. Put it in the server's `mods/` folder.
3. Start the server. The config file is created at `config/chunkkeeper-common.toml`.

Players do not need to install the mod.

## Configuration

`config/chunkkeeper-common.toml`

| Option | Default | Range | Description |
|--------|---------|-------|-------------|
| `generacion.radioChunks` | `16` | 1–128 | Radius, in chunks, around each player position. |
| `generacion.chunksPorTick` | `1` | 1–100 | Maximum chunks requested on each interval. |
| `generacion.intervaloTicks` | `20` | 1–1200 | Ticks between requests (20 ticks = 1 second). |
| `jugadores.soloConJugadores` | `false` | true/false | Only generate while at least one player is online. |
| `jugadores.limiteJugadores` | `10` | 0–100 | Generation pauses when this many players are online. `0` = no limit. |

With the defaults the mod generates about 1 chunk per second. Raise `chunksPorTick` or lower `intervaloTicks` for more speed, at the cost of server load.

## Commands

All commands require permission level 2 (operator).

| Command | Description |
|---------|-------------|
| `/chunkkeeper info` | Shows mod version and author. |
| `/chunkkeeper status` | Shows whether generation is active, online players and progress statistics. |
| `/chunkkeeper queue` | Shows pending, in-progress and registered chunks. |

## How it works

1. On join/leave and every 5 seconds, the mod collects the positions of online players and of players saved in `chunkkeeper/players.json` (last 24 hours).
2. Missing chunks within the configured radius are queued, nearest first.
3. Each queued chunk is checked on disk. If it is already fully generated, it is skipped.
4. The remaining chunks are loaded with a temporary ticket so the server generates them, then the ticket is released.

Player positions are saved when a player logs out, in `<server>/chunkkeeper/players.json`.

## Known limitations

- A single queue is used for all players; a player with a large pending area can delay the others. Round-robin distribution is planned.
- Positions are saved only on logout. If the server crashes, positions of players who were online are lost.
- Chunk records are kept in memory until the server stops, so very large radii over long uptimes use more RAM.

## Building

```bash
git clone https://github.com/gtshadow33/ChunkKeeper.git
cd ChunkKeeper
./gradlew build
```

The jar is created in `build/libs/`.

To test in a development server: `./gradlew runServer`.

## License

ChunkKeeper is released under the [MIT License](LICENSE).

The original NeoForge MDK template components retain their original MIT license and attribution. See [TEMPLATE_LICENSE.txt](TEMPLATE_LICENSE.txt).

## Credits

- **NeoForged project:** Original NeoForge MDK template used as the starting point for the project.
- **NeoForge:** Minecraft modding platform used by ChunkKeeper.

ChunkKeeper is an independent project and is not affiliated with or endorsed by NeoForged.