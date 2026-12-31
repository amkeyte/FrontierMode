[Satchel guide](README.md) › **How it fits together**

# How it fits together

Satchel has a handful of pieces. In [Your first module](first-module.md) you used one, the Trinket. This page shows where it sits among the others.

```mermaid
flowchart TD
    mod["Your mod"] -->|registers| jig["Jig<br/>what you track, and what each one gets"]
    jig -->|one for each dimension, player or mob| scope["Scope<br/>one tracked thing"]
    scope --> trinket["Trinkets<br/>running code, never saved"]
    scope --> bundle["Bundles<br/>groups of data"]
    bundle --> fixture["Fixtures<br/>the data itself"]
    game["Something happens in the game"] --> event["Module event"]
    event --> scope
```

## The pieces

**Scope.** One thing being tracked: one dimension, one player or one mob. Your code sees it as a `ScopeInfo`, the `info` in every method of `NightBell`.

**Trinket.** Your running code for one scope, along with any fields it needs while it runs. It's never saved.

**Fixture.** Your data for one scope, when that data has to outlast the game session or reach the players' screens.

**Bundle.** A group of fixtures that are saved and sent in the same way.

**Jig.** Your registration. It says what kind of thing you track, and which Trinkets and bundles each one gets. Night Bell didn't write one, because Satchel has its own for dimensions and for players, and `contributeLevelTrinket` adds to that. You write your own jig when you have data to save, or when you track mobs.

**Module event.** Your own event class, made from one of the loader's. Your code listens for "a mob died in this dimension" without depending on Forge or NeoForge.

## Which one do I need?

| You want to | Use |
|---|---|
| Run code every tick in each dimension | A Trinket, with `Satchel.contributeLevelTrinket` |
| Run code every tick for each player | A Trinket, with `Satchel.contributePlayerTrinket` |
| Remember something until the world closes | A field in a Trinket |
| Remember something for good | A fixture |
| Show the player something only the server knows | A fixture that is synced |
| Follow one particular mob | A mob jig |
| React when something happens | A module event |

## How long a scope lasts

| Scope | Starts | Ends |
|---|---|---|
| Dimension | The dimension loads | The dimension unloads, usually when the world closes |
| Player | The player joins | The player leaves |
| Mob | A mob on your list is loaded | It dies, unloads or changes dimension |

`onAttach` runs at the start and `onDetach` at the end.

**A player's scope survives death and changing dimension,** but Minecraft makes a new `Player` object when they respawn. Don't keep a `Player` in a field. Ask for it each time.

**A mob that comes back gets a new scope,** with new Trinkets. It stays on your list until you take it off or the world closes.

## What happens in a tick

1. Every Trinket's `onTickBefore` runs.
2. Satchel does its own work: fixtures tick, and data is saved and sent.
3. Every Trinket's `onTickAfter` runs. Most code belongs here.

In steps 1 and 3, the Trinket with the lowest order number goes first, whichever mod it came from. `Order.EARLY`, `Order.NORMAL` and `Order.LATE` are -1000, 0 and 1000, and you can use any number in between.

## Client and server

Satchel runs separately on the server and on each client. In single-player both are in the same game at once, and they still share nothing. A Trinket registered for `BOTH` is two objects, one on each side.

- **Data goes one way.** The server sends synced fixtures to clients. Clients don't send anything back through Satchel.
- **Lookups can come back empty.** Just after a player joins, their game is still waiting to hear which world it's in. That's why `Satchel.trinket` returns an `Optional`.
- **Stay on the game's own threads.** Don't call Satchel from a thread you started yourself.

## Seeing it run

- `/satchel trinkets` lists every Trinket on the server, with its scope, order and owner.
- `/satchel monitor` shows what the server spent its time on, item by item.

Both need cheats, or operator rights on a server.

For a complete mod to read, see [DSStalker](https://github.com/amkeyte/DSStalker). It has a Trinket for the Overworld and a jig for its mob.
