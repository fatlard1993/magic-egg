# Magic Egg - Development Guide

For what the mod is and how it plays, see [README.md](README.md).

## Installation

Install server-side alongside its declared dependencies (see `fabric.mod.json`); connecting clients need only Pandorical. Version targets live in `gradle.properties` (Minecraft, loader, Fabric API) and `fabric.mod.json` (Java).

## Building from Source

Magic Egg builds against Pandorical's live source, not a published artifact: `settings.gradle` includes `../pandorical`. It also compiles the round-up against PvP Dimensions' jar, at the version in `../pvp-dimensions/gradle.properties`, so that has to be built first (`mc-build pvp-dimensions`). Clone all three side by side or the build fails before it starts.

```bash
git clone https://github.com/fatlard1993/pandorical.git
git clone https://github.com/fatlard1993/pvp-dimensions.git
(cd pvp-dimensions && ./gradlew build)
git clone https://github.com/fatlard1993/magic-egg.git
cd magic-egg
./gradlew build
```

The built jar will be in `build/libs/`.

## Key files

| File | What it holds |
|---|---|
| `MagicEggEntity` | the thrown egg: a catch, what an ender egg keeps of the mob, and what a miss hatches |
| `Catches` | another part's say in a catch: whether a mob may be taken, and where its spawn egg goes |
| `roundup/Roundup` | the round-up, a game of PvP Dimensions declared as its `pvp-dimensions-game` entrypoint and so loaded only beside it: the field kept full, each side's pen built and guarded, banking, the scoreboard line and the win |
| `roundup/Herd` | the one table the round-up scores by: every kind it lets loose, its points and how often it turns up |
| `pvp-dimensions/games/roundup.json` | the preset a new round-up starts from |

## Tests

```
xvfb-run -a -s "-screen 0 2048x1152x24" ./gradlew runClientGameTest -Ptest.level=full
```

`RoundupPlays` starts a round-up from its own preset and plays it through: the field fills, a panda is caught with a real egg and only carried, refused in the field, banked in the player's pen, kept from being caught again or wandering off, and time running out crowns the player. With `-Ppictures` it also takes the round-up page's picture once the panda is banked, `screenshots/roundup`, cropped with `mc-shots --crop 250,0,1920,1080`. It plays in its own world rather than `Smoke.run`'s, whose session does not hand out the connection a picture is taken through.
