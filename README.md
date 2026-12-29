# Magic Egg

<a href="https://fatlard1993.github.io/ender-index/mod/github/fatlard1993/magic-egg"><img src="https://fatlard1993.github.io/ender-index/badge.svg" alt="Get it on ender index"></a>

Throw an egg at a mob and it leaves its spawn egg behind. Throw an ender egg and you keep the mob itself, name, saddle and all.

![A sheep spawn egg lying in a flowery meadow where a sheep stood, the rest of the flock grazing round it](screenshots/meadow.jpg)

## What it does

- **A magic egg** thrown at any mob that has a spawn egg removes it and drops its spawn egg.
- **An ender egg** keeps the animal instead of the species. A magic egg thrown at a named, saddled, particularly coloured horse gives you back a horse. An ender egg gives you back *that* horse.
- **A miss** that hits a block may leave the egg whole, to be picked up and thrown again, or hatch something: chickens, most often, anywhere from one to ninety-nine of them.
- **The recipe** is four lapis, four ender pearls and an egg, and nobody is going to arrive at that by experiment. With [Village Quests](https://github.com/fatlard1993/village-quests) installed, a cleric who trusts you will describe it. The ender egg is an ordinary recipe, in your recipe book once you have picked up any of its ingredients.

## Round-up

With [PvP Dimensions](https://github.com/fatlard1993/pvp-dimensions) installed, an admin can start a round-up: the field fills with animals, everyone catches them with magic eggs, and a catch only scores once it is let out in your own pen. The most points banked when time runs out wins. You start right beside your pen, its colour across your screen, so it's yours from the first second.

PvP Dimensions' **Guess who** game can draw the magic egg as one of its suspects, too.

## Learn more

- [The magic egg and the ender egg](docs/eggs.md): what each keeps of the mob it hits, how an ender-bound egg is named, and what a miss hatches.
- [Learning it](docs/learning.md): what the cleric asks of you, and what they ask after.
- [Crafting recipes](docs/recipes.md): both recipes, laid out.
- [Round-up](docs/roundup.md): the game with PvP Dimensions, how a catch is banked, what each mob is worth, and its settings.

## For server owners

### Pandorical

[Fabric API](https://modrinth.com/mod/fabric-api) and [Pandorical](https://github.com/fatlard1993/pandorical) are required on the server. [PvP Dimensions](https://github.com/fatlard1993/pvp-dimensions), where installed, plays the round-up. Magic Egg registers its own assets through Pandorical's content sync, and uses Pandorical's `thrown_item` entity renderer to display the flying egg projectile on Pandorical-enabled clients.

Players need Pandorical on their own game as well: a server running it turns away a Java game without it. It draws the thrown egg in flight.

### Development

Installing and building are in [DEVELOPMENT.md](DEVELOPMENT.md).

### License

MIT, see [LICENSE](LICENSE).
