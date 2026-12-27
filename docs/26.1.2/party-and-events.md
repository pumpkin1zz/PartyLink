# 队伍查询与事件

## 1. 服务端队伍查询（`PartyApi`）

以下方法请在**服务端线程**调用；世界未启动或玩家不在队伍中时，会安全返回 `Optional.empty()` 或 `false`。

```java
import com.pumpkin1zz.partylink.api.PartyApi;
import com.pumpkin1zz.partylink.api.PartyColors;
import com.pumpkin1zz.partylink.api.view.MemberTelemetryView;
import com.pumpkin1zz.partylink.api.view.PartyMemberView;
import com.pumpkin1zz.partylink.api.view.PartyView;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;
import java.util.UUID;

public final class PartyQueryExample {
    public static boolean isAlly(ServerPlayer a, ServerPlayer b) {
        MinecraftServer server = a.level().getServer();
        return PartyApi.areInSameParty(server, a.getUUID(), b.getUUID());
    }

    public static void inspectParty(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        Optional<PartyView> partyOpt = PartyApi.findParty(server, player.getUUID());
        if (partyOpt.isEmpty()) {
            return;
        }

        PartyView party = partyOpt.get();
        UUID leaderId = party.leaderId();

        for (PartyMemberView member : party.members()) {
            UUID memberId = member.playerId();
            String name = member.lastKnownName();
            int memberColorArgb = PartyColors.of(memberId);

            // 读取该成员的最新状态快照（离线队员返回 empty）
            Optional<MemberTelemetryView> telemetry = PartyApi.getTelemetry(server, memberId);
            telemetry.ifPresent(t -> {
                float hp = t.health();
                float maxHp = t.maxHealth();
                boolean alive = t.alive();
                // t.dimension() 类型为 net.minecraft.resources.Identifier
            });
        }
    }
}
```

### 方法列表

| 方法 | 返回值 | 说明 |
| --- | --- | --- |
| `PartyApi.findParty(server, playerId)` | `Optional<PartyView>` | 按玩家 UUID 查找其所在队伍 |
| `PartyApi.getParty(server, partyId)` | `Optional<PartyView>` | 按 `PartyId` 查找队伍 |
| `PartyApi.areInSameParty(server, uuidA, uuidB)` | `boolean` | 判断两名玩家是否在同一队伍 |
| `PartyApi.getTelemetry(server, playerId)` | `Optional<MemberTelemetryView>` | 获取成员最近一次同步的 11 项基础状态（血量/上限、吸收盾、存活、饥饿、护甲、维度、坐标；不含第三方扩展资源条与附属单位） |
| `PartyColors.of(playerId)` | `int`（ARGB） | 按玩家 UUID 算出的专属颜色（与 PartyLink 标点/轮盘同色），不依赖 Minecraft，双端任意线程可调 |

## 2. 监听队伍变更事件（`PartyEvents`）

队伍状态更新并提交后，会在 `NeoForge.EVENT_BUS` 上广播对应事件。在回调里可以直接通过 `event.server()` 查到最新队伍信息。

| 事件类 | 触发时机 | `event.change()` 携带字段 |
| --- | --- | --- |
| `PartyEvents.Created` | 创建新队伍 | `party()` |
| `PartyEvents.MemberJoined` | 玩家加入队伍 | `party()`, `memberId()` |
| `PartyEvents.MemberLeft` | 队员离开、被踢或随解散移出 | `partyId()`, `memberId()`, `reason()` |
| `PartyEvents.LeaderChanged` | 转让队长或管理员强制易主 | `party()`, `previousLeaderId()`, `newLeaderId()`, `forcedByAdmin()` |
| `PartyEvents.Disbanded` | 队伍解散 | `finalParty()`, `forcedByAdmin()` |

`PartyDomainEvent.LeaveReason` 包含 3 个枚举值：`VOLUNTARY`（主动退出）、`KICKED`（被踢出）、`DISBANDED`（队伍解散）。

```java
import com.pumpkin1zz.partylink.api.event.PartyEvents;
import com.pumpkin1zz.partylink.core.event.PartyDomainEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class PartyEventExample {
    public static void register() {
        NeoForge.EVENT_BUS.addListener(PartyEventExample::onMemberJoined);
        NeoForge.EVENT_BUS.addListener(PartyEventExample::onMemberLeft);
        NeoForge.EVENT_BUS.addListener(PartyEventExample::onLeaderChanged);
        NeoForge.EVENT_BUS.addListener(PartyEventExample::onDisbanded);
    }

    private static void onMemberJoined(PartyEvents.MemberJoined event) {
        var partyId = event.change().party().partyId();
        var joinedPlayer = event.change().memberId();
        // 可在此处联动外部模组的队伍、Buff 或任务进度
    }

    private static void onMemberLeft(PartyEvents.MemberLeft event) {
        if (event.change().reason() == PartyDomainEvent.LeaveReason.KICKED) {
            // 区分主动退出和被队长移出
        }
    }

    private static void onLeaderChanged(PartyEvents.LeaderChanged event) {
        var newLeader = event.change().newLeaderId();
    }

    private static void onDisbanded(PartyEvents.Disbanded event) {
        var finalMembers = event.change().finalParty().members();
    }
}
```
