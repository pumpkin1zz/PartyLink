package com.pumpkin1zz.partylink.api.telemetry;

import net.minecraft.resources.Identifier;

import org.jetbrains.annotations.Nullable;

import java.util.*;

public record SubUnitSnapshot(UUID id, String name, boolean alive, boolean revivable, Identifier dimension,
        Optional<EntityAvatarRef> entityAvatar, Optional<Identifier> portrait,
        Optional<Identifier> badge, List<EffectData> effects, List<ResourceBarData> bars) {
    public SubUnitSnapshot {
        effects = List.copyOf(effects);
        bars = List.copyOf(bars);
    }

    public static Builder builder(UUID id, String name, Identifier dimension) {
        return new Builder(id, name, dimension);
    }

    public static final class Builder {
        private final UUID id;
        private final String name;
        private final Identifier dimension;
        private boolean alive = true;
        private boolean revivable;
        private EntityAvatarRef avatar;
        private Identifier portrait;
        private Identifier badge;
        private final List<EffectData> effects = new ArrayList<>();
        private final List<ResourceBarData> bars = new ArrayList<>();

        private Builder(UUID id, String name, Identifier dimension) {
            this.id = id;
            this.name = name;
            this.dimension = dimension;
        }

        public Builder alive(boolean value) { alive = value; return this; }
        public Builder revivable(boolean value) { revivable = value; return this; }
        public Builder entityAvatar(EntityAvatarRef value) { avatar = value; return this; }
        public Builder portrait(@Nullable Identifier value) { portrait = value; return this; }
        public Builder badge(@Nullable Identifier value) { badge = value; return this; }
        public Builder effect(EffectData effect) { effects.add(effect); return this; }
        public Builder bar(ResourceBarData bar) { bars.add(bar); return this; }

        public SubUnitSnapshot build() {
            return new SubUnitSnapshot(id, name, alive, revivable, dimension, Optional.ofNullable(avatar),
                    Optional.ofNullable(portrait), Optional.ofNullable(badge), effects, bars);
        }
    }
}
