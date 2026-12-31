[Satchel guide](README.md) › **Setting up**

# Setting up

Start with a mod project that already runs. If you don't have one, make one from your loader's starter template:

- [Forge 1.20.1](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.1.html) (download the MDK), using Java 17
- [NeoForge 1.21.1](https://neoforged.net/mod-generator/), using Java 21

The examples use the mod id `nightbell`. Put your own in its place.

## 1. Get Satchel

Download Satchel 0.4.0 for your loader from [CurseForge](https://www.curseforge.com/minecraft/mc-mods/satchel). It's also in the zip files on the [releases page](https://github.com/amkeyte/FrontierMode/releases).

Make a folder called `libs` in your project, beside `build.gradle`, and put the jar in it.

## 2. Add it to your build

### Forge 1.20.1

ForgeGradle is Forge's build plugin, and versions 6 and 7 are set up differently. To see which you have, find this line at the top of `build.gradle`. This one is version 6:

```groovy
id 'net.minecraftforge.gradle' version '[6.0,6.2)'
```

**ForgeGradle 6**

Rename the jar from `Satchel-0.4.0-forge-1.20.1.jar` to `Satchel-0.4.0.jar`. ForgeGradle can't read the longer name.

Then add this to `build.gradle`:

```groovy
repositories {
    flatDir { dir 'libs' }
}

dependencies {
    implementation fg.deobf('local:Satchel:0.4.0')
}
```

Find the `minecraft` block in the same file, and add the two `property` lines to its `configureEach`:

```groovy
minecraft {
    runs {
        configureEach {
            property 'mixin.env.remapRefMap', 'true'
            property 'mixin.env.refMapRemappingFile', "${projectDir}/build/createSrgToMcp/output.srg"
        }
    }
}
```

Satchel changes a few of Minecraft's own methods. Without these two lines it can't find them when you start the game from your project.

If you use IntelliJ, run the `genIntellijRuns` Gradle task again afterwards.

**ForgeGradle 7**

TBD.

### NeoForge 1.21.1

Keep the jar's name as it is, and add this to `build.gradle`:

```groovy
dependencies {
    implementation files('libs/Satchel-0.4.0-neoforge-1.21.1.jar')
}
```

## 3. Say that your mod needs it

This makes the loader check for Satchel, and load it before your mod.

**Forge 1.20.1,** in `src/main/resources/META-INF/mods.toml`:

```toml
[[dependencies.nightbell]]
modId="satchel_ecosystem"
mandatory=true
versionRange="[0.4.0,0.5.0-alpha)"
ordering="AFTER"
side="BOTH"
```

**NeoForge 1.21.1,** in `src/main/templates/META-INF/neoforge.mods.toml`:

```toml
[[dependencies.nightbell]]
modId="satchel_ecosystem"
type="required"
versionRange="[0.4.0,0.5.0-alpha)"
ordering="AFTER"
side="BOTH"
```

- Satchel's mod id is `satchel_ecosystem`, not `satchel`.
- The version range accepts any 0.4 release and refuses 0.5 and later. Change it to suit your mod.

## 4. Check that it works

Start the game from your project and open the Mods list. Satchel should be there beside your mod.

Then open a world with cheats on and run:

```
/satchel trinkets
```

Any answer that starts with `[Trinkets]` means Satchel is running.

## When you release your mod

Your players need Satchel too. On CurseForge, add it to your project as a required dependency, so launchers install it along with your mod.

Next: [Your first module](first-module.md)
