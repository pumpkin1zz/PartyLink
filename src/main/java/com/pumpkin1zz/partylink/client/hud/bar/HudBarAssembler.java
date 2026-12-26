package com.pumpkin1zz.partylink.client.hud.bar;

import com.pumpkin1zz.partylink.api.client.*;
import com.pumpkin1zz.partylink.api.telemetry.*;
import com.pumpkin1zz.partylink.config.ClientConfig;
import com.pumpkin1zz.partylink.core.BarOrder;
import com.pumpkin1zz.partylink.network.dto.TelemetryDto;

import net.minecraft.resources.ResourceLocation;

import java.util.*;

public final class HudBarAssembler {
    private final HudBarStyle style;
    private final List<HudBarEntry> entries = new ArrayList<>();

    public HudBarAssembler(HudBarStyle style) {
        this.style = style;
    }

    public List<HudBarEntry> player(TelemetryDto data, boolean hunger, boolean armor) {
        if (!style.alive()) return List.of();
        int next = 0;
        for (int slot = 0; slot <= PartyBarIds.BUILT_INS.size(); slot++) {
            while (next < data.bars().size() && data.bars().get(next).slot() == slot) {
                add(data.bars().get(next++));
            }
            switch (slot) {
                case 0 -> add(ResourceBarData.health(data.hp(), data.max()));
                case 1 -> { if (data.shield() > 0) add(ResourceBarData.shield(data.shield())); }
                case 2 -> { if (hunger) add(ResourceBarData.hunger(data.food())); }
                case 3 -> { if (armor && data.armor() > 0) add(ResourceBarData.armor(data.armor())); }
            }
        }
        return ordered();
    }

    public List<HudBarEntry> unit(TelemetryDto.SubUnit unit) {
        if (!style.alive()) return List.of();
        unit.bars().forEach(this::add);
        return ordered();
    }

    private List<HudBarEntry> ordered() {
        var order = ClientConfig.resourceBarOrder.get().stream().map(ResourceLocation::parse).toList();
        return BarOrder.applyOverride(entries, HudBarEntry::id, order);
    }

    private void add(ResourceBarData bar) {
        add(new ResourceBarView(bar.id(), bar.current(), bar.max(), bar.colorRgb()));
    }

    private void add(TelemetryDto.Bar bar) {
        add(new ResourceBarView(bar.id(), bar.current(), bar.max(), bar.color()));
    }

    private void add(ResourceBarView view) {
        var id = view.id();
        var renderer = PartyClientApi.resourceRenderer(id);
        if (renderer.isPresent()) entries.add(new CustomBarEntry(view, renderer.get()));
        else if (id.equals(PartyBarIds.HEALTH)) entries.add(new HealthBarRenderer(view, style));
        else if (id.equals(PartyBarIds.SHIELD)) entries.add(new ShieldBarRenderer(view));
        else if (id.equals(PartyBarIds.HUNGER)) entries.add(new HungerBarRenderer(view, style));
        else if (id.equals(PartyBarIds.ARMOR)) entries.add(new ArmorBarRenderer(view));
        else entries.add(new CustomBarEntry(view, ResourceBarRenderer.solid()));
    }
}
