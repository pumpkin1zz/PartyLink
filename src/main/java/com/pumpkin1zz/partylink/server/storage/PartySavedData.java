package com.pumpkin1zz.partylink.server.storage;

import com.pumpkin1zz.partylink.core.model.*;

import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.*;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.*;

/**
 * 只保留不可变档案副本，存档序列化不会访问会话邀请与在线遥测。
 */
public final class PartySavedData extends SavedData {
    public static final Codec<PartySavedData> CODEC = CompoundTag.CODEC.xmap(PartySavedData::load, PartySavedData::save);
    public static final SavedDataType<PartySavedData> TYPE =
            new SavedDataType<>(Identifier.parse("rps:parties"), PartySavedData::new, CODEC);
    private List<PartySnapshot> parties = List.of();

    public List<PartySnapshot> parties() {
        return parties;
    }

    public void replace(Collection<PartySnapshot> next) {
        parties = List.copyOf(next);
        setDirty();
    }

    private static UUID uuid(CompoundTag tag, String key) {
        return tag.read(key, UUIDUtil.CODEC).orElseThrow(() -> new IllegalArgumentException(key));
    }

    private static ListTag list(CompoundTag tag, String key) {
        if (!(tag.get(key) instanceof ListTag values)
                || values.stream().anyMatch(item -> !(item instanceof CompoundTag))) {
            throw new IllegalArgumentException("无效列表 " + key);
        }
        return values;
    }

    /**
     * 只接受当前版本的结构与合法成员档案。跨队唯一性和队长归属在重建领域索引时统一验证。
     */
    private static PartySavedData load(CompoundTag root) {
        if (!(root.get("schemaVersion") instanceof IntTag version) || version.intValue() != 1) {
            throw new IllegalArgumentException("未知队伍存档版本");
        }
        var data = new PartySavedData();
        var parties = new ArrayList<PartySnapshot>();
        for (var entry : list(root, "parties")) {
            var tag = (CompoundTag) entry;
            var members = new ArrayList<PartyMemberRecord>();
            for (var item : list(tag, "members")) {
                var m = (CompoundTag) item;
                String name = m.getStringOr("lastKnownName", "");
                if (name.isBlank()
                        || name.length() > 16
                        || !(m.get("joinedOrder") instanceof IntTag order)
                        || members.size() >= 16) {
                    throw new IllegalArgumentException("无效队员档案");
                }
                members.add(new PartyMemberRecord(uuid(m, "playerId"), name, order.intValue()));
            }
            parties.add(
                    new PartySnapshot(
                            new PartyId(uuid(tag, "partyId")), uuid(tag, "leaderId"), members));
        }
        data.parties = List.copyOf(parties);
        return data;
    }

    private CompoundTag save() {
        var root = new CompoundTag();
        root.putInt("schemaVersion", 1);
        var all = new ListTag();
        for (var p : parties) {
            var tag = new CompoundTag();
            tag.store("partyId", UUIDUtil.CODEC, p.partyId().value());
            tag.store("leaderId", UUIDUtil.CODEC, p.leaderId());
            var members = new ListTag();
            for (var m : p.members()) {
                var item = new CompoundTag();
                item.store("playerId", UUIDUtil.CODEC, m.playerId());
                item.putString("lastKnownName", m.lastKnownName());
                item.putInt("joinedOrder", m.joinedOrder());
                members.add(item);
            }
            tag.put("members", members);
            all.add(tag);
        }
        root.put("parties", all);
        return root;
    }
}
