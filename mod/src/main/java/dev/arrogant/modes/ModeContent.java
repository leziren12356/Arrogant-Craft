package dev.arrogant.modes;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.AddPackFindersEvent;

final class ModeContent {
    private static final String PREFIX = "mod/arrogant_modes:mode_packs/";
    private static final List<String> TECH_MODS = List.of("create", "immersiveengineering",
            "ars_nouveau", "ae2", "enderio", "mekanism", "draconicevolution");
    private static boolean technology;

    private ModeContent() {}

    static void register(IEventBus modBus) {
        technology = TECH_MODS.stream().allMatch(ModList.get()::isLoaded);
        modBus.addListener(ModeContent::addPacks);
        ModeItems.register(modBus);
    }

    private static List<String> packs(PackMode mode) {
        if (mode == PackMode.CLASSIC) return List.of();
        return technology ? List.of(mode.id(), mode.id() + "_tech") : List.of(mode.id());
    }

    private static void addPacks(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.SERVER_DATA) return;
        for (PackMode mode : PackMode.values()) {
            for (String name : packs(mode)) {
                // FEATURE keeps optional packs disabled until the world explicitly selects one.
                event.addPackFinders(ResourceLocation.fromNamespaceAndPath("arrogant_modes", "mode_packs/" + name),
                        PackType.SERVER_DATA, Component.literal("Arrogant Craft / " + name),
                        PackSource.FEATURE, false, Pack.Position.TOP);
            }
        }
    }

    static List<String> selectPacks(Collection<String> selected, Collection<String> available, PackMode mode) {
        List<String> result = new ArrayList<>();
        for (String id : selected) {
            if (!id.startsWith(PREFIX)) result.add(id);
        }
        // Tech recipes replace the corresponding standalone recipes by ID at higher priority.
        for (String name : packs(mode)) {
            String id = PREFIX + name;
            if (!available.contains(id)) throw new IllegalStateException("Missing recipe pack " + id);
            result.add(id);
        }
        return result;
    }
}
