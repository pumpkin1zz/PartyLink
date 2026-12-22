package com.pumpkin1zz.partylink.feature.friendlyfire;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.*;

/**
 * 建队时固定当时的默认值。旧队没有记录时才随配置变化，显式禁止与缺省必须区分。
 */
public final class FriendlyFireSavedData extends SavedData {
    public static final Factory<FriendlyFireSavedData> FACTORY =
            new Factory<>(FriendlyFireSavedData::new, FriendlyFireSavedData::load);
    private final Map<UUID, Boolean> rules = new HashMap<>();

    public boolean allowed(UUID id, boolean fallback) {
        return rules.getOrDefault(id, fallback);
    }

    void set(UUID id, boolean allowed) {
        rules.put(id, allowed);
        setDirty();
    }

    void remove(UUID id) {
        if (rules.remove(id) != null) {
            setDirty();
        }
    }

    static FriendlyFireSavedData load(CompoundTag root, HolderLookup.Provider registries) {
        if (!root.contains("schemaVersion", Tag.TAG_INT) || root.getInt("schemaVersion") != 1) {
            throw new IllegalArgumentException("未知友伤存档版本");
        }
        if (!(root.get("rules") instanceof CompoundTag values)) {
            throw new IllegalArgumentException("缺少友伤规则表");
        }
        var data = new FriendlyFireSavedData();
        for (String key : values.getAllKeys()) {
            UUID id = UUID.fromString(key);
            if (!id.toString().equals(key)
                    || !values.contains(key, Tag.TAG_BYTE)
                    || (values.getByte(key) != 0 && values.getByte(key) != 1)) {
                throw new IllegalArgumentException("非法友伤记录 " + key);
            }
            data.rules.put(id, values.getBoolean(key));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        root.putInt("schemaVersion", 1);
        var values = new CompoundTag();
        rules.forEach((id, value) -> values.putBoolean(id.toString(), value));
        root.put("rules", values);
        return root;
    }
}
