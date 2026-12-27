# Changelog

## 1.1.0

### Highlights (Minecraft 26.1.2 · NeoForge 26.1.2.71+ · Java 25)
- Ported **PartyLink v1.1.0** to **Minecraft 26.1.2** on **NeoForge 26.1.2.71+** (**Java 25**).
- **Decoupled HUD Bar Renderers & Client Rendering API**: Built-in bars (`rps:health`, `rps:shield`, `rps:hunger`, `rps:armor`) now use standalone renderer classes. Mods can register custom `ResourceBarRenderer` implementations (including the vanilla-style `iconStrip` helper) or override built-in bar visuals via `PartyClientApi`.
- **Unlimited Custom Resource Bars & Anchor Ordering**: Removed the 2-bar limit per member. Added relative anchor registration (`PartyApi.registerResourceAbove` / `registerResourceBelow`) and client-side order overrides via `ClientConfig.resourceBarOrder`.
- **Open Sub-Unit HUD API & Custom/Entity Portraits**: Added `PartyApi.attachSubUnit`, `detachSubUnit`, and `registerSubUnitProvider` for displaying non-player units beneath their owner with full bar renderer reuse, custom portraits (`MemberPortraitProvider` / `MemberPortraitRenderer`), automatic 3D entity portraits when left unset, and `revivable` death handling.
- **Cleaner Dead & Offline Rows**: Dead and offline members as well as revivable dead sub-units now collapse to a compact single row without empty bars.
- **World Upgrade Support**: Existing `1.21.1` worlds automatically import legacy `data/rps_parties.dat` and `data/rps_friendly_fire.dat` into `data/rps/` on first load.
- **Developer Note**: Public APIs now use `Identifier` and `GuiGraphicsExtractor` for Minecraft 26.1.2.

### 更新说明（简体中文）
- 完整移植 **PartyLink v1.1.0** 至 **Minecraft 26.1.2**（**NeoForge 26.1.2.71+** / **Java 25**）。
- 阵亡玩家、离线队友及可复活阵亡附属单位统一压缩为单行显示，不再渲染空资源条。
- 内置血条/护盾/饥饿/护甲拆分为独立渲染类，开放 `PartyClientApi` 支持自定义资源条渲染与覆写内置条样式。
- 取消扩展资源条 2 条上限，新增相对锚点排序与客户端配置顺序覆写 `resourceBarOrder`。
- 新增开放式附属单位挂载接口（`attachSubUnit` / `detachSubUnit` / `registerSubUnitProvider`），支持指定头像或留空自动渲染默认 3D 生物头像，并区分可复活（等待复活）与不可复活（死亡自动移除）。
- 旧世界首次加载时自动导入 `data/rps_parties.dat` 与 `data/rps_friendly_fire.dat` 至 `data/rps/`。

## 1.0.0

- Initial release of PartyLink with FFXIV-inspired party HUD, HUD layout editor, party management screen, friendly-fire & pet protection, and tactical pings/markers.
