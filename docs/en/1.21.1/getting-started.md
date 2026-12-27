# Getting Started

This section targets **Minecraft 1.21.1** · **NeoForge 21.1.100+** · **Java 21** · **PartyLink v1.1.0+** (Mod ID: `rps`).

## 1. Add PartyLink in Gradle

With NeoForge's **ModDevGradle**, you can pull PartyLink directly from **CurseMaven** without `fg.deobf(...)`.

::: code-group

```groovy [build.gradle]
repositories {
    maven {
        url = "https://cursemaven.com"
        content {
            includeGroup "curse.maven"
        }
    }
}

dependencies {
    // Compile against PartyLink without making it a hard runtime dependency
    compileOnly "curse.maven:partylink-<PROJECT_ID>:<FILE_ID>"

    // Load PartyLink automatically during local runClient / runServer testing
    runtimeOnly "curse.maven:partylink-<PROJECT_ID>:<FILE_ID>"
}
```

```kotlin [build.gradle.kts]
repositories {
    exclusiveContent {
        forRepository {
            maven(url = "https://cursemaven.com")
        }
        filter {
            includeGroup("curse.maven")
        }
    }
}

dependencies {
    compileOnly("curse.maven:partylink-<PROJECT_ID>:<FILE_ID>")
    runtimeOnly("curse.maven:partylink-<PROJECT_ID>:<FILE_ID>")
}
```

:::

- **`<PROJECT_ID>`**: Listed under **About Project** on PartyLink's CurseForge page.
- **`<FILE_ID>`**: Open the target `1.21.1` release under **Files**; the number at the end of the URL is the File ID.
- Alternatively, download the `1.21.1` `rps-<version>.jar` from [GitHub Releases](https://github.com/pumpkin1zz/PartyLink/releases) and reference it via a local `libs/` folder.

## 2. Declare an Optional Dependency

To keep PartyLink optional in `META-INF/neoforge.mods.toml`:

```toml
[[dependencies.examplemod]]
modId = "rps"
type = "optional"
versionRange = "[1.1.0,)"
ordering = "AFTER"
side = "BOTH"
```

## 3. Safe Soft-Dependency & Dist Isolation

The split is straightforward: **the server supplies the numbers, and the client decides how to draw them**. Keep your integration behind `ModList.get().isLoaded("rps")` and separate common vs. client classes so dedicated servers never load client GUI classes:

```java
package com.example.examplemod;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

@Mod("examplemod")
public final class ExampleMod {
    public ExampleMod(IEventBus modBus) {
        modBus.addListener(this::onCommonSetup);
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        if (ModList.get().isLoaded("rps")) {
            ExamplePartyCompat.registerCommon();
        }
    }

    @Mod(value = "examplemod", dist = Dist.CLIENT)
    public static final class Client {
        public Client(IEventBus modBus) {
            modBus.addListener(this::onClientSetup);
        }

        private void onClientSetup(FMLClientSetupEvent event) {
            if (ModList.get().isLoaded("rps")) {
                ExamplePartyClientCompat.registerClient();
            }
        }
    }
}
```

- `ExamplePartyCompat` only imports `com.pumpkin1zz.partylink.api.*` (never `api.client`) and registers providers and server event listeners.
- `ExamplePartyClientCompat` only runs on the physical client and registers custom renderers through `PartyClientApi`.
