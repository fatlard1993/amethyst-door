# Amethyst Door - Development Guide

For what the mod is and how it plays, see [README.md](README.md).

## Installation

Install server-side alongside its declared dependencies (see `fabric.mod.json`); connecting clients
need only Pandorical. Version targets live in `gradle.properties` (Minecraft, loader, Fabric API)
and `fabric.mod.json` (Java).

## One Dimension, Not One Each

"A pocket dimension each" is the feeling; a plot each is the implementation. Dimensions are registered when a server loads its data and not afterwards, so one per player would mean restarting the server before anybody could open their first door. Plots sit half a kilometre apart in an empty world, which is out of sight and out of reach of every other plot, and needs nothing of the sort.

## Key Files

| File | Responsibility |
|------|---------------|
| `Main.java` | Entry point; the door, and what the geode refuses to let go of |
| `AmethystDoorBlock.java` | A door that does not open |
| `Pocket.java` | Where everybody's geode is |
| `PocketVault.java` | Whose plot is whose, and the doorstep each of them stepped off |
| `Geode.java` | Cutting a cluster of geodes, once or again; carrying a hollow across and mending its chests |
| `GeodeCommands.java` | `/geode`: asking to grow into somebody else's geode, and the answers |

## Art

`generate_icon.py` and `generate_textures.py` cut the mod's icon, door and item textures out of the
vanilla jar. Both are deterministic; re-run either after a Minecraft version bump.
