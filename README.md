<div align="center">
  <img src="src/main/resources/logo.png" alt="PartyLink Logo" width="160" />
  <h1>PartyLink (RPG Party System)</h1>
  <p><strong>An FFXIV-inspired RPG party mod for Minecraft 1.21.1 (NeoForge).</strong></p>
  <p>
    <code>Minecraft 1.21.1</code> · <code>NeoForge 21.1</code> · <code>Java 21</code> · <code>Mod ID: rps</code> · <code>MIT License</code>
  </p>
  <p>
    <a href="#english">English</a> · <a href="#简体中文">简体中文</a>
  </p>
</div>

---

## English

**PartyLink** (`mod_id: rps`) is an FFXIV-inspired RPG party mod for Minecraft `1.21.1` (NeoForge).

### Controls

| Default Key | Action |
|---|---|
| `P` | Open the Party Management screen (`PartyManageScreen`) |
| `V` (Tap `< 200ms`) | Send a quick location or target ping (up to 96 blocks) |
| `V` (Hold `≥ 200ms`) | Open the 6-sector tactical marker wheel (`1 / 2 / 3 / × / ★ / Cancel`) |

All keybindings can be rebound in Minecraft's standard **Controls → PartyLink** settings.

### Commands

| Command | Permission | Description |
|---|---|---|
| `/party create` | Everyone | Create a new party |
| `/party invite <player>` | Leader (or all members if enabled) / Solo | Invite an online player (auto-creates a party if solo) |
| `/party accept [leader]` | Invited player | Accept a pending party invitation |
| `/party decline [leader]` | Invited player | Decline a pending party invitation |
| `/party leave` | Member | Leave the current party |
| `/party kick <member>` | Leader | Remove a member (supports offline members) |
| `/party promote <member>` | Leader | Transfer party leadership |
| `/party disband` | Leader | Disband the current party |
| `/party info` | Member | Display party roster and online status |
| `/party friendlyfire [on\|off]` | Query: Member · Toggle: Leader | Query or toggle per-party friendly fire |
| `/party ping` | Member | Ping the block or entity in your crosshair |
| `/party mark <1\|2\|3\|stop\|star\|clear>` | Member | Mark the aimed entity/block or clear marks |
| `/party admin transfer <member>` | OP (Level 2) | Force-transfer leadership of a party |
| `/party admin disband <member>` | OP (Level 2) | Force-disband a member's party |

### Configuration

- **Client (`config/rps-client.toml`)**: Toggle HUD, show self, self first, show offline members, show avatars, show hunger, show armor, status effect display mode (`ALL / HARMFUL_ONLY / OFF`), HUD X/Y anchor & scale (`0.5–1.5`).
- **Server (`config/rps-server.toml`)**: Max party size (`2–16`, default `8`), invite expiration (`15–300s` in UI, default `60s`), allow non-leader invites (default `false`), default friendly fire for newly created parties (default `false`), telemetry sample interval (`1–20` ticks, default `4`).

### For Mod Developers

```java
// Query party membership (server thread)
boolean allied = PartyApi.areInSameParty(server, playerA, playerB);

// Deterministic player signature color (MC 1.21.6 LocatorBar compatible)
int argb = PartyColors.of(playerId);

// Register custom HUD resource bar (e.g., mana / stamina) or role badge
PartyApi.registerResourceProvider(myManaProvider);
PartyApi.registerBadgeProvider(myRoleBadgeProvider);
```

### License

Licensed under the [MIT License](LICENSE).

---

## 简体中文

**PartyLink（RPG Party System，Mod ID：`rps`）** 是一款灵感来自《最终幻想14》的 Minecraft `1.21.1`（NeoForge）RPG 组队模组。

### 快捷键

| 默认按键 | 功能 |
|---|---|
| `P` | 打开小队管理界面（`PartyManageScreen`） |
| `V`（短按 `< 200ms`） | 向准星指着的生物或方块发送快捷 Ping（最远 96 格） |
| `V`（长按 `≥ 200ms`） | 呼出 6 扇区战术轮盘（`1 / 2 / 3 / × / ★ / 取消`） |

所有按键均可在游戏内 **控制 → PartyLink** 中自由改绑（支持鼠标中键/侧键）。

### 指令一览

| 指令 | 权限 | 说明 |
|---|---|---|
| `/party create` | 所有玩家 | 创建新队伍 |
| `/party invite <玩家>` | 队长（或开启队员邀请后全员）/ 无队玩家 | 邀请在线玩家（无队时自动建队） |
| `/party accept [队长名]` | 受邀玩家 | 接受待决邀请 |
| `/party decline [队长名]` | 受邀玩家 | 拒绝待决邀请 |
| `/party leave` | 队员 | 主动退出当前队伍 |
| `/party kick <队员名>` | 队长 | 移出队员（支持离线队员） |
| `/party promote <队员名>` | 队长 | 转交队长权限 |
| `/party disband` | 队长 | 解散当前队伍 |
| `/party info` | 队员 | 查看队伍人数与成员在线状态 |
| `/party friendlyfire [on\|off]` | 查询：队员 · 切换：队长 | 查询或切换本队友伤保护状态 |
| `/party ping` | 队员 | 对准星所指方块或生物发快捷 Ping |
| `/party mark <1\|2\|3\|stop\|star\|clear>` | 队员 | 给准星目标挂标号、发符号标点或清标 |
| `/party admin transfer <队员名>` | 管理员（OP 2 级） | 强制指定目标玩家所在队伍的队长 |
| `/party admin disband <队员名>` | 管理员（OP 2 级） | 强制解散目标玩家所在的队伍 |

### 配置文件

- **客户端个人设置（`config/rps-client.toml`）**：启用小队 HUD、显示自己、自己置顶、显示离线队员、显示头像、显示饥饿值、显示盔甲值、状态效果模式（全部 / 仅负面 / 关闭）、HUD 位置锚点与缩放倍率（`50%–150%`）。
- **服务端全局规则（`config/rps-server.toml`）**：队伍人数上限（`2–16`，默认 `8`）、邀请有效期（默认 `60s`）、允许普通队员邀请（默认关闭）、新队伍默认友伤（默认禁止）、遥测采样间隔（默认 `4 tick`）。

### 开源协议

本项目基于 [MIT License](LICENSE) 开源。
