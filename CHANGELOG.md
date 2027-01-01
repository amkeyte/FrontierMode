# Changelog

Release notes for FrontierMode and Satchel, newest first. The FrontierMode notes are kept deliberately general: the mode is meant
to be learned by playing it, so they say what changed without spelling out what to look for.

Satchel keeps version parity with FrontierMode. When Satchel has nothing else to report, its entry is just the version
update. From 0.2.0 Satchel's entries say specifically what changed, since there is nothing in them to spoil. Earlier versions are not recorded here.

Worlds are not guaranteed to carry over between versions. If an update misbehaves in an old world, start a new one.

---

## FrontierMode
### 0.4.0 Keeper Ruins
**Satchel 0.4.0**
- Requires Satchel 0.4.0. Update both.
- Start a new world.

**New**
- Keepers stand on old ruins.
- A Keeper's arrival has a moment of its own.
- The Wilds have more to hear.

**Gameplay**
- The tools of the hunt have been reworked.
- A new Keeper takes its place much sooner on a large Frontier.
- Balance adjustments.

**Fixes**
- The server no longer freezes when a new Keeper is placed on a large Frontier.
- Feral mobs no longer flash in and out by the dozen.
- Fixes for Keepers that went missing, doubled up or healed too fast.
- A Keeper's health bar goes away when it kills you.
- Forge: the enchanting table no longer lists an enchantment more than once.

**Server admins**
- The tunables file moved to `config/satchel-tunables/frontiermode.csv`. Edits in the old file aren't carried over.
- Land inside a new Border is no longer generated ahead of time, so worlds take less disk.
- Admin command fixes.

**Known issues**
- A Keeper that keeps dying to something other than you can stop coming back. Operators can bring it back with `/boss mob spawn`.
- Now and then a new world starts in a poor spot. If yours does, start another.

### 0.3.2 Smoother Borders
**Satchel 0.3.2**
- Requires Satchel 0.3.2. Update both.

**New**
- The Wilds can be heard.
- A Keeper's fall has a moment of its own.
- Death messages say more about what killed you, and what killed your pets.

**Gameplay**
- A new look for the Keeper's particles.
- A Sentinel's trail is easier to follow.
- Bigger mobs shoot bigger arrows.
- Some rare Keepers are now as rare as intended.

**Fixes**
- Building the land for a new Border no longer freezes or stops a server.
- Keepers on a large Frontier stand on the ground, not in it or in the air.
- A Keeper's hitbox is right after a world is reopened.
- FrontierMode's recipes show in the recipe book.
- A Keeper near the edge of its Border no longer dies over and over or loses its drops.
- Server admins: `BorderRules:pregenChunksPerBatch` and `BorderRules:pregenThrottleIntervalTicks` are gone. Satchel's land builder does that work now.

### 0.3.1 Wilds Tools and Advancements
**Satchel 0.3.1**
- Requires Satchel 0.3.1. Update both.

**New**
- FrontierMode has its own advancement tab. Not everything in it shows at first.
- New items to find and craft.
- Peaceful worlds can now progress. Keepers stay in the world on Peaceful and won't attack, and there's a way to beat them without a fight.

**Gameplay**
- Keepers, their Sentinels and Feral mobs now respond to armor on every hit, and only to the armor of the player who landed it.
- Keeper armor balance adjustments.
- The Diorite Striker's sparks have a new meaning, and it works in more places.
- Edge Stones have a new recipe.
- Keeper reward adjustments.
- Beds are dangerous in the Wilds.
- New Borders always join up with the last one.

**Fixes**
- Feral mobs no longer crowd out other hostile mobs near the edge of the Wilds.
- Monster spawners in the Wilds work while you're near them.
- Feral mobs no longer flicker in and out on Peaceful.
- Admin tool additions.

**Known issues**
- FrontierMode's recipes don't show in the recipe book yet.
- Some Keepers may appear underground or in the air once the Frontier is large.
- Some Keepers may have the wrong hitbox after a world is reopened.
- Server admins: raising `BorderRules:pregenChunksPerBatch` well above its default of 8 can stall and stop a dedicated server.

### 0.3.0 NeoForge 1.21.1 Port Complete
**Satchel 0.3.0**
- Requires Satchel 0.3.0.
- Restructured the code to follow Satchel's API changes.
- Breaking release: FrontierMode 0.2.x does not load with Satchel 0.3.0. Update both.

**Repo restructure**
- Moved mod code to a shared folder to be consumed by supported modloader versions.
- Modloader-specific code moved to new build folders, one per release flavor.
- Build chain supports new repo structure.
- Moved client-only and server-only Minecraft code out of common code on both modloaders.

**Platforms**
- Added support for Minecraft 1.21.1 on NeoForge. Minecraft 1.20.1 on Forge is still supported. Download the files that match your version.

**Gameplay**
- A few things play a little differently on 1.21.1, because the game itself changed.


### 0.2.1 Progression Curve 
**Satchel 0.2.1 Refactoring**
- Bug fixes.

**Gameplay**
- Boss adjustments.
- Low level keepers now scale up in relation to player's armor points.
- Spawn area balance adjustments.
- Admin command cleanup.
- Prep for Difficulty Peaceful/Easy/Hard/Hardcore adjustments.
- Spawn location rules overhaul.



### 0.2.0 Structural Update
**Refactor for Satchel 0.2.0 and support for upcoming mod loader and Minecraft porting.**
- Trinket support all modules
- Formalized Module events
- Transferred various sync onto MobData and StackData
- Improved Mob Interest handling
- Implemented improved client/server protections
- Hardened against silent errors

**Gameplay adjustments**
- Feral mobs now scale with your progress rather than with how far you travel.
- Spawn balance adjustments.
- Keeper fixes, and the defeat announcement now names the Keeper's level.
- Fixed the Frontier edge reading as inside for a thin strip just outside a Border.
- Admin tool fixes.

Worlds from earlier versions will crash when loaded; start a new world.

### 0.1.5

- Reward tuning.
- Balance data cleanup.

### 0.1.4

- Discovery structure adjustments.
- Further reward adjustments.
- Allies and wildlife tuning.
- Worlds from earlier versions may not work; start a new one.

### 0.1.3

- Fixed two single-player crashes.
- Feral mobs now also appear underground.
- The Diorite Striker's sparks got a visual update.
- Command and tooltip readability improvements.
- Reward adjustments.
- Small audio touches.

### 0.1.2

- Crash fixes.
- Nether mobs now scale with your progress.
- New item: Edge Stone. It pops when it crosses the Frontier line.
- Keepers no longer convert, for example a Zombie turning into a Drowned in water.
- Sentinels no longer stand idle at spawn.
- Defeating a Keeper now announces it, and a new Keeper announces itself when it's placed.
- Smaller fixes and balance tweaks.

---

## Satchel

### 0.4.0
Nothing was removed, but mods built for 0.3.x need updating for 0.4.0.

*Changed*
- Each mod has its own tunables now. A mod with a `Tunable` registers from its constructor with `TunableManager.registerMod(MOD_ID, MyMod.class)`, using a class in its root package. Without this, it fails.
- The live file moved to `config/satchel-tunables/<modid>.csv`. The old one isn't read.

*Added*
- A mod can ship tuned values as `satchel-tunables/<modid>.csv` in its resources.
- API documentation: https://amkeyte.github.io/FrontierMode/

### 0.3.2
Nothing was removed. Mods built for 0.3.1 still load.

*Added*
- `Satchel.requestLand(level, chunks)` builds a list of chunks ahead of players without making the server wait for any of them. It skips chunks already built, takes turns between requests, and goes as fast as the server has time for. The `LandRequest` it returns gives its state, how many chunks are done, an estimate, and pause, resume and cancel. A `LandProgress` event on the server's bus says when a request moves on. Nothing is saved across a restart, so ask again for whatever wasn't finished.
- `LandRules:maxOnOrder`, a Tunable for how many chunks the land builder has on order at once. The default is 8.
- The monitor, an always-on record of what uses server time. `/satchel monitor` shows the last minute, `/satchel monitor all` writes every item to the log, and a slow tick writes a line to the debug log. `monitorEnabled` in Satchel's config turns it off.
- `Measure` gives one part of a mod's work its own line in the monitor's report. It's optional: without it, that time counts under the Trinket or event that ran the work.

### 0.3.1
Nothing was removed. Mods built for 0.3.0 still load.

*Added*
- `MobDespawnCheck`, an event posted when the game decides whether a mob despawns. Call `keep()` to keep the mob, on Peaceful too. It comes for every mob on every tick, so keep your handler light.

*Changed*
- A client gets a synced bundle as soon as the server sends it. Your client code no longer has to ask for it first. A jig's coupler can still hold one back through its create hooks.

*Building on Forge 1.20.1*
- Satchel now ships a mixin. Your dev runs need `mixin.env.remapRefMap` and `mixin.env.refMapRemappingFile` set.

### 0.3.0
Support added for NeoForge 1.21.1

**Repo restructure**
- Moved shared Satchel code to its own folder to be consumed by supported modloader versions.
- Modloader-specific code moved to new build folders, one per release flavor.
- Build chain supports new repo structure.
- Moved client-only and server-only Minecraft code out of common code on both modloaders.

**API changes**
Mods built for 0.2.x need updating and will not load with 0.3.0.

*Removed*
- The old signals: `SatchelSignal` and its wrappers, including `MobDied` and `MobRemoved`. Use module events.
- The Mob Interest registry, with `MobGainedInterest` and `MobLostInterest`.
- The `ScopeEvent.Tick` post. Use the Trinket tick.
- `Satchel.isDevelopment()`.

*Changed*
- Satchel has its own `LogicalSide` in place of the loader's.
- `Satchel.mobJig` returns your jig's own type.

*Added*
- On `Satchel`: `levelJig`, `playerJig`, `post`, `entity` and `player`.
- For modules that run on both loaders:
  - A module event can be an interface (`ModuleEvent`).
  - `Ids.id` builds an id, and `Ids.parse` reads one from text.
  - `StackData` reads and writes enchantments by id.
  - `SatchelEnvironment` answers what you'd otherwise ask the loader: dedicated server, config folder, a mod's shipped files, and which server run this is.

*Deprecated*
- `Satchel.require()`, `foundation()` and `peekFoundation()`. They still work.

### 0.2.1
- Bug fixes

### 0.2.0

- Module events: per-side ingress, post and subscribe, scoped by context key with priority, receive-cancelled and a depth guard; proven end to end with a health probe.
- Trinkets: the `DynamicTrinket` host, `ScopeInfo.getOrCreate` at attach, host jigs with a contribution API (side and order, lazy), and a global Trinket tick.
- `ScopeInfo` is now a public interface with a `jigKey()` delegate, and `jigInfo()` is removed (breaking). Scope lookup by UUID.
- Jigs: registered through the booter with side-keyed factories, a deterministic walk, `reset()` on every jig, and deferred readiness.
- Mobs: interest as a scope with a cap and sweep, instant teardown with `LeaveReason` and a leak check, a scope only for a joined mob, and `MobData.has`.
- Sides: `Satchel.isClient()` beside `isServer()`; the `LogicalSide` members are deprecated; `@PlatformBound` with a JUnit scan, and a second scan rule (platform imports must be listed, marked or on a Satchel type) with a shrink-only baseline; pre-level Forge events.
- Failure policy: programming errors crash; rescue is deferred.
- Health and sync: pilot probes, cleared statics, a client WARN for a stuck bundle, a client sweep for an unclaimed parcel, the `MobRemoved` WARN lowered, `ParcelInbox` cleared at logout, and the stop-time save limited to level scopes.
- Balance data re-synced. Version updated to match FrontierMode.

### 0.1.5

- Balance data cleanup. Version updated to match FrontierMode.

### 0.1.4

- Minor internal cleanup. Version updated to match FrontierMode.
