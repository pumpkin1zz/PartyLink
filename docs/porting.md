# 版本对照与 API 速查

## 1. Minecraft 1.21.1 与 26.1.2 接口差异

两个版本的包名、类名、方法名与行为规则一致，跨版本移植只需要调整下面 5 处 Minecraft 原版类型变化：

| 差异点 | Minecraft 1.21.1 | Minecraft 26.1.2 |
| --- | --- | --- |
| 资源标识符 | `net.minecraft.resources.ResourceLocation` | `net.minecraft.resources.Identifier` |
| 维度 Key 转 ID | `level.dimension().location()` | `level.dimension().identifier()` |
| 客户端 GUI 绘制入参 | `net.minecraft.client.gui.GuiGraphics` | `net.minecraft.client.gui.GuiGraphicsExtractor` |
| 文本绘制（自绘渲染器） | `graphics.drawString(font, text, x, y, color)` | `graphics.text(font, text, x, y, color)` |
| 矩阵平移/缩放 | `pushPose()` / `translate(x, y, 0)` / `scale(s, s, 1)` / `popPose()` | `pushMatrix()` / `translate(x, y)` / `scale(s, s)` / `popMatrix()` |
| NeoForge / JDK | NeoForge `21.1.100+` · Java 21 | NeoForge `26.1.2.71+` · Java 25 |

## 2. 公开 API 速查（`com.pumpkin1zz.partylink.api`）

### 核心入口（`api`）

| 类 / 接口 | 说明 |
| --- | --- |
| `PartyApi` | 队伍查询（`findParty`、`getParty`、`areInSameParty`、`getTelemetry`）、注册扩展提供者、挂载/摘除附属单位（`attachSubUnit`、`detachSubUnit`） |
| `PartyColors` | `PartyColors.of(UUID)`：按玩家 UUID 算出的专属颜色（ARGB，与 PartyLink 标点/轮盘同色），不依赖 Minecraft |

### 队伍事件（`api.event`）

| 事件类 | `event.change()` 字段 |
| --- | --- |
| `PartyEvents.Created` | `party()` |
| `PartyEvents.MemberJoined` | `party()`, `memberId()` |
| `PartyEvents.MemberLeft` | `partyId()`, `memberId()`, `reason()` |
| `PartyEvents.LeaderChanged` | `party()`, `previousLeaderId()`, `newLeaderId()`, `forcedByAdmin()` |
| `PartyEvents.Disbanded` | `finalParty()`, `forcedByAdmin()` |

### 只读视图（`api.view`）

| Record | 字段 |
| --- | --- |
| `PartyView` | `partyId`, `leaderId`, `members` |
| `PartyMemberView` | `playerId`, `lastKnownName`, `joinedOrder` |
| `MemberTelemetryView` | `playerId`, `health`, `maxHealth`, `absorption`, `alive`, `food`, `armor`, `dimension`, `x`, `y`, `z`（仅基础状态，不含扩展资源条与附属单位） |

### 遥测与扩展数据（`api.telemetry`）

| 类 / 接口 | 说明 |
| --- | --- |
| `PartyBarIds` | `HEALTH` (`rps:health`)、`SHIELD` (`rps:shield`)、`HUNGER` (`rps:hunger`)、`ARMOR` (`rps:armor`)、`BUILT_INS` |
| `ResourceBarData` | `(id, current, max, colorRgb, displayOrder)`；快捷方法 `health`、`shield`、`hunger`、`armor` |
| `MemberResourceProvider` | 玩家扩展资源条提供者：`id()`、`displayOrder()`、`sample(ServerPlayer)` |
| `MemberBadgeProvider` | 职业徽章提供者：`priority()`、`resolveBadgeSprite(ServerPlayer)` |
| `MemberPortraitProvider` | 玩家自定义头像提供者：`priority()`、`resolvePortrait(ServerPlayer)` |
| `SubUnitProvider` | 每次同步时由 PartyLink 主动来询问的随从列表提供者：`sample(ServerPlayer)` |
| `SubUnitSnapshot` | 附属单位单次快照，通过 `SubUnitSnapshot.builder(id, name, dimension)` 构建 |
| `EntityAvatarRef` | `(entityId, entityType)`，用于客户端自动截取实体正脸当默认头像（超距时按生物种类兜底） |
| `EffectData` | `(id, amplifier, ticks, harmful)`，附属单位状态效果 |

### 客户端渲染（`api.client` — 仅限物理客户端）

| 类 / 接口 | 说明 |
| --- | --- |
| `PartyClientApi` | `registerResourceRenderer(id, renderer)`、`registerPortraitRenderer(id, renderer)` |
| `ResourceBarRenderer` | `measure(ResourceBarView)` + `render(graphics, bar, x, y)`；内置 `solid()`、`iconStrip(...)` |
| `ResourceBarView` | `(id, current, max, colorRgb)` |
| `BarSize` | `(width, height)` |
| `MemberPortraitRenderer` | `render(graphics, PortraitContext, x, y, size)` |
| `PortraitContext` | `(id, name, player, alive, dimension)` |

## 3. 常见注意事项

- **物理端隔离**：`api.client.*` 里的类只能放在客户端专属代码路径里引用，避免在独立服务端启动时崩溃。
- **只注册一次**：所有 `register*` 方法均为全局注册表，在 `FMLCommonSetupEvent` / `FMLClientSetupEvent` 里注册一次即可，不要在进世界事件中重复注册。
- **服务端线程调用**：`PartyApi` 查询和 `attachSubUnit` / `detachSubUnit` 均应在服务端线程执行。
- **数据校验与上限**：`ResourceBarData` 需要满足 `max > 0`、`current >= 0`；附属单位 `name` 非空且 `≤ 256` 字符；状态效果最多 12 条（`amplifier` ∈ `[0, 255]`，`ticks >= -1`）。
- **协议版本**：`v1.1.0` 使用网络协议 `v5`，联机时客户端和服务端需同步使用 `1.1.0+`。
