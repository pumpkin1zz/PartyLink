package com.pumpkin1zz.partylink.feature.marker;

import static com.pumpkin1zz.partylink.feature.marker.MarkerWire.*;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.*;

public record SyncMarkersS2C(List<MarkDto> marks, List<PingDto> pings)
        implements CustomPacketPayload {
    public static final Type<SyncMarkersS2C> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("rps", "marker_sync"));
    public static final StreamCodec<FriendlyByteBuf, SyncMarkersS2C> CODEC =
            StreamCodec.ofMember(SyncMarkersS2C::write, SyncMarkersS2C::read);

    @Override
    public Type<SyncMarkersS2C> type() {
        return TYPE;
    }

    public record MarkDto(
            TargetMark mark, UUID ownerId, String dimension, int entityId, UUID uuid) {}

    public record PingDto(
            UUID senderId,
            MarkerBoard.Label label,
            PingKind kind,
            Optional<TargetMark> symbol,
            String dimension,
            int entityId,
            double x,
            double y,
            double z,
            int remaining) {}

    public SyncMarkersS2C {
        marks = List.copyOf(marks);
        pings = List.copyOf(pings);
    }

    /**
     * 只传剩余寿命，客户端无需与服务端对时，其他队员更新也不会重启入场动画。
     */
    static SyncMarkersS2C snapshot(MarkerBoard board, long now) {
        return new SyncMarkersS2C(
                board.marks().stream()
                        .map(
                                m ->
                                        new MarkDto(
                                                m.mark(),
                                                m.ownerId(),
                                                m.target().dimension(),
                                                m.target().entityId(),
                                                m.target().uuid()))
                        .toList(),
                board.pings().stream()
                        .filter(p -> p.expiresAt() > now)
                        .map(
                                p ->
                                        new PingDto(
                                                p.senderId(),
                                                p.label(),
                                                p.kind(),
                                                p.symbol(),
                                                p.target().dimension(),
                                                p.target().entityId(),
                                                p.x(),
                                                p.y(),
                                                p.z(),
                                                (int) (p.expiresAt() - now)))
                        .toList());
    }

    void write(FriendlyByteBuf b) {
        b.writeVarInt(marks.size());
        for (var m : marks) {
            b.writeEnum(m.mark);
            b.writeUUID(m.ownerId);
            b.writeUtf(m.dimension, 256);
            b.writeInt(m.entityId);
            b.writeUUID(m.uuid);
        }
        b.writeVarInt(pings.size());
        for (var p : pings) {
            b.writeUUID(p.senderId);
            b.writeUtf(p.label.value(), 256);
            b.writeBoolean(p.label.translated());
            b.writeEnum(p.kind);
            writeSymbol(b, p.symbol);
            b.writeUtf(p.dimension, 256);
            b.writeInt(p.entityId);
            b.writeDouble(p.x);
            b.writeDouble(p.y);
            b.writeDouble(p.z);
            b.writeVarInt(p.remaining);
        }
    }

    private static String dimension(FriendlyByteBuf b) {
        String s = b.readUtf(256);
        require(ResourceLocation.tryParse(s) != null);
        return s;
    }

    static SyncMarkersS2C read(FriendlyByteBuf b) {
        List<MarkDto> marks = new ArrayList<>();
        for (int i = bounded(b, 5); i > 0; i--) {
            var m = mark(b);
            var owner = b.readUUID();
            var d = dimension(b);
            int id = b.readInt();
            require(id >= 0);
            marks.add(new MarkDto(m, owner, d, id, b.readUUID()));
        }
        List<PingDto> pings = new ArrayList<>();
        for (int i = bounded(b, 16); i > 0; i--) {
            var sender = b.readUUID();
            var label = new MarkerBoard.Label(b.readUtf(256), b.readBoolean());
            var k = PingKind.values()[bounded(b, PingKind.values().length - 1)];
            var s = symbol(b);
            var d = dimension(b);
            int id = b.readInt();
            double x = b.readDouble(), y = b.readDouble(), z = b.readDouble();
            validate(k, s, id, x, y, z);
            pings.add(new PingDto(sender, label, k, s, d, id, x, y, z, bounded(b, 6000)));
        }
        return new SyncMarkersS2C(marks, pings);
    }
}
