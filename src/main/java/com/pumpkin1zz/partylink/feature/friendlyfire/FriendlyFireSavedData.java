package com.pumpkin1zz.partylink.feature.friendlyfire;

import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.nbt.*;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.*;

/**
 * 建队时固定当时的默认值。旧队没有记录时才随配置变化，显式禁止与缺省必须区分。
 */
public final class FriendlyFireSavedData extends SavedData {
    public static final Codec<FriendlyFireSavedData> CODEC = CompoundTag.CODEC.xmap(FriendlyFireSavedData::load, FriendlyFireSavedData::save);
    public static final SavedDataType<FriendlyFireSavedData> TYPE =
            new SavedDataType<>(Identifier.parse("rps:friendly_fire"), FriendlyFireSavedData::new, CODEC);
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

    private static FriendlyFireSavedData load(CompoundTag root) {
        if (!(root.get("schemaVersion") instanceof IntTag version) || version.intValue() != 1) {
            throw new IllegalArgumentException("未知友伤存档版本");
        }
        if (!(root.get("rules") instanceof CompoundTag values)) {
            throw new IllegalArgumentException("缺少友伤规则表");
        }
        var data = new FriendlyFireSavedData();
        for (String key : values.keySet()) {
            UUID id = UUID.fromString(key);
            if (!id.toString().equals(key)
                    || !(values.get(key) instanceof ByteTag value)
                    || (value.byteValue() != 0 && value.byteValue() != 1)) {
                throw new IllegalArgumentException("非法友伤记录 " + key);
            }
            data.rules.put(id, value.byteValue() == 1);
        }
        return data;
    }

    private CompoundTag save() {
        var root = new CompoundTag();
        root.putInt("schemaVersion", 1);
        var values = new CompoundTag();
        rules.forEach((id, value) -> values.putBoolean(id.toString(), value));
        root.put("rules", values);
        return root;
    }
}
