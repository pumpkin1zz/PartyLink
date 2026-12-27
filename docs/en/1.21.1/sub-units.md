# Sub-Unit HUD (Pets, Summons & Companions)

PartyLink does not hardcode any specific pet mod. Instead, it exposes an open **Sub-Unit API** so your mod can mount any entity (without requiring vanilla taming) or logical companion beneath a party member, reusing all built-in and custom bar renderers.

![Client bar order override and revivable dead row](/images/hud-revivable-dead.png)

## 1. Choosing a Mounting Entry Point

| Entry Point | Best For | Lifecycle & Portrait Behavior |
| --- | --- | --- |
| `PartyApi.attachSubUnit(server, owner, entity, sample)` | **Event-driven entity mounting** (summons, companions) | Holds a weak reference, **fills the 3D `EntityAvatarRef` automatically**, follows the entity across dimensions by `UUID`, and auto-detaches when removed from the world or when `sample` returns `null` |
| `PartyApi.attachSubUnit(server, owner, unitId, supplier)` | **Logical or revivable companions** that may leave the world while waiting to revive | Stays mounted until `detachSubUnit`, `supplier` returning `null`, or `alive(false).revivable(false)` |
| `PartyApi.registerSubUnitProvider(provider)` | **Polling a dynamic list** stored on the player | Called each sync tick via `sample(ServerPlayer owner)`; deduplicated by `UUID` (`attachSubUnit` wins on conflict) |

## 2. `SubUnitSnapshot.Builder` Fields

Create snapshots with `SubUnitSnapshot.builder(UUID id, String name, ResourceLocation dimension)`:

| Method | Default | Description |
| --- | --- | --- |
| `.alive(boolean)` | `true` | Whether the unit is alive |
| `.revivable(boolean)` | `false` | Whether to keep a dead row waiting for revival |
| `.bar(ResourceBarData)` | Empty | Add built-in (`ResourceBarData.health/shield/hunger/armor`) or custom resource bars |
| `.portrait(@Nullable ResourceLocation)` | `null` | Custom portrait ID (renderer or GUI sprite); **leave unset for an automatic 3D mob portrait** |
| `.entityAvatar(EntityAvatarRef)` | `null` | Filled automatically for `Entity` mounts; set manually for `UUID` / `SubUnitProvider` mounts via `new EntityAvatarRef(entity.getId(), BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()))` |
| `.badge(@Nullable ResourceLocation)` | `null` | Optional GUI sprite badge |
| `.effect(EffectData)` | Empty | Status effects (up to 12; `ticks = -1` for infinite) |

## 3. Death Handling (`revivable`)

- **`revivable(false)` (default, for temporary summons)**: Once `alive(false)`, the unit is automatically removed from the HUD with no leftover dead row.
- **`revivable(true)` (for revivable pets/companions)**:
  - While `alive(false)`, the HUD collapses into a single compact row with a skull icon and "Awaiting Respawn" (no empty bars).
  - When revived, emit `alive(true)` using the **same `UUID`** to restore the full row; call `PartyApi.detachSubUnit(server, owner, unitId)` when permanently dismissed.

> Note: If a dead entity is removed from the Minecraft world (`entity.isRemoved() == true`), an `Entity` mount detaches automatically. For companions that should remain visible as "Awaiting Respawn" after entity removal, use **`attachSubUnit(server, owner, UUID, Supplier)`** or **`registerSubUnitProvider`**.

## 4. Examples

### Example A: Temporary Summon (Auto-Removes on Death + Auto 3D Portrait)

```java
import com.pumpkin1zz.partylink.api.PartyApi;
import com.pumpkin1zz.partylink.api.telemetry.ResourceBarData;
import com.pumpkin1zz.partylink.api.telemetry.SubUnitSnapshot;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

public final class SummonMountExample {
    private static final ResourceLocation ENERGY_ID =
            ResourceLocation.fromNamespaceAndPath("examplemod", "summon_energy");

    public static void onSummonSpawned(ServerPlayer owner, LivingEntity summon) {
        PartyApi.attachSubUnit(owner.server, owner.getUUID(), summon, entity -> {
            if (!(entity instanceof LivingEntity living)) {
                return null;
            }
            return SubUnitSnapshot.builder(
                            living.getUUID(),
                            living.getDisplayName().getString(),
                            living.level().dimension().location()
                    )
                    .alive(living.isAlive())
                    .bar(ResourceBarData.health(living.getHealth(), living.getMaxHealth()))
                    .bar(new ResourceBarData(ENERGY_ID, 60f, 100f, 0x38bdf8, 0))
                    .build();
        });
    }
}
```

### Example B: Revivable Pet (Compact Dead Row + Seamless Revival)

```java
import com.pumpkin1zz.partylink.api.PartyApi;
import com.pumpkin1zz.partylink.api.telemetry.EntityAvatarRef;
import com.pumpkin1zz.partylink.api.telemetry.ResourceBarData;
import com.pumpkin1zz.partylink.api.telemetry.SubUnitSnapshot;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import java.util.UUID;

public final class RevivablePetExample {
    public static void bindPet(ServerPlayer owner, UUID petRecordId, MyPetStorage storage) {
        var server = owner.server;

        PartyApi.attachSubUnit(server, owner.getUUID(), petRecordId, () -> {
            MyPetRecord pet = storage.find(petRecordId);
            if (pet == null) {
                return null;
            }

            LivingEntity liveEntity = pet.findLoadedEntity(server);
            var builder = SubUnitSnapshot.builder(petRecordId, pet.name(), pet.dimensionId())
                    .revivable(true)
                    .alive(liveEntity != null && liveEntity.isAlive());

            if (liveEntity != null && liveEntity.isAlive()) {
                builder.entityAvatar(new EntityAvatarRef(
                                liveEntity.getId(),
                                BuiltInRegistries.ENTITY_TYPE.getKey(liveEntity.getType())))
                        .bar(ResourceBarData.health(liveEntity.getHealth(), liveEntity.getMaxHealth()))
                        .bar(ResourceBarData.armor(liveEntity.getArmorValue()));
            }
            return builder.build();
        });
    }

    public static void unbindPet(ServerPlayer owner, UUID petRecordId) {
        PartyApi.detachSubUnit(owner.server, owner.getUUID(), petRecordId);
    }
}
```

## 5. Out-of-Range 3D Portrait Fallback

- When the entity is tracked on the client, PartyLink renders the live entity directly via `EntityAvatarRef.entityId()`.
- When out of tracking range or in another dimension, PartyLink renders a lightweight preview instance from `EntityAvatarRef.entityType()`.
- Sub-units automatically hide whenever their owner row is hidden by client config (such as `showSelf = false` or hidden offline members).
