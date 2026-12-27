# Porting & API Reference

## 1. Minecraft 1.21.1 vs 26.1.2 Differences

Package names, method names, and runtime semantics are identical across both lines. Porting an integration between `1.21.1` and `26.1.2` only requires updating these Minecraft types:

| Area | Minecraft 1.21.1 | Minecraft 26.1.2 |
| --- | --- | --- |
| Resource identifier | `net.minecraft.resources.ResourceLocation` | `net.minecraft.resources.Identifier` |
| Dimension key to ID | `level.dimension().location()` | `level.dimension().identifier()` |
| Client GUI draw parameter | `net.minecraft.client.gui.GuiGraphics` | `net.minecraft.client.gui.GuiGraphicsExtractor` |
| Text drawing | `graphics.drawString(font, text, x, y, color)` | `graphics.text(font, text, x, y, color)` |
| Pose stack | `pushPose()` / `translate(x, y, 0)` / `scale(s, s, 1)` / `popPose()` | `pushMatrix()` / `translate(x, y)` / `scale(s, s)` / `popMatrix()` |
| NeoForge / JDK | NeoForge `21.1.100+` · Java 21 | NeoForge `26.1.2.71+` · Java 25 |

## 2. Public API Summary (`com.pumpkin1zz.partylink.api`)

### Core (`api`)

| Class / Interface | Purpose |
| --- | --- |
| `PartyApi` | Server queries (`findParty`, `getParty`, `areInSameParty`, `getTelemetry`), provider registration, and imperative sub-unit mounting (`attachSubUnit`, `detachSubUnit`) |
| `PartyColors` | `PartyColors.of(UUID)` — deterministic player color (ARGB, matching PartyLink pings and marker wheel), zero Minecraft dependencies |

### Events (`api.event`)

| Event | `event.change()` fields |
| --- | --- |
| `PartyEvents.Created` | `party()` |
| `PartyEvents.MemberJoined` | `party()`, `memberId()` |
| `PartyEvents.MemberLeft` | `partyId()`, `memberId()`, `reason()` |
| `PartyEvents.LeaderChanged` | `party()`, `previousLeaderId()`, `newLeaderId()`, `forcedByAdmin()` |
| `PartyEvents.Disbanded` | `finalParty()`, `forcedByAdmin()` |

### Read-Only Views (`api.view`)

| Record | Fields |
| --- | --- |
| `PartyView` | `partyId`, `leaderId`, `members` |
| `PartyMemberView` | `playerId`, `lastKnownName`, `joinedOrder` |
| `MemberTelemetryView` | `playerId`, `health`, `maxHealth`, `absorption`, `alive`, `food`, `armor`, `dimension`, `x`, `y`, `z` (base player vitals only; does not include custom resource bars or sub-units) |

### Telemetry & Providers (`api.telemetry`)

| Class / Interface | Purpose |
| --- | --- |
| `PartyBarIds` | `HEALTH` (`rps:health`), `SHIELD` (`rps:shield`), `HUNGER` (`rps:hunger`), `ARMOR` (`rps:armor`), `BUILT_INS` |
| `ResourceBarData` | `(id, current, max, colorRgb, displayOrder)` plus `health`, `shield`, `hunger`, `armor` factories |
| `MemberResourceProvider` | Player custom resource bar provider: `id()`, `displayOrder()`, `sample(ServerPlayer)` |
| `MemberBadgeProvider` | Role/class badge provider: `priority()`, `resolveBadgeSprite(ServerPlayer)` |
| `MemberPortraitProvider` | Player portrait provider: `priority()`, `resolvePortrait(ServerPlayer)` |
| `SubUnitProvider` | Pull-based sub-unit list provider queried on each HUD sync: `sample(ServerPlayer)` |
| `SubUnitSnapshot` | Immutable snapshot created via `SubUnitSnapshot.builder(id, name, dimension)` |
| `EntityAvatarRef` | `(entityId, entityType)` used to automatically frame the mob's face (with type-based fallback when out of range) |
| `EffectData` | `(id, amplifier, ticks, harmful)` status effect entry for sub-units |

### Client Rendering (`api.client` — Physical Client Only)

| Class / Interface | Purpose |
| --- | --- |
| `PartyClientApi` | `registerResourceRenderer(id, renderer)`, `registerPortraitRenderer(id, renderer)` |
| `ResourceBarRenderer` | `measure(ResourceBarView)` + `render(graphics, bar, x, y)` plus `solid()` and `iconStrip(...)` |
| `ResourceBarView` | `(id, current, max, colorRgb)` |
| `BarSize` | `(width, height)` |
| `MemberPortraitRenderer` | `render(graphics, PortraitContext, x, y, size)` |
| `PortraitContext` | `(id, name, player, alive, dimension)` |

## 3. Key Rules to Keep in Mind

- **Client-only isolation**: Never import or reference `api.client.*` from common/server execution paths.
- **Register once**: All `register*` methods write to global registries; call them once during mod setup (`FMLCommonSetupEvent` / `FMLClientSetupEvent`), not per world load.
- **Server thread only**: Call `PartyApi` queries and `attachSubUnit` / `detachSubUnit` on the server thread.
- **Validation limits**: `ResourceBarData` requires `max > 0` and `current >= 0`; sub-unit `name` must be non-blank and `<= 256` chars; up to 12 effects (`amplifier` in `[0, 255]`, `ticks >= -1`).
- **Protocol**: `v1.1.0` uses wire protocol `v5`; both client and server should run `1.1.0+`.
