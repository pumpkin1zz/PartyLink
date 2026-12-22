package com.pumpkin1zz.partylink.network;

import com.pumpkin1zz.partylink.core.model.*;
import com.pumpkin1zz.partylink.network.dto.*;
import com.pumpkin1zz.partylink.network.dto.TelemetryDto.*;

import io.netty.handler.codec.DecoderException;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.*;
import java.util.function.Function;

/**
 * 所有变长集合先验长再分配。即使整合服直传对象，也不依赖编解码修改数据。
 */
public final class PartyWire {
    private static void check(boolean value) {
        if (!value) {
            throw new DecoderException("无效的 PartyLink 数据");
        }
    }

    public static boolean flag(FriendlyByteBuf b) {
        int value = b.readUnsignedByte();
        check(value <= 1);
        return value == 1;
    }

    public static int range(FriendlyByteBuf b, int min, int max) {
        int n = b.readVarInt();
        check(n >= min && n <= max);
        return n;
    }

    private static float number(FriendlyByteBuf b, boolean positive) {
        float value = b.readFloat();
        check(Float.isFinite(value) && (positive ? value > 0 : value >= 0));
        return value;
    }

    private static ResourceLocation resource(FriendlyByteBuf b) {
        var id = ResourceLocation.tryParse(b.readUtf(256));
        check(id != null);
        return id;
    }

    private static String name(FriendlyByteBuf b) {
        var n = b.readUtf(16);
        check(!n.isBlank());
        return n;
    }

    public static <T> List<T> list(
            FriendlyByteBuf b, int limit, Function<FriendlyByteBuf, T> read) {
        int size = range(b, 0, limit);
        var result = new ArrayList<T>(size);
        for (int i = 0; i < size; i++) {
            result.add(read.apply(b));
        }
        return List.copyOf(result);
    }

    public static void writeParty(FriendlyByteBuf b, PartySnapshot party) {
        b.writeUUID(party.partyId().value()).writeUUID(party.leaderId());
        b.writeCollection(
                party.members(),
                (buf, m) ->
                        buf.writeUUID(m.playerId())
                                .writeUtf(m.lastKnownName(), 16)
                                .writeVarInt(m.joinedOrder()));
    }

    public static PartySnapshot readParty(FriendlyByteBuf b) {
        var id = new PartyId(b.readUUID());
        var leader = b.readUUID();
        var members =
                list(
                        b,
                        16,
                        buf ->
                                new PartyMemberRecord(
                                        buf.readUUID(),
                                        name(buf),
                                        range(buf, 0, Integer.MAX_VALUE)));
        var ids = new HashSet<UUID>();
        int last = -1;
        for (var m : members) {
            check(ids.add(m.playerId()) && m.joinedOrder() > last);
            last = m.joinedOrder();
        }
        check(ids.contains(leader));
        return new PartySnapshot(id, leader, members);
    }

    public static void writeInvite(FriendlyByteBuf b, InviteDto i) {
        b.writeUUID(i.id().value()).writeUtf(i.leader(), 16).writeLong(i.remainingMillis());
    }

    public static InviteDto readInvite(FriendlyByteBuf b) {
        var i = new InviteDto(new PartyId(b.readUUID()), name(b), b.readLong());
        check(i.remainingMillis() > 0 && i.remainingMillis() <= 3600000);
        return i;
    }

    public static void writeTelemetry(FriendlyByteBuf b, TelemetryDto t) {
        b.writeUUID(t.id());
        b.writeFloat(t.hp());
        b.writeFloat(t.max());
        b.writeFloat(t.shield());
        b.writeBoolean(t.alive());
        b.writeVarInt(t.food());
        b.writeVarInt(t.armor());
        b.writeUtf(t.dimension().toString(), 256);
        b.writeInt(t.x());
        b.writeInt(t.y());
        b.writeInt(t.z());
        b.writeCollection(
                t.effects(),
                (buf, e) ->
                        buf.writeUtf(e.id().toString(), 256)
                                .writeVarInt(e.amplifier())
                                .writeVarInt(e.ticks())
                                .writeBoolean(e.harmful()));
        b.writeCollection(
                t.bars(),
                (buf, r) -> {
                    buf.writeUtf(r.id().toString(), 256);
                    buf.writeFloat(r.current());
                    buf.writeFloat(r.max());
                    buf.writeInt(r.color());
                });
        b.writeOptional(t.badge(), (buf, id) -> buf.writeUtf(id.toString(), 256));
    }

    public static List<TelemetryDto> telemetries(FriendlyByteBuf b) {
        var ids = new HashSet<UUID>();
        return list(
                b,
                16,
                buf -> {
                    var id = buf.readUUID();
                    check(ids.add(id));
                    return new TelemetryDto(
                            id,
                            number(buf, false),
                            number(buf, true),
                            number(buf, false),
                            flag(buf),
                            Math.clamp(buf.readVarInt(), 0, 20),
                            Math.clamp(buf.readVarInt(), 0, 30),
                            resource(buf),
                            buf.readInt(),
                            buf.readInt(),
                            buf.readInt(),
                            list(
                                    buf,
                                    12,
                                    f ->
                                            new Effect(
                                                    resource(f),
                                                    range(f, 0, 255),
                                                    range(f, -1, Integer.MAX_VALUE),
                                                    flag(f))),
                            list(
                                    buf,
                                    2,
                                    f ->
                                            new Bar(
                                                    resource(f),
                                                    number(f, false),
                                                    number(f, true),
                                                    f.readInt())),
                            flag(buf) ? Optional.of(resource(buf)) : Optional.empty());
                });
    }
}
