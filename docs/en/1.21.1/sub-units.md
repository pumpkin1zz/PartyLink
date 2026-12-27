# Sub-Unit HUD (Pets, Summons & Companions)

PartyLink does not hardcode any specific pet mod. Instead, it exposes an open **Sub-Unit API** so your mod can mount any entity (without requiring vanilla taming) or logical companion beneath a party member, reusing all built-in and custom bar renderers.

![Client bar order override and revivable dead row](/images/hud-revivable-dead.png)

## 1. Choosing a Mounting Entry Point

| Entry Point | Best For | Lifecycle & Portrait Behavior |
| --- | --- | --- |
| `PartyApi.attachSubUnit(server, owner, entity, sample)` | **Mount one entity manually** (when a summon spawns or a companion is bound) | Holds a weak reference, **fills the default mob portrait automatically**, follows the entity across dimensions by `UUID`, and auto-detaches when removed from the world or when `sample` returns `null` |
| `PartyApi.attachSubUnit(server, owner, unitId, supplier)` | **Mount one logical / revivable companion** that may leave the world while waiting to revive | Stays mounted until `detachSubUnit`, `supplier` returning `null`, or `alive(false).revivable(false)` |
| `PartyApi.registerSubUnitProvider(provider)` | **Skip manual mount/unmount** when your mod already tracks a list of each player's active companions | Register once at startup; PartyLink asks your callback for the player's current sub-units on every HUD sync. If the same `UUID` is also mounted via `attachSubUnit`, it is shown only once (`attachSubUnit` takes precedence) |

## 2. `SubUnitSnapshot.Builder` Fields

Create snapshots with `SubUnitSnapshot.builder(UUID id, String name, ResourceLocation dimension)`:

| Method | Default | Description |
| --- | --- | --- |
| `.alive(boolean)` | `true` | Whether the unit is alive |
| `.revivable(boolean)` | `false` | Whether to keep a dead row waiting for revival |
| `.bar(ResourceBarData)` | Empty | Add built-in (`ResourceBarData.health/shield/hunger/armor`) or custom resource bars |
| `.portrait(@Nullable ResourceLocation)` | `null` | Custom portrait ID (2D GUI sprite or `MemberPortraitRenderer`); **leave unset to automatically frame the mob's face** |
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

### Example A: Temporary Summon (Auto-Removes on Death + Default Mob Portrait)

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

## 5. How Default Mob Portraits Work (and Out-of-Range Fallback)

Player skins always place the face at fixed pixels, so a 2D texture crop works for players — but wolves, iron golems, and custom modded mobs all have different UV layouts and models. When you leave `portrait` unset, PartyLink renders the mob's model facing forward and frames its head inside the portrait box (similar to inventory entity rendering), so **any modded mob works without drawing a 2D icon**. Pass `portrait(...)` whenever you prefer your own 2D sprite or custom renderer.

- **In client tracking range**: PartyLink frames the live entity directly via `EntityAvatarRef.entityId()` (preserving armor, dye color, and appearance).
- **Out of range or in another dimension**: PartyLink creates a lightweight preview instance from `EntityAvatarRef.entityType()` so the portrait never turns blank.
- **Follows owner visibility**: Sub-units automatically hide whenever their owner row is hidden by client config (such as `showSelf = false` or hidden offline members).
