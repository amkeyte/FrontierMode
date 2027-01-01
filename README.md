# Frontier Mode

**@ the Edge.**

Amethyst Keepers have invaded the overworld. Defeat them to expand the Frontier and push back the Wilds.

*Writing a mod? [Satchel](#satchel), the library behind Frontier Mode, is further down.*

You spawn into what looks like any Minecraft world. Nearby stands an old ruin, and in it a creature you've seen a hundred times. This one runs from you. A few steps into the chase, a thundering sound pounds your head, and a horde of zombies is coming, faster than you've ever seen. Turn to run, and a second horde appears behind you. Game over, you think.

But they never reach you. They vanish with a growl and a puff of smoke, all along the same invisible line, and another line behind you. A new advancement pops: Rule #3. Everybody knows Rule #1, never dig straight down, and Rule #2, never dig straight up. Rule #3 can only mean one thing: never cross into the Wilds.

A zombie did tag you for a couple of hearts, and healing has made you hungry. The creature drops food. There's only one thing to do.

## What it is

Frontier Mode is one mod with many connected features that add up to a single, coherent game loop.

- **Hunt Amethyst Keepers.** They are a progression of bosses. Each one you defeat expands your Frontier, and a new Keeper appears somewhere else. Where? Only the RNG knows.
- **Learn the world.** There is no tutorial. You learn where it's safe and where it isn't by paying attention, and sometimes by respawning. A few advancements offer occasional guidance, but nothing is given for free.
- **Find the tools.** Special materials, items and enchants help you hunt. Sorry, no spoilers! Discovery is half the fun.
- **Vanilla stays vanilla.** Nothing is removed. Every vanilla mechanic works the same, so what you already know still applies.

## How a run goes

- **Early game:** a fast-paced series of challenges that teach the basics.
- **Mid game:** tougher Keepers, and an introduction to hunting them and the tools it takes.
- **Late game:** all about expansion. Hunts get harder, and enemies grow stronger the farther you stray from world spawn. Failing to prepare is a guaranteed death run. The Frontier doesn't grow in concentric shapes. It expands at random, so reaching a stronghold on the way to The End may mean pushing your Borders out, or maybe not. The only way to know is to keep finding Keepers. Discovering or building magical and mechanical structures may guide your way.

## Good to know

- **Difficulty and modes:** every Minecraft difficulty is supported, and Peaceful is fully playable as a hunt-and-expand game. Frontier Mode is designed for Survival, Creative and Hardcore. Adventure mode is not playable.
- **Scaling:** bosses and mobs scale in health and damage as levels increase, based on the armor a player should have by then and on the distance from world spawn. After level 20, Keepers are randomized.
- **Multiplayer:** multiplayer worlds are supported, and help is probably recommended after a certain number of bosses.
- **Updating:** worlds don't always carry over between versions, so expect to start a new one.

## Requirements

- Minecraft 1.20.1 with Minecraft Forge 47.4.10 or newer 47.x
- Minecraft 1.21.1 with NeoForge 21.1.267 or newer 21.1.x
- Satchel (required), at the same version as Frontier Mode. Use the file that matches your Minecraft version and mod loader.

## Install

Download the zip for your loader from [Releases](https://github.com/amkeyte/FrontierMode/releases). Both jars are inside: put them in your `mods` folder and start a new world.

The mods are also on CurseForge: [Frontier Mode](https://www.curseforge.com/minecraft/mc-mods/frontier-mode) and [Satchel](https://www.curseforge.com/minecraft/mc-mods/satchel). What changed in each version is in the [release notes](CHANGELOG.md).

## Feedback

Feedback is welcome. Report a bug or share an idea in [Issues](https://github.com/amkeyte/FrontierMode/issues), or leave a comment on [CurseForge](https://www.curseforge.com/minecraft/mc-mods/frontier-mode/comments). For a bug, say which mod loader and mod version you're on, and attach your `latest.log`.

## What's next

Frontier Mode is in active development on two paths. First, more features, polish, custom mobs and ongoing maintenance. Second, and the part I'm most excited about, a mod pack for my Satchel ecosystem, built on the mechanics that a progression game loop allows. NetHack players (one of the first roguelikes after Rogue itself) will recognize a lot of it: procedural generation, identification puzzles, fountains and more. There are other ideas down the line.

---

# Satchel

**@ Your Side.**

## One Big Beautiful Bag

Satchel is the library Frontier Mode is built on. It runs your code and keeps your data for each dimension, player or mob, so you don't have to write that plumbing yourself. It works on Forge 1.20.1 and NeoForge 1.21.1, and most of the code you write against it is the same on both.

**Players:** it adds nothing to play on its own. Install it with the mods that need it.

**Mod authors:** Satchel hasn't reached 1.0, so anything in it can change in any release.

## What it does for you

- **One object for each thing you track.** Write a class for "what my mod does in a dimension", and Satchel makes one for each dimension. Its fields belong to that dimension alone.
- **Cleanup.** When the dimension unloads, the player leaves or the mob is gone, so is your object. Nothing carries over into the next world.
- **Client and server.** You say once which side a piece of code runs on, and it never runs on the other.
- **Order.** You decide what runs first in a tick, even between different mods.
- **Saving and syncing.** You say which data should last and which players should see. Satchel writes it to the world and sends it to them.
- **A look inside.** `/satchel trinkets` lists what's running, and `/satchel monitor` shows how much server time each piece takes.

## Documentation

- **Guide:** [What Satchel is](Satchel/guide/README.md), [Setting up](Satchel/guide/setup.md), [Your first module](Satchel/guide/first-module.md) and [How it fits together](Satchel/guide/how-it-fits.md)
- **API:** [Javadoc](https://amkeyte.github.io/FrontierMode/satchel/), covering every class
- **Changes:** [release notes](CHANGELOG.md)
- **Example:** [DSStalker](https://github.com/amkeyte/DSStalker), a small Forge mod built on Satchel 0.3.x

---

## Credits and license

Design, architecture and art by Arryn77, some of the art adapted from Minecraft's own textures. Sounds by Arryn77 and credited creators. Coded using Claude.

FrontierMode and Satchel are released under the [MIT License](LICENSE). Third-party assets keep their own terms, listed per file in [CREDITS.md](CREDITS.md), which also credits the tools and frameworks this project stands on.

*Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.*
