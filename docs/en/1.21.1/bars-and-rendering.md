# Resource Bars, Rendering, Badges & Portraits

PartyLink supports unlimited custom resource bars and delegates every bar's drawing to a standalone renderer. Register the data provider on the server, and optionally register a custom renderer on the client — or leave it unregistered to fall back to a solid bar.

![Anchored custom bar and sub-units](/images/hud-anchored-and-units.png)

## 1. Registering Custom Resource Bars on the Server

### Placement Methods

| Method | Placement |
| --- | --- |
| `PartyApi.registerResourceAbove(anchor, provider)` | Directly **above** the anchor bar |
| `PartyApi.registerResourceBelow(anchor, provider)` | Directly **below** the anchor bar |
| `PartyApi.registerResourceProvider(provider)` | Appended at the **bottom** after built-in bars |

Built-in anchor IDs in `PartyBarIds` (`ResourceLocation`):
- `PartyBarIds.HEALTH` (`rps:health`)
- `PartyBarIds.SHIELD` (`rps:shield`)
- `PartyBarIds.HUNGER` (`rps:hunger`)
- `PartyBarIds.ARMOR` (`rps:armor`)

### Example: Mana Bar Below Health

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
        // Bars attached to the same anchor side sort ascending by displayOrder
        return 0;
    }

    @Override
    public @Nullable ResourceBarData sample(ServerPlayer player) {
        float maxMana = getMaxMana(player);
        if (maxMana <= 0) {
            return null; // Skipped cleanly with zero row height
        }
        float mana = getMana(player);
        // 24-bit RGB fallback color used when no custom client renderer is registered
        return new ResourceBarData(ID, mana, maxMana, 0x3b82f6, displayOrder());
    }

    public static void register() {
        PartyApi.registerResourceBelow(PartyBarIds.HEALTH, new ManaBarProvider());
    }
}
```

Entries with `max <= 0`, `current < 0`, or non-finite values are silently skipped.

## 2. Client-Side Rendering (`PartyClientApi`)

Register renderers on the **physical client only**. If none is registered, PartyLink falls back to `ResourceBarRenderer.solid()` (56×4 px).

### Option A: Vanilla-Style Icon Strip (`iconStrip`)

```java
import com.pumpkin1zz.partylink.api.client.PartyClientApi;
import com.pumpkin1zz.partylink.api.client.ResourceBarRenderer;
import net.minecraft.resources.ResourceLocation;

public final class ExamplePartyClientCompat {
    public static void registerClient() {
        ResourceLocation empty = ResourceLocation.fromNamespaceAndPath("examplemod", "hud/mana_empty");
        ResourceLocation half = ResourceLocation.fromNamespaceAndPath("examplemod", "hud/mana_half");
        ResourceLocation full = ResourceLocation.fromNamespaceAndPath("examplemod", "hud/mana_full");

        // 10 icons by default (20 half-steps); pass a 4th argument to customize icon count
        PartyClientApi.registerResourceRenderer(
                ManaBarProvider.ID,
                ResourceBarRenderer.iconStrip(empty, half, full, 10)
        );
    }
}
```

Place `9×9` GUI sprite textures under `assets/examplemod/textures/gui/sprites/hud/mana_empty.png`.

### Option B: Fully Custom Renderer

Implement `measure` and `render` (taking `GuiGraphics` on 1.21.1):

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

### Option C: Override Built-In Bars

Registering a renderer under a built-in ID (such as `PartyBarIds.ARMOR` or `PartyBarIds.HEALTH`) replaces its default visual:

```java
PartyClientApi.registerResourceRenderer(PartyBarIds.ARMOR, ResourceBarRenderer.solid());
```

![Custom portrait renderer and built-in armor override](/images/hud-custom-portrait-and-override.png)

## 3. Bar Ordering & Modpack Override

Bars are ordered from top to bottom by:
1. Relative anchor placement (`registerResourceAbove` / `registerResourceBelow`, including chaining onto other custom bar IDs).
2. Ascending `displayOrder()` within the same anchor side.
3. Client config override in `config/rps-client.toml` (`resourceBarOrder`), which takes highest priority while keeping unlisted bars in their original order afterward:

```toml
resourceBarOrder = ["examplemod:mana", "rps:health", "rps:shield", "rps:hunger", "rps:armor"]
```

## 4. Role Badges & Custom Portraits

### Role Badges (`MemberBadgeProvider`)

Evaluated on the server in descending `priority()` order. The first non-null GUI sprite wins; returning `null` takes zero width.

```java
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

### Custom Portraits (`MemberPortraitProvider` + `MemberPortraitRenderer`)

The server resolves a portrait ID in descending `priority()` order. On the client, if a `MemberPortraitRenderer` is registered for that ID it is invoked; otherwise PartyLink draws that ID directly as a GUI sprite.

```java
// Server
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
// Client (optional)
PartyClientApi.registerPortraitRenderer(
        ResourceLocation.fromNamespaceAndPath("examplemod", "portrait/mage"),
        (graphics, context, x, y, size) -> {
            int color = context.alive() ? 0xffa855f7 : 0xff6b7280;
            graphics.fill(x, y, x + size, y + size, color);
        }
);
```
