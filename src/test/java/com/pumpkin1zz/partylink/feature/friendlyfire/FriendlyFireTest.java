package com.pumpkin1zz.partylink.feature.friendlyfire;

import static org.junit.jupiter.api.Assertions.*;

import com.pumpkin1zz.partylink.api.view.PartyView;
import com.pumpkin1zz.partylink.core.model.*;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;

import org.junit.jupiter.api.Test;

import java.util.*;

class FriendlyFireTest {
    @Test
    void symmetricOwners() {
        var a = UUID.randomUUID();
        var b = UUID.randomUUID();
        var party =
                PartyView.of(
                        new PartySnapshot(
                                new PartyId(UUID.randomUUID()),
                                a,
                                List.of(
                                        new PartyMemberRecord(a, "Dev", 0),
                                        new PartyMemberRecord(b, "Partner", 1))));
        for (var owner : List.of(a, b)) {
            var other = owner.equals(a) ? b : a;
            assertTrue(
                    FriendlyFirePolicy.blocks(owner, other, id -> Optional.of(party), id -> false));
            assertFalse(
                    FriendlyFirePolicy.blocks(owner, other, id -> Optional.of(party), id -> true));
            assertFalse(
                    FriendlyFirePolicy.blocks(
                            owner, UUID.randomUUID(), id -> Optional.of(party), id -> false));
            for (UUID target : new UUID[] {owner, null}) {
                assertFalse(
                        FriendlyFirePolicy.blocks(
                                owner, target, id -> Optional.of(party), id -> false));
                assertFalse(
                        FriendlyFirePolicy.blocks(
                                target, owner, id -> Optional.of(party), id -> false));
            }
        }
    }

    @Test
    void potionExclusions() {
        assertTrue(FriendlyFirePolicy.bypass(true, false));
        assertTrue(FriendlyFirePolicy.bypass(false, true));
        assertFalse(FriendlyFirePolicy.bypass(false, false));
    }

    @Test
    void defaultSnapshotAndDisband() {
        var data = new FriendlyFireSavedData();
        var a = UUID.randomUUID();
        var b = UUID.randomUUID();
        assertTrue(data.allowed(a, true));
        assertFalse(data.allowed(a, false));
        data.set(a, false);
        data.set(b, true);
        assertTrue(data.isDirty());
        var copy = FriendlyFireSavedData.CODEC.parse(NbtOps.INSTANCE,
                FriendlyFireSavedData.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow()).getOrThrow();
        assertFalse(copy.allowed(a, true));
        assertTrue(copy.allowed(b, false));
        copy.remove(a);
        assertTrue(copy.allowed(a, true));
        assertTrue(copy.isDirty());
    }

    @Test
    void invalidData() {
        var tag = new CompoundTag();
        assertThrows(IllegalArgumentException.class, () -> FriendlyFireSavedData.CODEC.parse(NbtOps.INSTANCE, tag));
        tag.putInt("schemaVersion", 1);
        var rules = new CompoundTag();
        tag.put("rules", rules);
        rules.putByte(UUID.randomUUID().toString(), (byte) 2);
        assertThrows(IllegalArgumentException.class, () -> FriendlyFireSavedData.CODEC.parse(NbtOps.INSTANCE, tag));
        tag.put("rules", new CompoundTag());
        tag.getCompound("rules").orElseThrow().putBoolean("broken", false);
        assertThrows(IllegalArgumentException.class, () -> FriendlyFireSavedData.CODEC.parse(NbtOps.INSTANCE, tag));
    }
}
