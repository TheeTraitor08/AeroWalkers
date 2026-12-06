package aerowalker;

import dev.simulated_team.simulated.registrate.SimulatedRegistrate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

public final class SimulatedInventory {
    private SimulatedInventory() {}
    public static void register() {
        var section=ResourceLocation.fromNamespaceAndPath("aerowalker","aerowalker");
        SimulatedRegistrate.MODS.add("aerowalker");
        for(String name : new String[]{"walker_core","leg_hinge","leg_swivel","leg_foot","climbing_foot","amphibious_foot","dynamic_foot","dynamic_offsetter","jet_foot","water_jet_foot","ion_thruster_foot","jet_mount","pilot_controls","remote_pilot_controller","redstone_walker_controller","kinetic_stabilizer","tuner","sequenced_animator","chain_winch","chain_connector","coal_generator","transformer","fe_connector","copper_spool","paint_scraper","albalite_ingot","albalite_sheet","albalite_nugget","albalite_casing","articulation_unit","stabilization_module","jet_nozzle","albalite_spike"}) {
            var id=ResourceLocation.fromNamespaceAndPath("aerowalker",name);
            if(BuiltInRegistries.ITEM.containsKey(id) && SimulatedRegistrate.ITEM_TO_SECTION.putIfAbsent(id,section)==null)
                SimulatedRegistrate.TAB_ITEMS.add(()->BuiltInRegistries.ITEM.get(id));
        }
    }
}
