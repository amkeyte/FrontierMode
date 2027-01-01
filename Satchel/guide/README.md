# What Satchel is

Satchel is a library for Minecraft mods. It runs your code and keeps your data for each dimension, player or mob, so you don't have to write that plumbing yourself.

It works on **Forge 1.20.1** and **NeoForge 1.21.1**. Most of the code you write against it is the same on both.

## What it does for you

- **One object for each thing you track.** Write a class for "what my mod does in a dimension", and Satchel makes one for each dimension. Its fields belong to that dimension alone.
- **Cleanup.** When the dimension unloads, the player leaves or the mob is gone, so is your object. Nothing carries over into the next world.
- **Client and server.** You say once which side a piece of code runs on, and it never runs on the other.
- **Order.** You decide what runs first in a tick, even between different mods.
- **Saving and syncing.** You say which data should last and which players should see. Satchel writes it to the world and sends it to them.
- **A look inside.** `/satchel trinkets` lists what's running, and `/satchel monitor` shows how much server time each piece takes.

## When you don't need it

- **Your mod only adds items, blocks or recipes.** There's nothing to keep track of.
- **You save one small thing.** Minecraft's own `SavedData` is less to learn.
- **You need Fabric or another Minecraft version.** Satchel only runs on the two above.
- **You don't want a second download.** Satchel is a mod of its own. The server needs it, and so does every player.

## Before you build on it

Satchel hasn't reached 1.0. Anything in it can change in any release, including what this guide shows you. Read the [release notes](https://github.com/amkeyte/FrontierMode/blob/master/CHANGELOG.md) before you update. [Setting up](setup.md) shows how to choose which versions of Satchel your mod accepts.

## The guide

1. **What Satchel is:** this page.
2. **[Setting up](setup.md):** add Satchel to your project.
3. **[Your first module](first-module.md):** build a small mod that runs every tick.
4. **[How it fits together](how-it-fits.md):** the pieces, what they're called, and which one you need.

## Links

- [Satchel on CurseForge](https://www.curseforge.com/minecraft/mc-mods/satchel)
- [Javadoc](https://amkeyte.github.io/FrontierMode/satchel/), covering every class
- [Source code](https://github.com/amkeyte/FrontierMode/tree/master/Satchel), under the MIT license
- [DSStalker](https://github.com/amkeyte/DSStalker), a small Forge mod built on Satchel 0.3.x
