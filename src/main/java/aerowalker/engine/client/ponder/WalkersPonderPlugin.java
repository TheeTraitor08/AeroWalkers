package aerowalker.engine.client.ponder;

import aerowalker.engine.ModContent;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.createmod.ponder.api.registration.SharedTextRegistrationHelper;
import aerowalker.client.ControlsPonder;
import aerowalker.linkage.client.ponder.ConvoyPonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.minecraft.resources.ResourceLocation;

public final class WalkersPonderPlugin implements PonderPlugin {
   public String getModId() {
      return "aerowalker";
   }

   private final ControlsPonder controls = new ControlsPonder();
   private final ConvoyPonderPlugin linkage = new ConvoyPonderPlugin();

   public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
      controls.registerScenes(helper);
      linkage.registerScenes(helper);
      helper.forComponents(new ResourceLocation[]{ModContent.WALKER_CORE.getId()}).addStoryBoard("walker_core", WalkerScenes::walkerCore).addStoryBoard("walker_gears", WalkerScenes::gears);
      helper.forComponents(new ResourceLocation[]{ModContent.LEG_HINGE.getId(), ModContent.LEG_SWIVEL.getId()}).addStoryBoard("leg_joints", WalkerScenes::legJoints);
      helper.forComponents(new ResourceLocation[]{ModContent.LEG_FOOT.getId(), ModContent.JET_FOOT.getId(), ModContent.CLIMBING_FOOT.getId()}).addStoryBoard("walker_feet", WalkerScenes::feet);
      helper.forComponents(new ResourceLocation[]{ModContent.PILOT_CONTROLS.getId()}).addStoryBoard("pilot_controls", WalkerScenes::pilotControls);
   }
   public void registerTags(PonderTagRegistrationHelper<ResourceLocation> helper) {
      controls.registerTags(helper);
      linkage.registerTags(helper);
   }

   public void registerSharedText(SharedTextRegistrationHelper helper) {
      controls.registerSharedText(helper);
      linkage.registerSharedText(helper);
   }
}
