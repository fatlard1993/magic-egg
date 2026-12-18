# Magic Egg

<a href="https://fatlard1993.github.io/ender-index/mod/github/fatlard1993/magic-egg"><img src="https://fatlard1993.github.io/ender-index/badge.svg" alt="Get it on ender index"></a>

Throw an egg at a mob and it leaves its spawn egg behind. Throw an ender egg and you keep the mob itself, name, saddle and all.

![A sheep spawn egg lying in a flowery meadow where a sheep stood, the rest of the flock grazing round it](screenshots/meadow.jpg)

## What it does

**Magic Egg**: A throwable projectile that instantly converts mobs into spawn eggs
- Throw it at any mob to remove them and drop their spawn egg
- Works on any mob that has a spawn egg
- Grants an advancement for your first capture

**Ender Egg**: the same throw, except it keeps the animal instead of the species

A magic egg thrown at a named, saddled, particularly coloured horse gives you back a horse. An ender egg gives you back *that* horse.

- An eye of ender in the recipe, in place of the pearl at the top
- The spawn egg it drops carries the mob's own save data, so placing it puts the same mob back: variant, custom name, saddle, tamed-by, health, inventory, everything it was carrying
- The dropped egg glints and is called "Ender-Bound Cow" rather than "Cow Spawn Egg", so it never passes for a plain one. A named mob's egg carries the name, with "Ender-Bound Horse" beneath it, so a shulker box of them is readable at a glance
- Where it stood and who it was are deliberately not kept. The mob arrives where you put it, and gets a new identity, because the eggs stack and two mobs cannot share one
- Otherwise identical: same throw, same stack size, same behaviour on a miss

### Missing

A throw that hits a block instead of a mob:

- **One time in four the egg doesn't break at all.** It lands as an item, to be picked up and thrown again
- Of the ones that do break, one in four hatches something:
  - 6 in 8: **chickens**, anywhere from one to ninety-nine of them, mixed species and mixed ages, rolled per bird. Most flocks are a handful; roughly one miss in sixteen can run away with itself
  - 1 in 8: a random mob
  - 1 in 8: one chicken on fire (a "lava chicken"), which has an advancement of its own

## Learning it

The recipe is four lapis, four ender pearls and an egg, in a particular arrangement, and nobody is going to arrive at that by experiment.

So with [Village Quests](https://github.com/fatlard1993/village-quests) installed, a cleric who trusts you will describe it and ask you to bring the pieces. Nothing is taken: you gathered exactly one magic egg's worth of materials, and the payoff is being able to make one on the walk home.

Then they ask you to throw it at something and come back and tell them, because knowing a recipe is not the same as knowing what a thing does. That second half only appears for someone already taught and not yet shown.

The ender egg is not part of that conversation. It is an ordinary recipe, in your recipe book once you have picked up any of its ingredients, and written out below.

## Crafting recipes

A magic egg is an egg surrounded by alternating lapis lazuli and ender pearls. An ender egg is the same working with an eye of ender where the top pearl goes.

![The magic egg recipe in a crafting grid: an egg in the middle, ender pearls at the sides and lapis lazuli in the corners](screenshots/recipe.png)

```
 Magic Egg      Ender Egg

  L E L          L Y L
  E G E          E G E
  L E L          L E L
```

| Symbol | Item |
|--------|------|
| L | Lapis Lazuli |
| E | Ender Pearl |
| Y | Eye of Ender |
| G | Egg (white, blue or brown) |

## For server owners

### Pandorical

[Fabric API](https://modrinth.com/mod/fabric-api) and [Pandorical](https://github.com/fatlard1993/pandorical) are required on the server. Magic Egg registers its own assets through Pandorical's content sync, and uses Pandorical's `thrown_item` entity renderer to display the flying egg projectile on Pandorical-enabled clients.

**The Pandorical mod must be installed client-side** to see the thrown egg rendered in flight.

### Development

Installing and building are in [DEVELOPMENT.md](DEVELOPMENT.md).

### License

MIT, see [LICENSE](LICENSE).
