# 附属单位 HUD（宠物 / 召唤物 / 随从）

PartyLink 本身不内置具体宠物模组的逻辑，而是开放了一套通用挂载接口：只要把要显示的实体（不需要原版驯服关系）、资源条和头像传进来，PartyLink 就会把它挂在对应队员下方渲染出来，并完整复用全部内置与自定义资源条渲染器。

![可复活阵亡单行与附属单位效果](/images/hud-revivable-dead.png)

## 1. 三种挂载方式怎么选

| 入口方法 | 适合的场景 | 生命周期与头像特性 |
| --- | --- | --- |
| `PartyApi.attachSubUnit(server, owner, entity, sample)` | **手动挂一只实体**（召唤物生成、随从绑定时顺手挂上去） | 持有实体弱引用，**自动填充默认生物头像**，跨维度同 `UUID` 自动续接；实体彻底移出世界或 `sample` 返回 `null` 时自动摘除 |
| `PartyApi.attachSubUnit(server, owner, unitId, supplier)` | **手动挂一只逻辑随从 / 可复活宠物**（实体死后可能从世界消失，但 HUD 要保留「等待复活」） | 持续有效，直到手动 `detachSubUnit`、`supplier` 返回 `null` 或返回 `alive(false).revivable(false)` |
| `PartyApi.registerSubUnitProvider(provider)` | **不想手动挂摘**（你的模组本身已经维护了一份“玩家当前随从名单”） | 模组启动时注册一次，PartyLink 每次同步 HUD 时主动把玩家传给你问「现在有哪些随从」，直接返回列表就行；如果同一只随从既用 `attachSubUnit` 挂过又在列表里返回（相同 UUID），不会画两遍，以 `attachSubUnit` 的为准 |

## 2. `SubUnitSnapshot.Builder` 字段说明

通过 `SubUnitSnapshot.builder(UUID id, String name, ResourceLocation dimension)` 构建单次快照：

| 方法 | 默认值 | 说明 |
| --- | --- | --- |
| `.alive(boolean)` | `true` | 是否存活 |
| `.revivable(boolean)` | `false` | 死亡后是否保留「等待复活」 |
| `.bar(ResourceBarData)` | 空 | 可多次添加；复用 `ResourceBarData.health/shield/hunger/armor` 或任意自定义条 |
| `.portrait(@Nullable ResourceLocation)` | `null` | 指定自定义头像（支持 2D GUI 精灵或 `MemberPortraitRenderer`）；**留空则自动用生物模型截取正脸当头像** |
| `.entityAvatar(EntityAvatarRef)` | `null` | 传 `Entity` 挂载时会自动填好；用 `UUID` 或 `SubUnitProvider` 时如需默认生物头像，则手动传入 `new EntityAvatarRef(entity.getId(), BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()))` |
| `.badge(@Nullable ResourceLocation)` | `null` | 附属单位专属小徽章（GUI 精灵） |
| `.effect(EffectData)` | 空 | 状态效果图标（最多 12 个；`ticks = -1` 表示无限时长） |

## 3. 死亡分流：`revivable(false)` 与 `revivable(true)`

- **`revivable(false)`（默认，适合普通召唤物）**：一旦 `alive(false)`，自动从列表移除，不留残余行。
- **`revivable(true)`（适合可复活宠物 / 随从）**：
  - `alive(false)` 时自动折叠为**单行骷髅前景 +「等待复活」**，不再渲染空血槽和空资源条。
  - 复活后只要继续使用**同一个 `UUID`** 并恢复 `alive(true)`，HUD 会自动恢复正常显示；真正解绑时调用 `PartyApi.detachSubUnit(server, owner, unitId)`。

> 注意：如果宠物死亡后实体会从世界彻底移除（`entity.isRemoved() == true`），`attachSubUnit(server, owner, Entity, ...)` 会因为实体消失而自动解绑。要跨死亡持续保留「等待复活」，请用 **`attachSubUnit(server, owner, UUID, Supplier)`** 或 **`registerSubUnitProvider`**。

## 4. 完整示例

### 示例一：普通召唤物（死亡自动消失 + 默认生物头像）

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
                    // 不设 revivable(true) -> 死亡后直接移除
                    // 不设 portrait(...) -> 自动截取该生物正脸当头像
                    .bar(ResourceBarData.health(living.getHealth(), living.getMaxHealth()))
                    .bar(new ResourceBarData(ENERGY_ID, 60f, 100f, 0x38bdf8, 0))
                    .build();
        });
    }
}
```

### 示例二：可复活宠物（死亡保留单行，复活同 UUID 恢复）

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
                return null; // 已放生或解绑，自动摘除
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

## 5. 默认生物头像怎么画出来的（以及远距离处理）

玩家皮肤的脸固定在贴图同一块像素里，所以可以直接切 2D 图；但狼、铁傀儡以及各种模组生物没有统一贴图布局。因此当你留空 `portrait` 时，PartyLink 会直接借用物品栏渲染实体的机制，把生物模型摆正、自动对准头部位置裁进小头像框里——**不用专门画 2D 图标也能兼容任意模组生物**（如果你自己画了 2D 图标，传 `portrait(...)` 就会改用你的图）。

- **生物在客户端视野内**：直接用 `EntityAvatarRef.entityId()` 截取实时实体的正脸（穿了装备、染了色都能看到）。
- **生物跑太远或跨维度**：客户端自动按 `EntityAvatarRef.entityType()` 生成默认展示实例来截正脸，头像不会变空白。
- **随主人显隐**：当主人被客户端隐藏（例如关掉 `showSelf` 或主人离线且不显示离线队员）时，名下的附属单位会一起隐藏。
