package aerowalker.engine;

import aerowalker.RegistryMigration;
import aerowalker.engine.content.JetFootBlock;
import aerowalker.engine.content.JetMountBlock;
import aerowalker.engine.content.JetMountBlockEntity;
import aerowalker.engine.content.LegFootBlock;
import aerowalker.engine.content.LegJointBlock;
import aerowalker.engine.content.LegJointBlockEntity;
import aerowalker.engine.content.PilotControlsBlock;
import aerowalker.engine.content.PilotControlsBlockEntity;
import aerowalker.engine.content.PilotControlsItem;
import aerowalker.engine.content.PilotControlsMenu;
import aerowalker.engine.content.RemoteControllerItem;
import aerowalker.engine.content.RemoteControllerMenu;
import aerowalker.engine.content.SpikedFootBlock;
import aerowalker.engine.content.WalkerCoreBlock;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import aerowalker.paint.PaintedCasingBlock;
import com.mojang.datafixers.types.Type;
import com.simibubi.create.content.decoration.encasing.CasingBlock;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyItem;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityType.Builder;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModContent {
   public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("aerowalker");
   public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("aerowalker");
   public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES;
   public static final DeferredRegister<MenuType<?>> MENUS;
   public static final DeferredRegister<SoundEvent> SOUNDS;
   public static final DeferredBlock<WalkerCoreBlock> WALKER_CORE;
   public static final DeferredBlock<aerowalker.engine.content.CalciferCoreBlock> CALCIFER;
   public static final DeferredBlock<CasingBlock> ALBALITE_CASING;
   public static final DeferredBlock<PilotControlsBlock> PILOT_CONTROLS;
   public static final DeferredBlock<LegJointBlock> LEG_HINGE;
   public static final DeferredBlock<LegJointBlock> LEG_SWIVEL;
   public static final DeferredBlock<LegFootBlock> LEG_FOOT;
   public static final DeferredBlock<JetFootBlock> JET_FOOT;
   public static final DeferredBlock<JetMountBlock> JET_MOUNT;
   public static final DeferredBlock<LegFootBlock> CLIMBING_FOOT;
   public static final DeferredItem<BlockItem> WALKER_CORE_ITEM;
   public static final DeferredItem<BlockItem> PILOT_CONTROLS_ITEM;
   public static final DeferredItem<RemoteControllerItem> REMOTE_CONTROLLER;
   public static final DeferredItem<Item> ALBALITE_INGOT;
   public static final DeferredItem<Item> ALBALITE_SHEET;
   public static final DeferredItem<Item> ALBALITE_NUGGET;
   public static final DeferredItem<BlockItem> ALBALITE_CASING_ITEM;
   public static final DeferredItem<Item> ARTICULATION_UNIT;
   public static final DeferredItem<Item> STABILIZATION_MODULE;
   public static final DeferredItem<Item> JET_NOZZLE;
   public static final DeferredItem<Item> ALBALITE_SPIKE;
   public static final DeferredItem<SequencedAssemblyItem> INCOMPLETE_ARTICULATION_UNIT;
   public static final DeferredItem<SequencedAssemblyItem> INCOMPLETE_STABILIZATION_MODULE;
   public static final DeferredItem<SequencedAssemblyItem> INCOMPLETE_JET_NOZZLE;
   public static final DeferredItem<BlockItem> LEG_HINGE_ITEM;
   public static final DeferredItem<BlockItem> LEG_SWIVEL_ITEM;
   public static final DeferredItem<BlockItem> LEG_FOOT_ITEM;
   public static final DeferredItem<BlockItem> JET_FOOT_ITEM;
   public static final DeferredItem<BlockItem> JET_MOUNT_ITEM;
   public static final DeferredItem<BlockItem> CLIMBING_FOOT_ITEM;
   public static final Supplier<BlockEntityType<WalkerCoreBlockEntity>> WALKER_CORE_BE;
   public static final Supplier<BlockEntityType<LegJointBlockEntity>> LEG_JOINT_BE;
   public static final Supplier<BlockEntityType<LegFootBlock.LegFootBlockEntity>> LEG_FOOT_BE;
   public static final Supplier<BlockEntityType<JetMountBlockEntity>> JET_MOUNT_BE;
   public static final Supplier<BlockEntityType<PilotControlsBlockEntity>> PILOT_CONTROLS_BE;
   public static final Supplier<MenuType<PilotControlsMenu>> PILOT_CONTROLS_MENU;
   public static final Supplier<MenuType<RemoteControllerMenu>> REMOTE_CONTROLLER_MENU;

   private static BlockBehaviour.Properties metal() {
      return Properties.of().mapColor(MapColor.METAL).strength(2.5F, 6.0F).sound(SoundType.NETHERITE_BLOCK).noOcclusion();
   }

   private ModContent() {
   }

   public static void register(IEventBus modBus) {
      RegistryMigration.engine(BLOCKS, ITEMS, BLOCK_ENTITIES, MENUS, SOUNDS);
      BLOCKS.register(modBus);
      ITEMS.register(modBus);
      BLOCK_ENTITIES.register(modBus);
      MENUS.register(modBus);
      SOUNDS.register(modBus);
   }


   private static PilotControlsMenu createPilotControlsMenu(int id, net.minecraft.world.entity.player.Inventory inv, net.minecraft.network.RegistryFriendlyByteBuf buf) { return new PilotControlsMenu(PILOT_CONTROLS_MENU.get(), id, inv, buf); }


   private static RemoteControllerMenu createRemoteControllerMenu(int id, net.minecraft.world.entity.player.Inventory inv, net.minecraft.network.RegistryFriendlyByteBuf buf) { return new RemoteControllerMenu(REMOTE_CONTROLLER_MENU.get(), id, inv, buf); }

   static {
      BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, "aerowalker");
      MENUS = DeferredRegister.create(Registries.MENU, "aerowalker");
      SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, "aerowalker");
      WALKER_CORE = BLOCKS.register("walker_core", () -> new WalkerCoreBlock(metal()));
      CALCIFER = BLOCKS.register("calcifer", () -> new aerowalker.engine.content.CalciferCoreBlock(Properties.of().strength(2).sound(SoundType.WOOD).noOcclusion().lightLevel(state->15)));
      ITEMS.registerSimpleBlockItem(CALCIFER);
      ALBALITE_CASING = BLOCKS.register("albalite_casing", () -> new PaintedCasingBlock(Properties.of().mapColor(MapColor.COLOR_GRAY).strength(2.5F, 6.0F).sound(SoundType.NETHERITE_BLOCK).requiresCorrectToolForDrops()));
      PILOT_CONTROLS = BLOCKS.register("pilot_controls", () -> new PilotControlsBlock(metal()));
      LEG_HINGE = BLOCKS.register("leg_hinge", () -> new LegJointBlock(false, metal()));
      LEG_SWIVEL = BLOCKS.register("leg_swivel", () -> new LegJointBlock(true, metal()));
      LEG_FOOT = BLOCKS.register("leg_foot", () -> new LegFootBlock(metal()));
      JET_FOOT = BLOCKS.register("jet_foot", () -> new JetFootBlock(metal()));
      JET_MOUNT = BLOCKS.register("jet_mount", () -> new JetMountBlock(metal().noOcclusion()));
      CLIMBING_FOOT = BLOCKS.register("climbing_foot", () -> new SpikedFootBlock(metal()));
      WALKER_CORE_ITEM = ITEMS.registerSimpleBlockItem(WALKER_CORE);
      PILOT_CONTROLS_ITEM = ITEMS.register("pilot_controls", () -> new PilotControlsItem((Block)PILOT_CONTROLS.get(), new Item.Properties()));
      REMOTE_CONTROLLER = ITEMS.register("remote_pilot_controller", () -> new RemoteControllerItem((new Item.Properties()).stacksTo(1)));
      ALBALITE_INGOT = ITEMS.registerSimpleItem("albalite_ingot");
      ALBALITE_SHEET = ITEMS.registerSimpleItem("albalite_sheet");
      ALBALITE_NUGGET = ITEMS.registerSimpleItem("albalite_nugget");
      ALBALITE_CASING_ITEM = ITEMS.registerSimpleBlockItem(ALBALITE_CASING);
      ARTICULATION_UNIT = ITEMS.registerSimpleItem("articulation_unit");
      STABILIZATION_MODULE = ITEMS.registerSimpleItem("stabilization_module");
      JET_NOZZLE = ITEMS.registerSimpleItem("jet_nozzle");
      ALBALITE_SPIKE = ITEMS.registerSimpleItem("albalite_spike");
      INCOMPLETE_ARTICULATION_UNIT = ITEMS.register("incomplete_articulation_unit", () -> new SequencedAssemblyItem(new Item.Properties()));
      INCOMPLETE_STABILIZATION_MODULE = ITEMS.register("incomplete_stabilization_module", () -> new SequencedAssemblyItem(new Item.Properties()));
      INCOMPLETE_JET_NOZZLE = ITEMS.register("incomplete_jet_nozzle", () -> new SequencedAssemblyItem(new Item.Properties()));
      LEG_HINGE_ITEM = ITEMS.registerSimpleBlockItem(LEG_HINGE);
      LEG_SWIVEL_ITEM = ITEMS.registerSimpleBlockItem(LEG_SWIVEL);
      LEG_FOOT_ITEM = ITEMS.registerSimpleBlockItem(LEG_FOOT);
      JET_FOOT_ITEM = ITEMS.registerSimpleBlockItem(JET_FOOT);
      JET_MOUNT_ITEM = ITEMS.registerSimpleBlockItem(JET_MOUNT);
      CLIMBING_FOOT_ITEM = ITEMS.registerSimpleBlockItem(CLIMBING_FOOT);
      WALKER_CORE_BE = BLOCK_ENTITIES.register("walker_core", () -> Builder.of(WalkerCoreBlockEntity::new, new Block[]{(Block)WALKER_CORE.get(), CALCIFER.get()}).build((Type)null));
      LEG_JOINT_BE = BLOCK_ENTITIES.register("leg_joint", () -> Builder.of(LegJointBlockEntity::new, new Block[]{LEG_HINGE.get(), LEG_SWIVEL.get(), aerowalker.ControlsMod.OFFSETTER.get(), aerowalker.ControlsMod.DYNAMIC_FOOT.get()}).build((Type)null));
      LEG_FOOT_BE = BLOCK_ENTITIES.register("leg_foot", () -> Builder.of(LegFootBlock.LegFootBlockEntity::new, new Block[]{LEG_FOOT.get(), JET_FOOT.get(), CLIMBING_FOOT.get(), aerowalker.ControlsMod.WATER_JET.get(), aerowalker.ControlsMod.ION_JET.get(), aerowalker.ControlsMod.AMPHIBIOUS.get()}).build((Type)null));
      JET_MOUNT_BE = BLOCK_ENTITIES.register("jet_mount", () -> Builder.of(JetMountBlockEntity::new, new Block[]{(Block)JET_MOUNT.get()}).build((Type)null));
      PILOT_CONTROLS_BE = BLOCK_ENTITIES.register("pilot_controls", () -> Builder.of(PilotControlsBlockEntity::new, new Block[]{(Block)PILOT_CONTROLS.get()}).build((Type)null));
      PILOT_CONTROLS_MENU = MENUS.register("pilot_controls", () -> IMenuTypeExtension.create(ModContent::createPilotControlsMenu));
      REMOTE_CONTROLLER_MENU = MENUS.register("remote_pilot_controller", () -> IMenuTypeExtension.create(ModContent::createRemoteControllerMenu));
   }
}
