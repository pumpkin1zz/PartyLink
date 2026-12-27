# Changelog

## 1.1.0

### Highlights (Minecraft 1.21.1 · NeoForge 21.1.100+ · Java 21)
- **Cleaner Dead & Offline HUD Rows**: Dead and offline members (as well as revivable dead sub-units) now collapse into a compact single line without empty bar rows.
- **Better Modpack Compatibility**: Relaxed the minimum NeoForge requirement from `21.1.268` down to `21.1.100+`.
- **Decoupled HUD Bar Renderers & Client Rendering API**: Built-in bars (`rps:health`, `rps:shield`, `rps:hunger`, `rps:armor`) now use standalone renderer classes. Mods can register custom `ResourceBarRenderer` implementations (including the vanilla-style `iconStrip` helper) or override built-in bar visuals via `PartyClientApi`.
- **Unlimited Custom Resource Bars & Anchor Ordering**: Removed the 2-bar limit per player. Added relative anchor registration (`PartyApi.registerResourceAbove` / `registerResourceBelow`) alongside client-side order overrides via `ClientConfig.resourceBarOrder`.
- **Open Sub-Unit HUD API & Custom/Entity Portraits**: Added `PartyApi.attachSubUnit`, `detachSubUnit`, and `registerSubUnitProvider` for displaying non-player units beneath their owner with full bar renderer reuse, custom portraits (`MemberPortraitProvider` / `MemberPortraitRenderer`), automatic 3D entity portraits when left unset, and `revivable` death handling.
- **Network Note**: Protocol version bumped to `v5`. Both client and server should update to `1.1.0` together.

### 更新说明（简体中文）
- **阵亡与离线单行优化**：阵亡玩家、离线队友及可复活阵亡附属单位现统一压缩为单行显示，不再渲染空血槽或空资源条。
- **放宽整合包兼容门槛**：NeoForge 最低版本要求由 `21.1.268` 放宽至 `21.1.100+`。
- **资源条解耦与自定义渲染**：内置血条/护盾/饥饿/护甲均拆为独立渲染器；开放 `PartyClientApi` 支持自定义资源条渲染（含原版风格 10 格图标排预设）与覆写内置条样式。
- **取消 2 条上限与锚点排序**：扩展资源条不再限制数量，新增相对锚点注册（`registerResourceAbove` / `registerResourceBelow`）及客户端配置顺序覆写 `resourceBarOrder`。
- **开放式附属单位与自定义头像接口**：新增 `attachSubUnit` / `detachSubUnit` / `registerSubUnitProvider` 供第三方/整合包在队员下方挂载任意附属单位，支持指定精灵或自绘头像，留空时自动渲染默认 3D 生物头像，并区分可复活（等待复活）与不可复活（死亡自动移除）。
- **联机提示**：网络协议升级至 `v5`，客户端与服务端需同步更新至 `1.1.0`。

## 1.0.0

- Initial release of PartyLink for Minecraft 1.21.1 (NeoForge) with FFXIV-inspired party HUD, HUD layout editor, party management screen, friendly-fire & pet protection, and tactical pings/markers.
