[Satchel guide](README.md) › **Your first module**

# Your first module

You'll build **Night Bell**, a mod that tells everyone when night falls and counts the nights. It takes two small classes, and both files go in `src/main/java/com/example/nightbell/`.

Satchel calls a piece of your mod that registers with it a **module**. Night Bell is a mod with one module.

Set up your project first: [Setting up](setup.md).

## Clear out the starter's example

A new starter project already holds an example mod. Take it out:

1. Delete the Java files under `src/main/java/`.
2. In `gradle.properties`, set `mod_id=nightbell`.

Adding Night Bell to a mod of your own instead? Delete nothing, and put the `Satchel.contributeLevelTrinket` call from step 2 in your main class's constructor.

## 1. Write the Trinket

A **Trinket** is a piece of running code that Satchel creates for you. This one runs every tick, so it implements `Ticking`.

**`NightBell.java`**

```java
package com.example.nightbell;

import com.arryn.satchel.common.jig.guts.ScopeInfo;
import com.arryn.satchel.common.trinket.Ticking;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Tells everyone in one dimension when night falls. */
public final class NightBell implements Ticking {

    private boolean wasNight;
    private int nights;

    @Override
    public void onAttach(ScopeInfo info) {
        wasNight = isNight(info.level());
    }

    @Override
    public void onTickAfter(ScopeInfo info) {
        Level level = info.level();
        boolean night = isNight(level);
        if (night && !wasNight) {
            nights++;
            Component message = Component.literal("Night " + nights + " is falling.");
            for (Player player : level.players()) {
                player.displayClientMessage(message, true);
            }
        }
        wasNight = night;
    }

    @Override
    public String describe() {
        return "nights: " + nights;
    }

    private static boolean isNight(Level level) {
        long time = level.getDayTime() % 24000;
        return time >= 13000 && time < 23000;
    }
}
```

- `onAttach` runs once, when the dimension loads.
- `onTickAfter` runs every tick.
- `info` tells you which dimension this one belongs to. `info.level()` is the dimension itself.
- `describe` is optional. It's the line a debug command shows for this Trinket.

## 2. Register it

Tell Satchel about it in your mod's constructor. This is the same on both loaders, apart from one import.

**`NightBellMod.java`, on Forge 1.20.1**

```java
package com.example.nightbell;

import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.config.JigPolicies.SideApplicability;
import com.arryn.satchel.common.trinket.Order;
import net.minecraftforge.fml.common.Mod;

@Mod(NightBellMod.MOD_ID)
public final class NightBellMod {

    public static final String MOD_ID = "nightbell";

    public NightBellMod() {
        Satchel.contributeLevelTrinket(MOD_ID, SideApplicability.SERVER, Order.NORMAL,
                NightBell.class, () -> new NightBell());
    }
}
```

**On NeoForge 1.21.1,** the file is the same, with this import in place of the Forge one:

```java
import net.neoforged.fml.common.Mod;
```

What the call says, in order:

- `MOD_ID`: whose Trinket this is. Debug commands show it.
- `SideApplicability.SERVER`: run on the server only. The other choices are `CLIENT` and `BOTH`.
- `Order.NORMAL`: when it runs within the tick. Lower numbers run first.
- `NightBell.class`: the Trinket's type, which is also how you look it up later.
- `() -> new NightBell()`: how to make one.

Two things to get right:

- **Register in the constructor.** Once the game is running it's too late, and Satchel throws an error.
- **Write `() -> new NightBell()`, not `NightBell::new`.** The short form makes Java load the class too early. If the class uses client-only code, a dedicated server won't start.

## 3. Try it

Start the game, open a world with cheats on, and run:

```
/time set 12990
```

About half a second later, "Night 1 is falling." appears above your hotbar. Then run:

```
/satchel trinkets
```

It lists every Trinket on the server. Yours is there once for each dimension, with lines like this one:

```
[Trinkets] satchel:level_host | LevelScope[minecraft:overworld]... | NightBell [Ticking] | order 0 | from nightbell | nights: 1
```

The Nether and the End count the same nights, because they follow the Overworld's clock.

## What you didn't have to write

- **A map from dimension to data.** `wasNight` and `nights` are ordinary fields, because each dimension has its own `NightBell`.
- **Cleanup.** When a dimension unloads, its `NightBell` goes too. Leave a world and open another, and the count starts again from zero.
- **A tick listener, or a check for which side you're on.** You said "server" once, when you registered it.

## Reaching it from other code

Say a command of yours wants the count. Add these to `NightBell.java`, inside the class:

```java
    /** The bell of {@code level}, or empty if there isn't one yet. */
    public static Optional<NightBell> of(Level level) {
        return Optional.ofNullable(LevelResolver.resolveScope(level))
                .flatMap(scope -> Satchel.trinket(HostJigs.LEVEL_HOST, scope, NightBell.class));
    }

    public int nights() {
        return nights;
    }
```

They need four more imports at the top of the same file:

```java
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.host.HostJigs;
import com.arryn.satchel.common.jig.level.LevelResolver;
import java.util.Optional;
```

Call `NightBell.of(level)` from server code only. The bell is registered for the server, so asking for it on the client is a mistake, and Satchel throws an error to say so.

## What it can't do yet

The count is lost when the world closes, because **a Trinket is never saved**. Data that has to last goes in a fixture, which is a different piece. [How it fits together](how-it-fits.md) explains the difference.

Next: [How it fits together](how-it-fits.md) · [Javadoc](https://amkeyte.github.io/FrontierMode/satchel/)
