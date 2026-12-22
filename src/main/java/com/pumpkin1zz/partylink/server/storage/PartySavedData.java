package com.pumpkin1zz.partylink.server.storage;

import com.pumpkin1zz.partylink.core.model.*;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.*;

/**
 * 只保留不可变档案副本，存档序列化不会访问会话邀请与在线遥测。
 */
public final class PartySavedData extends SavedData {
    public static final Factory<PartySavedData> FACTORY =
            new Factory<>(PartySavedData::new, PartySavedData::load);
    private List<PartySnapshot> parties = List.of();

    public List<PartySnapshot> parties() {
        return parties;
    }

    public void replace(Collection<PartySnapshot> next) {
        parties = List.copyOf(next);
        setDirty();
    }

    private static ListTag list(CompoundTag tag, String key) {
        if (!(tag.get(key) instanceof ListTag values)
                || (!values.isEmpty() && values.getElementType() != Tag.TAG_COMPOUND)) {
            throw new IllegalArgumentException("无效列表 " + key);
        }
        return values;
    }

    /**
     * 只接受当前版本的结构与合法成员档案。跨队唯一性和队长归属在重建领域索引时统一验证。
     */
    private static PartySavedData load(CompoundTag root, HolderLookup.Provider registries) {
        if (root.getInt("schemaVersion") != 1) {
            throw new IllegalArgumentException("未知队伍存档版本");
        }
        var data = new PartySavedData();
        var parties = new ArrayList<PartySnapshot>();
        for (var entry : list(root, "parties")) {
            var tag = (CompoundTag) entry;
            var members = new ArrayList<PartyMemberRecord>();
            for (var item : list(tag, "members")) {
                var m = (CompoundTag) item;
                String name = m.getString("lastKnownName");
                if (name.isBlank()
                        || name.length() > 16
                        || !m.contains("joinedOrder", Tag.TAG_INT)
                        || members.size() >= 16) {
                    throw new IllegalArgumentException("无效队员档案");
                }
                members.add(
                        new PartyMemberRecord(
                                m.getUUID("playerId"), name, m.getInt("joinedOrder")));
            }
            parties.add(
                    new PartySnapshot(
                            new PartyId(tag.getUUID("partyId")), tag.getUUID("leaderId"), members));
        }
        data.parties = List.copyOf(parties);
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        root.putInt("schemaVersion", 1);
        var all = new ListTag();
        for (var p : parties) {
            var tag = new CompoundTag();
            tag.putUUID("partyId", p.partyId().value());
            tag.putUUID("leaderId", p.leaderId());
            var members = new ListTag();
            for (var m : p.members()) {
                var item = new CompoundTag();
                item.putUUID("playerId", m.playerId());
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
