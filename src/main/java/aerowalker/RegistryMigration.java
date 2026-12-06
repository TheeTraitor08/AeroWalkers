package aerowalker;

import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class RegistryMigration {
    private RegistryMigration() {}

    public static final String REMNANTS_DATA = "let_it_walk_remnants";

    private static final Set<String> LET_IT_WALK_IDS = Set.of(
        "walker_core", "pilot_controls", "leg_hinge", "leg_swivel", "leg_joint",
        "leg_foot", "jet_foot", "jet_mount", "climbing_foot", "remote_pilot_controller",
        "articulation_unit", "stabilization_module", "jet_nozzle",
        "incomplete_articulation_unit", "incomplete_stabilization_module", "incomplete_jet_nozzle",
        "jet.thruster", "jet.thruster_close", "walker.footstep"
    );
    private static final Set<String> MATERIAL_IDS = Set.of(
        "albalite_casing", "albalite_ingot", "albalite_sheet", "albalite_nugget", "albalite_spike"
    );

    public static void engine(DeferredRegister<?>... registries) {
        for (var registry : registries) for (var entry : registry.getEntries()) {
            var target = entry.getId();
            String path = target.getPath();
            if (LET_IT_WALK_IDS.contains(path)) {
                registry.addAlias(ResourceLocation.fromNamespaceAndPath("let_it_walk", path), target);
            } else if (MATERIAL_IDS.contains(path)) {
                String source = "klaxium_" + path.substring("albalite_".length());
                registry.addAlias(ResourceLocation.fromNamespaceAndPath("let_it_walk", source), target);
            }
        }
    }

}
