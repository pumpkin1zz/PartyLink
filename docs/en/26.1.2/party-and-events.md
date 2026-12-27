# Party Queries & Events

## 1. Server-Side Queries (`PartyApi`)

Call these methods on the **server thread**. If the world is not running or a player is not in a party, they safely return `Optional.empty()` or `false`.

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

            // Read latest vitals snapshot (empty for offline members)
            Optional<MemberTelemetryView> telemetry = PartyApi.getTelemetry(server, memberId);
            telemetry.ifPresent(t -> {
                float hp = t.health();
                float maxHp = t.maxHealth();
                boolean alive = t.alive();
                // t.dimension() is net.minecraft.resources.Identifier
            });
        }
    }
}
```

### Query Methods

| Method | Return Type | Description |
| --- | --- | --- |
| `PartyApi.findParty(server, playerId)` | `Optional<PartyView>` | Find the party containing the player |
| `PartyApi.getParty(server, partyId)` | `Optional<PartyView>` | Look up a party by `PartyId` |
| `PartyApi.areInSameParty(server, uuidA, uuidB)` | `boolean` | Check whether two players belong to the same party |
| `PartyApi.getTelemetry(server, playerId)` | `Optional<MemberTelemetryView>` | Latest synced snapshot of 11 base player vitals (health, max health, absorption, alive, food, armor, dimension, coordinates; does not include custom resource bars or sub-units) |
| `PartyColors.of(playerId)` | `int` (ARGB) | Deterministic player color derived from UUID (matches PartyLink pings and marker wheel), safe on any thread/side |

## 2. Party Lifecycle Events (`PartyEvents`)

Events are posted on `NeoForge.EVENT_BUS` after server state commits. Listeners can immediately query the updated party via `event.server()`.

| Event | Trigger | `event.change()` fields |
| --- | --- | --- |
| `PartyEvents.Created` | Party created | `party()` |
| `PartyEvents.MemberJoined` | Player joined a party | `party()`, `memberId()` |
| `PartyEvents.MemberLeft` | Player left, was kicked, or removed on disband | `partyId()`, `memberId()`, `reason()` |
| `PartyEvents.LeaderChanged` | Leadership transferred or forced by admin | `party()`, `previousLeaderId()`, `newLeaderId()`, `forcedByAdmin()` |
| `PartyEvents.Disbanded` | Party disbanded | `finalParty()`, `forcedByAdmin()` |

`PartyDomainEvent.LeaveReason` values: `VOLUNTARY`, `KICKED`, `DISBANDED`.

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
        // Sync external party state, shared quests, or team buffs here
    }

    private static void onMemberLeft(PartyEvents.MemberLeft event) {
        if (event.change().reason() == PartyDomainEvent.LeaveReason.KICKED) {
            // Distinguish kick from voluntary leave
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
