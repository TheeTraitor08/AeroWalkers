package aerowalker.engine.client;

import aerowalker.engine.ModContent;
import aerowalker.engine.client.ponder.WalkersPonderPlugin;
import aerowalker.engine.content.PilotControlsBlock;
import aerowalker.engine.content.PilotControlsMenu;
import aerowalker.engine.content.RemoteControllerMenu;
import aerowalker.engine.content.RemoteControllerItem;
import java.util.Objects;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;

@EventBusSubscriber(
   modid = "aerowalker",
   value = {Dist.CLIENT}
)
public final class ClientSetup {
   private ClientSetup() {
   }

   @SubscribeEvent
   public static void onClientSetup(FMLClientSetupEvent event) {
      Objects.requireNonNull(AlbaliteCasingModel.SHIFT);
      PilotControlsBlock.clientStartPiloting = PilotInput::start;
      RemoteControllerItem.clientStartPiloting = PilotInput::startRemote;
      RemoteControllerItem.clientMainHand = () -> Minecraft.getInstance().player == null ? ItemStack.EMPTY : Minecraft.getInstance().player.getMainHandItem();
      NeoForge.EVENT_BUS.addListener(PilotInput::onClientTickPre);
      NeoForge.EVENT_BUS.addListener(PilotInput::onClientTick);
      NeoForge.EVENT_BUS.addListener(PilotInput::onMovementInput);
      NeoForge.EVENT_BUS.addListener(PilotInput::onScroll);
      NeoForge.EVENT_BUS.addListener(PilotInput::onPlayerTurn);
      NeoForge.EVENT_BUS.addListener(PilotInput::onInteraction);
      NeoForge.EVENT_BUS.addListener(GearHud::onRenderLayer);
      NeoForge.EVENT_BUS.addListener(JetGlow::onClientTick);
      NeoForge.EVENT_BUS.addListener(MountOutlineClient::onClientTick);
      NeoForge.EVENT_BUS.addListener(AssemblyShowClient::onClientTick);
      event.enqueueWork(() -> PonderIndex.addPlugin(new WalkersPonderPlugin()));
      ItemTooltips.register();
   }

   @SubscribeEvent
   public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
      event.registerBlockEntityRenderer((BlockEntityType)ModContent.WALKER_CORE_BE.get(), (ctx) -> new WalkerCoreRenderer());
      event.registerBlockEntityRenderer((BlockEntityType)ModContent.LEG_JOINT_BE.get(), (ctx) -> new LegJointRenderer());
      event.registerBlockEntityRenderer((BlockEntityType)ModContent.LEG_FOOT_BE.get(), (ctx) -> new LegFootRenderer());
      event.registerBlockEntityRenderer((BlockEntityType)ModContent.JET_MOUNT_BE.get(), (ctx) -> new JetMountRenderer());
      event.registerBlockEntityRenderer((BlockEntityType)ModContent.PILOT_CONTROLS_BE.get(), (ctx) -> new PilotControlsRenderer());
   }

   @SubscribeEvent
   public static void registerScreens(RegisterMenuScreensEvent event) {
      event.<PilotControlsMenu, PilotControlsScreen<PilotControlsMenu>>register(
         ModContent.PILOT_CONTROLS_MENU.get(), PilotControlsScreen::controls);
      event.<RemoteControllerMenu, PilotControlsScreen<RemoteControllerMenu>>register(
         ModContent.REMOTE_CONTROLLER_MENU.get(), PilotControlsScreen::remote);
   }

   @SubscribeEvent
   public static void registerKeys(RegisterKeyMappingsEvent event) {
      event.register(PilotInput.RAISE);
      event.register(PilotInput.LOWER);
      event.register(PilotInput.LEAN);
      event.register(PilotInput.FLIGHT);
      event.register(PilotInput.DASH);
      event.register(PilotInput.GRAB);
      event.register(PilotInput.CRAB);
   }

   @SubscribeEvent
   public static void registerModels(ModelEvent.RegisterAdditional event) {
      for(ModelResourceLocation part : LegJointRenderer.parts()) {
         event.register(part);
      }

      for(ModelResourceLocation part : RemoteControllerRenderer.parts()) {
         event.register(part);
      }

      for(ModelResourceLocation part : ModelParts.all()) {
         event.register(part);
      }

      Objects.requireNonNull(AlbaliteCasingModel.SHIFT);
   }

   @SubscribeEvent
   public static void registerItemExtensions(RegisterClientExtensionsEvent event) {
      event.registerItem(new IClientItemExtensions() {
         private RemoteControllerRenderer renderer;

         public BlockEntityWithoutLevelRenderer getCustomRenderer() {
            if (this.renderer == null) {
               this.renderer = new RemoteControllerRenderer();
            }

            return this.renderer;
         }
      }, new Item[]{(Item)ModContent.REMOTE_CONTROLLER.get()});
   }

   @SubscribeEvent
   public static void wrapModels(ModelEvent.ModifyBakingResult event) {
      AlbaliteCasingModel.wrap(event);
      RemoteControllerRenderer.wrap(event);
   }

   @SubscribeEvent
   public static void registerReloadListeners(RegisterClientReloadListenersEvent event) {
      event.registerReloadListener((ResourceManagerReloadListener)(manager) -> ModelParts.invalidate());
   }
}
