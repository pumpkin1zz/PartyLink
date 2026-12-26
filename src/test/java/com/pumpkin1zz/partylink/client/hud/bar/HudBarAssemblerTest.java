package com.pumpkin1zz.partylink.client.hud.bar;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pumpkin1zz.partylink.api.telemetry.PartyBarIds;
import com.pumpkin1zz.partylink.network.dto.TelemetryDto;

import net.minecraft.resources.ResourceLocation;

import org.junit.jupiter.api.Test;

import java.util.*;

class HudBarAssemblerTest {
    @Test
    void offlineAndDeadRowsHaveNoBars() {
        var assembler = new HudBarAssembler(new HudBarStyle(false, false, -400, List.of()));
        var id = UUID.randomUUID();
        var dimension = ResourceLocation.parse("test:level");
        var bars = List.of(new TelemetryDto.Bar(PartyBarIds.HEALTH, 0, 20, 0, 0),
                new TelemetryDto.Bar(ResourceLocation.parse("test:mana"), 5, 10, 0, 1));
        var dead = new TelemetryDto(id, 0, 20, 3, false, 12, 8, dimension, 0, 0, 0,
                List.of(), bars, Optional.empty(), Optional.empty(), List.of());
        var unit = new TelemetryDto.SubUnit(id, "Waiting", false, dimension, Optional.empty(),
                Optional.empty(), Optional.empty(), List.of(), bars);
        assertTrue(assembler.player(null, true, true).isEmpty());
        assertTrue(assembler.player(dead, true, true).isEmpty());
        assertTrue(assembler.unit(unit).isEmpty());
    }
}
