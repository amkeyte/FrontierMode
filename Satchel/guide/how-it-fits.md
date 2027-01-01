[Satchel guide](README.md) › **How it fits together**

# How it fits together

Satchel has a handful of pieces. In [Your first module](first-module.md) you used one, the Trinket. This page shows where it sits among the others.

The guide only shows code for Trinkets. For the other pieces, each name below links to its Javadoc page.

```mermaid
flowchart TD
    mod["Your mod"] -->|registers| jig["Jig<br/>what you track, and what each one gets"]
    jig -->|one for each dimension, player or mob| scope["Scope<br/>one tracked thing"]
    scope --> bundle["Bundles<br/>groups of data"]
    bundle --> fixture["Fixtures<br/>the data itself"]
    scope --> trinket["Trinkets<br/>running code, never saved"]
    game["Something happens in the game"] --> event["Module event"]
    event --> scope
```

## The pieces

**[Scope](https://amkeyte.github.io/FrontierMode/satchel/com/arryn/satchel/common/jig/guts/ScopeInfo.html).** One thing being tracked: one dimension, one player or one mob. Your code sees it as a `ScopeInfo`, the `info` in every method of `NightBell`.

**[Trinket](https://amkeyte.github.io/FrontierMode/satchel/com/arryn/satchel/common/trinket/Trinket.html).** Your running code for one scope, along with any fields it needs while it runs. It's never saved.

**[Fixture](https://amkeyte.github.io/FrontierMode/satchel/com/arryn/satchel/common/fixture/SatchelFixture.html).** Your data for one scope, when that data has to outlast the game session or reach the players' screens.

**[Bundle](https://amkeyte.github.io/FrontierMode/satchel/com/arryn/satchel/common/bundle/SatchelBundle.html).** A group of fixtures that are saved and sent in the same way.

**[Jig](https://amkeyte.github.io/FrontierMode/satchel/com/arryn/satchel/common/jig/config/JigConfig.html).** Your registration. It says what kind of thing you track, and which Trinkets and bundles each one gets. Night Bell didn't write one, because Satchel has its own for dimensions and for players, and `contributeLevelTrinket` adds to that. You write your own jig when you have data to save, or when you track mobs. A mob jig tracks only the mobs on its list: `interest` puts one on by its UUID, and `lostInterest` takes it off.

**[Module event](https://amkeyte.github.io/FrontierMode/satchel/com/arryn/satchel/common/ingress/ModuleEvent.html).** Your own event class for something that happens in the game, such as a mob dying. A small piece written for each loader builds it from Forge's or NeoForge's event. The rest of your mod listens for yours, so it depends on neither.

## Which one do I need?

| You want to | Use |
|---|---|
| Run code every tick in each dimension | A level Trinket |
| Run code every tick for each player | A player Trinket |
| Remember something until the world closes | A field in a Trinket |
| Remember something for good | A fixture |
| Show the player something only the server knows | A synced fixture |
| Follow one particular mob | A mob jig |
| React when something happens | A module event |

Register the first two with `Satchel.contributeLevelTrinket` and `Satchel.contributePlayerTrinket`.

## How long a scope lasts

| Scope | Starts | Ends |
|---|---|---|
| Dimension | The dimension loads | The dimension unloads, usually when the world closes |
| Player | The player joins | The player leaves |
| Mob | A mob on your list is loaded | It dies, unloads or changes dimension |

`onAttach` runs at the start and `onDetach` at the end.

**A player's scope survives death and changing dimension,** but Minecraft makes a new `Player` object when they respawn. Don't keep a `Player` in a field. In a player Trinket, ask for it each time:

```java
PlayerScope scope = info.scopeAs();
Player player = scope.player();
```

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

For a complete mod to read, see [DSStalker](https://github.com/amkeyte/DSStalker), which is built for Satchel 0.3.x. It has a Trinket for the Overworld and a jig for its mob.

Back to [What Satchel is](README.md) · [Javadoc](https://amkeyte.github.io/FrontierMode/satchel/)
