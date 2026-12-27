# 快速接入与软依赖

本页适用于 **Minecraft 1.21.1** · **NeoForge 21.1.100+** · **Java 21** · **PartyLink v1.1.0+**（Mod ID：`rps`）。

## 1. 在 Gradle 中引入 PartyLink

使用 NeoForge 官方的 **ModDevGradle** 时，直接通过 **CurseMaven** 引入已发布到 CurseForge 的 JAR 即可，不需要旧式的 `fg.deobf(...)`。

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
    // 编译期引用 API，避免把 PartyLink 变成硬依赖
    compileOnly "curse.maven:partylink-<PROJECT_ID>:<FILE_ID>"

    // 本地 runClient / runServer 调试时自动加载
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

- **`<PROJECT_ID>`**：在 PartyLink 的 CurseForge 页面右侧 **About Project** 查看。
- **`<FILE_ID>`**：在 **Files** 里点开目标 `1.21.1` 文件，网页链接末尾的数字就是 `File ID`。
- 也可以直接从 [GitHub Releases](https://github.com/pumpkin1zz/PartyLink/releases) 下载 `1.21.1` 的 `rps-<version>.jar` 放进本地 `libs/` 目录引入。

## 2. 声明可选依赖

如果希望玩家不装 PartyLink 时你的模组也能正常运行，在 `META-INF/neoforge.mods.toml` 中把 `type` 写成 `"optional"`：

```toml
[[dependencies.examplemod]]
modId = "rps"
type = "optional"
versionRange = "[1.1.0,)"
ordering = "AFTER"
side = "BOTH"
```

## 3. 软依赖与物理端隔离写法

PartyLink 的扩展分工很简单：**服务端负责传数值，客户端负责决定怎么画**。把联动代码拆成公共端和客户端两个独立类，既能防止没装 PartyLink 时报错，也能避免独立服务端加载客户端 GUI 类而崩溃：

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

- `ExamplePartyCompat`：只引用 `com.pumpkin1zz.partylink.api.*`（不碰 `api.client`），负责注册资源条、徽章、头像提供者、附属单位以及服务端事件监听。
- `ExamplePartyClientCompat`：只在物理客户端执行，负责调用 `PartyClientApi` 注册自定义渲染器。
