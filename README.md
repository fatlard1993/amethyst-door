# Amethyst Door

<a href="https://fatlard1993.github.io/ender-index/mod/github/fatlard1993/amethyst-door"><img src="https://fatlard1993.github.io/ender-index/badge.svg" alt="Get it on ender index"></a>

Six amethyst blocks, crafted in a door's shape, make a door. Place it anywhere, right-click it, and you are inside a hollow amethyst geode that nobody else can reach. Build in it as you like. The door on the far side brings you back to the exact spot you left from.

![Inside a geode: a hollow of amethyst walls stepping up round a flat crystal floor, with the amethyst door set into the far wall](screenshots/geode.jpg)

## What to know

- **Everyone gets their own geode** the first time they open a door, and it stays cut from then on.
- **Above the floor, the hollow is yours** to break, place, flood or fill. The shell does not give.
- **It returns you to where you were standing, not to where the door was**, so nobody is stranded.
- **An amethyst door does not open in a world that holds your things**, nor while [Spawn Lock](https://github.com/fatlard1993/spawn-lock) holds you at the spawn.
- **Geodes can grow into one another.** `/geode join <player>` asks; their `/geode accept` grows your geode into theirs, and the two rooms open into each other.

## Learn more

- [Your geode, and the way back](docs/your-geode.md): how a geode is layered, what you may build and break in it, the door inside, where it returns you, and going there from TP Me Plz's menu.
- [Growing Together](docs/growing-together.md): joining geodes into a cluster, who has to accept, and the `/geode` commands.

## For server owners

### Pandorical

Amethyst Door registers its block and item models through Pandorical's content sync, and **requires Pandorical on the server**. Players need Pandorical on their client too: the door is a block of the mod's own, and a game without Pandorical cannot join a server that has it.

### Commands for ops

| Command | What |
|---|---|
| `/geode force <geode> <onto>` | Grow one player's geode into another's without asking anybody, for when somebody in a cluster cannot be reached to answer |
| `/geode regrow <player>` | Grow a geode that an earlier build left too far out to open into its cluster again, closer in, everything in it carried across |

### Development

Installing, the map of the source, why every geode shares one dimension, and the art pipeline are in [DEVELOPMENT.md](DEVELOPMENT.md).

### License

MIT, see [LICENSE](LICENSE).
