package com.pumpkin1zz.partylink.feature.marker;

import static net.minecraft.commands.Commands.literal;

import com.pumpkin1zz.partylink.api.PartyApi;
import com.pumpkin1zz.partylink.api.event.PartyEvents;
import com.pumpkin1zz.partylink.api.view.PartyView;
import com.pumpkin1zz.partylink.core.model.PartyId;

import net.minecraft.Util;
import net.minecraft.core.SectionPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.*;
import java.util.function.Predicate;

/**
 * 仅服务器主线程持有标记板。指令与客户端意图共用校验，客户端投影经事件传递，
 * 公共端无需加载任何渲染类。
 */
public final class MarkerModule {
    private MinecraftServer server;
    private final Map<PartyId, MarkerBoard> boards = new HashMap<>();
    private static final SyncMarkersS2C EMPTY = new SyncMarkersS2C(List.of(), List.of());

    @SubscribeEvent
    public void start(ServerStartingEvent e) {
        server = e.getServer();
    }

    @SubscribeEvent
    public void stop(ServerStoppedEvent e) {
        boards.clear();
        server = null;
    }

    public static final class Received extends Event {
        public final SyncMarkersS2C snapshot;

        Received(SyncMarkersS2C snapshot) {
            this.snapshot = snapshot;
        }
    }

    public void register(PayloadRegistrar registrar) {
        // 标号同步包增加标记者 UUID，仅升级本模块的协议。
        var reg = registrar.versioned("6");
        reg.playToClient(
                SyncMarkersS2C.TYPE,
                SyncMarkersS2C.CODEC,
                (v, c) -> NeoForge.EVENT_BUS.post(new Received(v)));
        reg.playToServer(
                SendPingC2S.TYPE, SendPingC2S.CODEC, (v, c) -> ping((ServerPlayer) c.player(), v));
        reg.playToServer(
                SetTargetMarkC2S.TYPE,
                SetTargetMarkC2S.CODEC,
                (v, c) -> mark((ServerPlayer) c.player(), v));
    }

    private LivingEntity resolve(ServerPlayer p, int id) {
        var e = p.serverLevel().getEntity(id);
        return e instanceof LivingEntity living
                        && living != p
                        && living.isAlive()
                        && p.distanceToSqr(e) <= LockedTarget.RANGE * LockedTarget.RANGE
                ? living
                : null;
    }

    private MarkerBoard.Target target(ServerPlayer p, LivingEntity entity) {
        String dim = p.level().dimension().location().toString();
        return entity == null
                ? new MarkerBoard.Target(dim, -1, null)
                : new MarkerBoard.Target(dim, entity.getId(), entity.getUUID());
    }

    private int ping(ServerPlayer p, SendPingC2S msg) {
        var party = PartyApi.findParty(server, p.getUUID());
        if (party.isEmpty()) return 0;
        LivingEntity e = null;
        Vec3 pos;
        MarkerBoard.Label label;
        if (msg.kind() == PingKind.TARGET) {
            e = resolve(p, msg.entityId());
            if (e == null) return 0;
            pos = e.position();
            var custom = e.getCustomName();
            label =
                    custom == null
                            ? new MarkerBoard.Label(e.getType().getDescriptionId(), true)
                            : new MarkerBoard.Label(custom.getString(256), false);
        } else {
            pos = new Vec3(msg.x(), msg.y(), msg.z());
            // 展示点可能在方块外侧的空气中。只接受紧邻该点且区块已加载的原始命中方块。
            var block = msg.block();
            var world = p.serverLevel();
            if (!(p.distanceToSqr(pos) <= LockedTarget.RANGE * LockedTarget.RANGE)
                    || !world.isInWorldBounds(block)
                    || new AABB(block).distanceToSqr(pos) > .16 * .16
                    || !world.getChunkSource()
                            .hasChunk(
                                    SectionPos.blockToSectionCoord(block.getX()),
                                    SectionPos.blockToSectionCoord(block.getZ()))) return 0;
            var state = world.getBlockState(block);
            label =
                    state.isAir()
                            ? new MarkerBoard.Label("", false)
                            : new MarkerBoard.Label(state.getBlock().getDescriptionId(), true);
        }
        var board = boards.computeIfAbsent(party.get().partyId(), k -> new MarkerBoard());
        if (!board.ping(
                p.getUUID(),
                label,
                msg.symbol(),
                target(p, e),
                pos.x,
                pos.y,
                pos.z,
                Util.getMillis())) return 0;
        broadcast(party.get(), board);
        return 1;
    }

    private int mark(ServerPlayer p, SetTargetMarkC2S msg) {
        var party = PartyApi.findParty(server, p.getUUID());
        if (party.isEmpty()) return 0;
        var e = msg.entityId() < 0 ? null : resolve(p, msg.entityId());
        if (msg.entityId() >= 0 && e == null) return 0;
        var board = boards.computeIfAbsent(party.get().partyId(), k -> new MarkerBoard());
        if (msg.clear()) board.clear(p.getUUID(), msg.entityId());
        else board.toggle(msg.mark().orElseThrow(), target(p, e), p.getUUID());
        broadcast(party.get(), board);
        return 1;
    }

    private int aim(ServerPlayer p, Optional<TargetMark> symbol, boolean clear) {
        var hit = LockedTarget.pick(p, 1);
        if (clear || hit.entityId() >= 0 && symbol.isPresent())
            return mark(p, new SetTargetMarkC2S(symbol, hit.entityId(), clear));
        return hit.empty() ? 0 : ping(p, hit.ping(symbol));
    }

    @SubscribeEvent
    public void commands(RegisterCommandsEvent e) {
        var node =
                literal("mark")
                        .then(
                                literal("clear")
                                        .executes(
                                                c ->
                                                        aim(
                                                                c.getSource()
                                                                        .getPlayerOrException(),
                                                                Optional.empty(),
                                                                true)));
        for (var m : TargetMark.values())
            node.then(
                    literal(m.id)
                            .executes(
                                    c ->
                                            aim(
                                                    c.getSource().getPlayerOrException(),
                                                    Optional.of(m),
                                                    false)));
        e.getDispatcher()
                .register(
                        literal("party")
                                .then(node)
                                .then(
                                        literal("ping")
                                                .executes(
                                                        c ->
                                                                aim(
                                                                        c.getSource()
                                                                                .getPlayerOrException(),
                                                                        Optional.empty(),
                                                                        false))));
    }

    private void send(UUID id, SyncMarkersS2C packet) {
        var player = server.getPlayerList().getPlayer(id);
        if (player != null) PacketDistributor.sendToPlayer(player, packet);
    }

    private void broadcast(PartyView party, MarkerBoard board) {
        var packet = SyncMarkersS2C.snapshot(board, Util.getMillis());
        party.members().forEach(m -> send(m.playerId(), packet));
    }

    private void sync(UUID id, PartyId party) {
        var board = boards.get(party);
        send(id, board == null ? EMPTY : SyncMarkersS2C.snapshot(board, Util.getMillis()));
    }

    @SubscribeEvent
    public void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p)
            PartyApi.findParty(server, p.getUUID()).ifPresent(v -> sync(p.getUUID(), v.partyId()));
    }

    @SubscribeEvent
    public void joined(PartyEvents.MemberJoined e) {
        sync(e.change().memberId(), e.change().party().partyId());
    }

    @SubscribeEvent
    public void left(PartyEvents.MemberLeft e) {
        var change = e.change();
        send(change.memberId(), EMPTY);
        var board = boards.get(change.partyId());
        if (board != null) {
            board.leave(change.memberId());
            PartyApi.getParty(server, change.partyId()).ifPresent(v -> broadcast(v, board));
        }
    }

    @SubscribeEvent
    public void disbanded(PartyEvents.Disbanded e) {
        var party = e.change().finalParty();
        var board = boards.remove(party.partyId());
        if (board != null) board.disband();
        party.members().forEach(m -> send(m.playerId(), EMPTY));
    }

    private void prune(Predicate<MarkerBoard.Target> invalid) {
        long now = Util.getMillis();
        boards.entrySet()
                .removeIf(
                        entry -> {
                            var board = entry.getValue();
                            if (board.prune(now, invalid))
                                PartyApi.getParty(server, entry.getKey())
                                        .ifPresent(v -> broadcast(v, board));
                            return board.disposable();
                        });
    }

    @SubscribeEvent
    public void death(LivingDeathEvent e) {
        if (!e.getEntity().level().isClientSide)
            prune(t -> e.getEntity().getUUID().equals(t.uuid()));
    }

    @SubscribeEvent
    public void tick(ServerTickEvent.Post e) {
        if (server.getTickCount() % 10 != 0 || boards.isEmpty()) return;
        prune(
                t -> {
                    for (var level : server.getAllLevels()) {
                        if (level.dimension().location().toString().equals(t.dimension())) {
                            var entity = level.getEntity(t.entityId());
                            return entity == null
                                    || !entity.isAlive()
                                    || !entity.getUUID().equals(t.uuid());
                        }
                    }
                    return true;
                });
    }
}
