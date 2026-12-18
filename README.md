# Amethyst Door

<a href="https://fatlard1993.github.io/ender-index/mod/github/fatlard1993/amethyst-door"><img src="https://fatlard1993.github.io/ender-index/badge.svg" alt="Listed on ender index" height="20"></a>

Six amethyst blocks make a door. Place it anywhere, right-click it, and you are inside a hollow amethyst geode that nobody else can reach. Build in it as you like. The door on the far side brings you back to the exact spot you left from.

## Your Geode

Everyone gets their own, and gets it the first time they open a door: it is cut then, and it stays cut. Layered the way a real geode is, outside in: basalt skin, calcite rind, amethyst you can actually see, some of it budding. What grows off it grows into the hollow and is shell too, bud and cluster alike: a cluster that could be broken over a budding block that could not would be a shard farm, and the geode is a room. A floor is laid across the bottom third, solid crystal from there down to the shell, because a sphere is a lovely shape to look at and an awful one to put a chest on. The door is set into the north wall, in a frame cut for it, and you arrive three blocks in front of it, facing into the room.

**The shell does not give.** Everything in the hollow above the floor is yours to break, place, flood or fill. Everything from the amethyst outwards is not, and neither is the floor, the sill under the door or the door itself, whoever you are: only creative mode gets through, for repairs. Something you have set into a hole in the floor is still yours. That is not a rule for its own sake: on the other side of the shell is empty space with no floor, and a hole in it is a hole somebody falls out of and cannot climb back into.

## The Way Back

The door inside is permanent and cannot be broken. Should it ever be missing all the same, the geode is cut again the next time its owner arrives or loads in, and they are stood on the floor in front of the door.

**Not from a world that holds your things.** An amethyst door does not open in a world whose mod keeps your own things aside while you are there (a [PvP Dimensions](https://github.com/fatlard1993/pvp-dimensions) arena, the [Learning Blocks](https://github.com/fatlard1993/learning-blocks) classroom, a [Minicraft](https://github.com/fatlard1993/minicraft) workshop or dream), nor while the server is holding you short of play (a password pen): it says so and you stay where you are. Leave that world its own way first. The same goes for a trip to your geode that another mod offers.

**It returns you to where you were standing, not to where the door was.** The door you came in by is a block, and a block can be mined by somebody else while you are inside. Recording the doorstep rather than the doorframe is what stops that stranding anyone.

## Growing Together

Geodes can grow into one another. `/geode join <player>` asks; their `/geode accept` grows your geode into theirs (partly inside their sphere, at a bearing and a height of its own, everything you built carried across), and the two rooms open into each other where the crystal walls meet. Each of you still has your own door into your own room; a grown geode's door is in the wall facing away from the one it grew onto. Any number can grow together.

A cluster is a community: everyone already grown into it has to accept the newcomer, any one of them can `/geode deny`, and all of them must be online to be asked. An ask lapses after two minutes. Only a geode standing alone can go and join; one that others have grown onto stays where it is. Crystal that has grown together does not come apart, and the ask says so, with Accept and Deny to click.

The same three are a **Geode** action menu: **Grown with**, **Grow together** (pick who by face) and **Mend chests**.

| Command | Who | What |
|---|---|---|
| `/geode join <player>` | anyone | Ask to grow your geode into that player's |
| `/geode accept` | anyone | Agree to the ask put to you |
| `/geode deny` | anyone | Refuse it; nothing changes |
| `/geode who` | anyone | Whose geodes yours is grown together with |
| `/geode mend` | anyone | Put back together any double chest in your cluster that came apart |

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
