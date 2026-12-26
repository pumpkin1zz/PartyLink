package com.pumpkin1zz.partylink.server.telemetry;

import com.pumpkin1zz.partylink.api.telemetry.*;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;

import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.*;

public final class SubUnitMountTable {
    private final Map<UUID, Map<UUID, Supplier<SubUnitSnapshot>>> owners = new HashMap<>();

    public void attach(UUID owner, UUID id, Supplier<SubUnitSnapshot> sampler) {
        owners.computeIfAbsent(owner, k -> new LinkedHashMap<>()).put(id, sampler);
    }

    public void attach(MinecraftServer server, UUID owner, Entity entity, Function<Entity, SubUnitSnapshot> sampler) {
        UUID id = entity.getUUID();
        attach(owner, id, new EntityMount(server, id, new WeakReference<>(entity), sampler));
    }

    public void detach(UUID owner, UUID id) {
        var units = owners.get(owner);
        if (units != null) {
            units.remove(id);
            if (units.isEmpty()) owners.remove(owner);
        }
    }

    List<SubUnitSnapshot> sample(UUID owner) {
        var units = owners.get(owner);
        if (units == null) return List.of();
        var result = new ArrayList<SubUnitSnapshot>();
        units.entrySet().removeIf(entry -> {
            var unit = entry.getValue().get();
            if (unit == null || !unit.alive() && !unit.revivable()) return true;
            if (entry.getKey().equals(unit.id())) result.add(unit);
            return false;
        });
        if (units.isEmpty()) owners.remove(owner);
        return result;
    }

    static final class EntityMount implements Supplier<SubUnitSnapshot> {
        private final MinecraftServer server;
        private final UUID id;
        private WeakReference<Entity> reference;
        private final Function<Entity, SubUnitSnapshot> sampler;

        EntityMount(MinecraftServer server, UUID id, WeakReference<Entity> reference,
                Function<Entity, SubUnitSnapshot> sampler) {
            this.server = server;
            this.id = id;
            this.reference = reference;
            this.sampler = sampler;
        }

        public SubUnitSnapshot get() {
            Entity entity = reference.get();
            if (entity == null) return null;
            if (entity.isRemoved()) {
                if (entity.getRemovalReason() != Entity.RemovalReason.CHANGED_DIMENSION) return null;
                entity = replacement();
                if (entity == null) return null;
                reference = new WeakReference<>(entity);
            }
            var unit = sampler.apply(entity);
            if (unit == null) return null;
            var avatar = new EntityAvatarRef(entity.getId(), BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
            return new SubUnitSnapshot(id, unit.name(), unit.alive(), unit.revivable(), unit.dimension(), Optional.of(avatar),
                    unit.portrait(), unit.badge(), unit.effects(), unit.bars());
        }

        private Entity replacement() {
            for (var level : server.getAllLevels()) {
                var candidate = level.getEntity(id);
                if (candidate != null && !candidate.isRemoved()) return candidate;
            }
            return null;
        }
    }
}
