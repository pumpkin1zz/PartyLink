package com.pumpkin1zz.partylink.server.storage;

import net.minecraft.SharedConstants;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;

public final class PartyStorage {
    public static <T extends SavedData> T open(MinecraftServer server, SavedDataType<T> type) {
        var storage = server.getDataStorage();
        var current = storage.get(type);
        if (current != null) return current;

        var folder = server.getWorldPath(LevelResource.DATA);
        var path = type.id().withSuffix(".dat").resolveAgainst(folder);
        if (Files.exists(path)) throw new IllegalStateException("无法读取 " + path);
        var legacy = folder.resolve("rps_" + type.id().getPath() + ".dat");
        if (!Files.exists(legacy)) return storage.computeIfAbsent(type);
        try {
            var tag = storage.readTagFromDisk(legacy, null, SharedConstants.getCurrentVersion().dataVersion().version());
            var data = type.codecFactory().create(null).parse(NbtOps.INSTANCE, tag.getCompound("data").orElseThrow()).getOrThrow();
            storage.set(type, data);
            return data;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
