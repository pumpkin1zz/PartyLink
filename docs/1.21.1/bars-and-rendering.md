# 资源条、渲染、徽章与头像

PartyLink 没有扩展资源条的数量限制，而且把每个资源条的画法都拆成了独立渲染器。服务端只要上报数值，客户端既可以直接用默认纯色条、原版风格图标排，也可以完全自己画，甚至替换掉内置血条或护甲条的外观。

![锚点自定义资源条与附属单位效果](/images/hud-anchored-and-units.png)

## 1. 服务端注册自定义资源条

### 位置注册方法

| 方法 | 作用 |
| --- | --- |
| `PartyApi.registerResourceAbove(anchor, provider)` | 插到指定资源条的**上方** |
| `PartyApi.registerResourceBelow(anchor, provider)` | 插到指定资源条的**下方** |
| `PartyApi.registerResourceProvider(provider)` | 追加到内置资源条的**最下面** |

内置锚点常量位于 `PartyBarIds`（类型为 `ResourceLocation`）：
- `PartyBarIds.HEALTH`（`rps:health`）
- `PartyBarIds.SHIELD`（`rps:shield`）
- `PartyBarIds.HUNGER`（`rps:hunger`）
- `PartyBarIds.ARMOR`（`rps:armor`）

### 示例：在血条下方加一条蓝条

```java
import com.pumpkin1zz.partylink.api.PartyApi;
import com.pumpkin1zz.partylink.api.telemetry.MemberResourceProvider;
import com.pumpkin1zz.partylink.api.telemetry.PartyBarIds;
import com.pumpkin1zz.partylink.api.telemetry.ResourceBarData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

public final class ManaBarProvider implements MemberResourceProvider {
    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath("examplemod", "mana");

    @Override
    public ResourceLocation id() {
        return ID;
    }

    @Override
    public int displayOrder() {
        // 挂在同一锚点同一侧的多条资源按 displayOrder 从小到大排
        return 0;
    }

    @Override
    public @Nullable ResourceBarData sample(ServerPlayer player) {
        float maxMana = getMaxMana(player);
        if (maxMana <= 0) {
            return null; // 返回 null 时直接跳过，不占行高
        }
        float mana = getMana(player);
        // colorRgb 为 24 位 RGB，客户端没注册专用渲染器时用这个颜色画纯色条
        return new ResourceBarData(ID, mana, maxMana, 0x3b82f6, displayOrder());
    }

    public static void register() {
        PartyApi.registerResourceBelow(PartyBarIds.HEALTH, new ManaBarProvider());
    }
}
```

如果 `max <= 0`、`current < 0` 或数值出现 `NaN`/`Infinity`，PartyLink 会自动忽略这条数据，不会占高度也不会报错。

## 2. 客户端自定义渲染（`PartyClientApi`）

以下注册仅在**物理客户端**执行。如果什么都不注册，PartyLink 默认用 `ResourceBarRenderer.solid()`（宽 56px、高 4px 的纯色条）渲染。

### 方式一：原版风格图标排（`iconStrip`）

像原版生命值、饥饿值那样用「空 / 半 / 满」三张 `9×9` GUI 精灵拼成一排：

```java
import com.pumpkin1zz.partylink.api.client.PartyClientApi;
import com.pumpkin1zz.partylink.api.client.ResourceBarRenderer;
import net.minecraft.resources.ResourceLocation;

public final class ExamplePartyClientCompat {
    public static void registerClient() {
        ResourceLocation empty = ResourceLocation.fromNamespaceAndPath("examplemod", "hud/mana_empty");
        ResourceLocation half = ResourceLocation.fromNamespaceAndPath("examplemod", "hud/mana_half");
        ResourceLocation full = ResourceLocation.fromNamespaceAndPath("examplemod", "hud/mana_full");

        // 默认 10 格（共 20 个半格点），第 4 个参数可自定义总格数
        PartyClientApi.registerResourceRenderer(
                ManaBarProvider.ID,
                ResourceBarRenderer.iconStrip(empty, half, full, 10)
        );
    }
}
```

精灵贴图按 Minecraft 原版路径放在 `assets/examplemod/textures/gui/sprites/hud/mana_empty.png`。

### 方式二：完全自绘渲染器

实现 `ResourceBarRenderer` 的 `measure`（回报宽高）和 `render`（绘制内容），1.21.1 传入 `GuiGraphics`：

```java
import com.pumpkin1zz.partylink.api.client.BarSize;
import com.pumpkin1zz.partylink.api.client.ResourceBarRenderer;
import com.pumpkin1zz.partylink.api.client.ResourceBarView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

public final class CustomManaRenderer implements ResourceBarRenderer {
    @Override
    public BarSize measure(ResourceBarView bar) {
        return new BarSize(64, 8);
    }

    @Override
    public void render(GuiGraphics graphics, ResourceBarView bar, int x, int y) {
        float ratio = Math.clamp(bar.current() / bar.max(), 0f, 1f);
        graphics.fill(x, y, x + 64, y + 6, 0xcc0b1017);
        graphics.fill(x, y, x + Math.round(64 * ratio), y + 6, 0xff000000 | bar.colorRgb());

        String text = Math.round(bar.current()) + "/" + Math.round(bar.max());
        graphics.drawString(Minecraft.getInstance().font, text, x + 2, y - 1, 0xffffffff, true);
    }
}
```

### 方式三：覆写内置条样式

对内置 ID（例如 `PartyBarIds.ARMOR`、`PartyBarIds.HEALTH`）注册渲染器即可直接覆盖默认外观：

```java
PartyClientApi.registerResourceRenderer(PartyBarIds.ARMOR, ResourceBarRenderer.solid());
```

![自定义头像渲染与覆写内置护甲条](/images/hud-custom-portrait-and-override.png)

## 3. 排序规则与整合包覆写

同一成员的资源条从上到下按 3 层优先级决定顺序：
1. **锚点关系**：`registerResourceAbove` / `registerResourceBelow`（可以链式锚定到别的扩展条 ID）。
2. **同侧序号**：同一锚点同一侧按 `displayOrder()` 升序排列。
3. **客户端配置覆写（最高优先级）**：玩家或整合包作者在 `config/rps-client.toml` 中填写 `resourceBarOrder` 即可直接调序，列表里没写到的条保持原顺序跟在后面：

```toml
resourceBarOrder = ["examplemod:mana", "rps:health", "rps:shield", "rps:hunger", "rps:armor"]
```

## 4. 职业徽章与自定义头像

### 职业徽章（`MemberBadgeProvider`）

服务端按 `priority()` **从高到低**询问，第一个返回非空精灵 ID 的生效；全为 `null` 时不占宽度。

```java
import com.pumpkin1zz.partylink.api.PartyApi;
import com.pumpkin1zz.partylink.api.telemetry.MemberBadgeProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

PartyApi.registerBadgeProvider(new MemberBadgeProvider() {
    @Override
    public int priority() {
        return 100;
    }

    @Override
    public @Nullable ResourceLocation resolveBadgeSprite(ServerPlayer player) {
        return ResourceLocation.fromNamespaceAndPath("examplemod", "hud/role_healer");
    }
});
```

### 自定义头像（`MemberPortraitProvider` + `MemberPortraitRenderer`）

服务端按 `priority()` 降序解析头像 ID；客户端如果为这个 ID 注册了 `MemberPortraitRenderer` 就走自定义绘制，**没注册则直接当作 GUI 精灵画出来**。

```java
// 服务端：决定这个玩家使用哪个头像 ID
PartyApi.registerPortraitProvider(new MemberPortraitProvider() {
    @Override
    public int priority() {
        return 100;
    }

    @Override
    public @Nullable ResourceLocation resolvePortrait(ServerPlayer player) {
        return ResourceLocation.fromNamespaceAndPath("examplemod", "portrait/mage");
    }
});
```

```java
// 客户端（可选）：接管该头像 ID 的绘制逻辑
PartyClientApi.registerPortraitRenderer(
        ResourceLocation.fromNamespaceAndPath("examplemod", "portrait/mage"),
        (graphics, context, x, y, size) -> {
            int color = context.alive() ? 0xffa855f7 : 0xff6b7280;
            graphics.fill(x, y, x + size, y + size, color);
        }
);
```
