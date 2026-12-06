package aerowalker.linkage.client.ponder;

import aerowalker.linkage.ConvoyModule;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.createmod.ponder.api.registration.SharedTextRegistrationHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ItemLike;

public final class ConvoyPonderPlugin implements PonderPlugin {
   private static final ResourceLocation TAG = id("walker_convoys");

   public String getModId() {
      return "aerowalker";
   }

   public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> var1) {
      var1.forComponents(new ResourceLocation[]{id("chain_winch"), id("chain_connector")}).addStoryBoard("chain", ConvoyPonderScenes::chain, new ResourceLocation[]{TAG}).addStoryBoard("chain", ConvoyPonderScenes::winch, new ResourceLocation[]{TAG});
   }

   public void registerTags(PonderTagRegistrationHelper<ResourceLocation> var1) {
      var1.registerTag(TAG).title(ConvoyPonderText.get("tag.walker_convoys")).description(ConvoyPonderText.get("tag.walker_convoys.description")).item((ItemLike)ConvoyModule.CHAIN_WINCH.get()).addToIndex().register();
      var1.addToTag(TAG).add(id("chain_winch")).add(id("chain_connector"));
   }

   public void registerSharedText(SharedTextRegistrationHelper helper) {
      ConvoyPonderText.register(helper);
   }

   private static ResourceLocation id(String name) {
      return ResourceLocation.fromNamespaceAndPath("aerowalker", name);
   }
}
