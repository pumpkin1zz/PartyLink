package com.pumpkin1zz.partylink.server.storage;

import com.pumpkin1zz.partylink.core.model.PartyId;
import com.pumpkin1zz.partylink.core.model.PartyMemberRecord;
import com.pumpkin1zz.partylink.core.model.PartySnapshot;

import net.minecraft.nbt.*;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PartySavedDataTest {
    private final UUID leader = UUID.randomUUID();
    private final PartySnapshot party = new PartySnapshot(new PartyId(UUID.randomUUID()), leader,
            List.of(new PartyMemberRecord(leader, "Dev", 0)));

    private CompoundTag encode() {
        var data = new PartySavedData();
        data.replace(List.of(party));
        return (CompoundTag) PartySavedData.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
    }

    private PartySavedData decode(CompoundTag tag) {
        return PartySavedData.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
    }

    @Test
    void versionOneRoundTrip() {
        var tag = encode();
        assertEquals(1, tag.getInt("schemaVersion").orElseThrow());
        assertEquals(List.of(party), decode(tag).parties());
    }

    @Test
    void rejectsMissingOrInvalidVersion() {
        var tag = encode();
        tag.remove("schemaVersion");
        assertThrows(IllegalArgumentException.class, () -> decode(tag));
        tag.putInt("schemaVersion", 2);
        assertThrows(IllegalArgumentException.class, () -> decode(tag));
        tag.putByte("schemaVersion", (byte) 1);
        assertThrows(IllegalArgumentException.class, () -> decode(tag));
    }

    @Test
    void rejectsMalformedParties() {
        var tag = encode();
        tag.remove("parties");
        assertThrows(IllegalArgumentException.class, () -> decode(tag));
        var entries = new ListTag();
        entries.add(IntTag.valueOf(1));
        tag.put("parties", entries);
        assertThrows(IllegalArgumentException.class, () -> decode(tag));
    }

    @Test
    void rejectsInvalidMemberFields() {
        for (String field : List.of("playerId", "lastKnownName", "joinedOrder")) {
            var tag = encode();
            var entry = (CompoundTag) tag.getList("parties").orElseThrow().getFirst();
            var member = (CompoundTag) entry.getList("members").orElseThrow().getFirst();
            member.putString(field, " ");
            assertThrows(IllegalArgumentException.class, () -> decode(tag));
        }
    }
}
