package aerowalker.engine;

import aerowalker.engine.client.ConfigScreen;
import aerowalker.engine.content.WalkerCoreBlock;
import aerowalker.engine.network.AssemblyShowPayload;
import aerowalker.engine.network.PilotStatusPayload;
import aerowalker.engine.network.WalkerControlPayload;
import aerowalker.engine.walker.WalkerAssemblyShow;
import aerowalker.engine.walker.WalkerCargo;
import aerowalker.engine.walker.WalkerRemnants;
import aerowalker.engine.walker.WalkerTracker;
import com.mojang.logging.LogUtils;
import com.simibubi.create.api.schematic.nbt.SafeNbtWriterRegistry;
import com.simibubi.create.api.stress.BlockStressValues;
import java.util.function.DoubleSupplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig.Type;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.capabilities.Capabilities.FluidHandler;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.slf4j.Logger;

public class WalkerEngine {
   public static final String MODID = "aerowalker";
   public static final Logger LOGGER = LogUtils.getLogger();

   public WalkerEngine(IEventBus modBus, ModContainer container) {
      ModContent.register(modBus);


      container.registerConfig(Type.SERVER, WalkersConfig.SPEC);
      container.registerConfig(Type.CLIENT, WalkersClientConfig.SPEC);
      if (FMLEnvironment.dist.isClient()) {
         ConfigScreen.register(container);
      }

      modBus.addListener(WalkerEngine::registerPayloads);
      modBus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent e) -> e.enqueueWork(() -> {


            SafeNbtWriterRegistry.REGISTRY.register((BlockEntityType)ModContent.WALKER_CORE_BE.get(), (SafeNbtWriterRegistry.SafeNbtWriter)(be, tag, registries) -> {
               tag.merge(be.saveWithFullMetadata(registries));
               tag.remove("lava");
            });
            SafeNbtWriterRegistry.REGISTRY.register((BlockEntityType)ModContent.LEG_JOINT_BE.get(), (SafeNbtWriterRegistry.SafeNbtWriter)(be, tag, registries) -> tag.merge(be.saveWithFullMetadata(registries)));
         }));
      modBus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent e) -> e.enqueueWork(() -> BlockStressValues.IMPACTS.register((Block)ModContent.WALKER_CORE.get(), (DoubleSupplier)() -> (double)2.0F)));
      modBus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent e) -> e.registerBlockEntity(FluidHandler.BLOCK, ModContent.WALKER_CORE_BE.get(), (core, side) -> core.isCalcifer() || (side != null && side == core.getBlockState().getValue(WalkerCoreBlock.FACING)) ? null : new aerowalker.legs.BallastTank(core, core.lavaTank)));
      NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) -> {
         WalkerTracker.clear();
         WalkerRemnants.clear();
         WalkerAssemblyShow.clear();
         WalkerControlPayload.clear();
         WalkerCargo.clear();
      });
      NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.LevelTickEvent.Post e) -> {
         Level patt0$temp = e.getLevel();
         if (patt0$temp instanceof ServerLevel level) {
            WalkerRemnants.tick(level);
         }

      });
   }

   private static void registerPayloads(RegisterPayloadHandlersEvent event) {
      PayloadRegistrar registrar = event.registrar("12");
      registrar.playToServer(WalkerControlPayload.TYPE, WalkerControlPayload.STREAM_CODEC, WalkerControlPayload::handle);
      registrar.playToClient(PilotStatusPayload.TYPE, PilotStatusPayload.STREAM_CODEC, PilotStatusPayload::handle);
      registrar.playToClient(AssemblyShowPayload.TYPE, AssemblyShowPayload.STREAM_CODEC, AssemblyShowPayload::handle);
   }
}
