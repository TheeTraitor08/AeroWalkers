package aerowalker;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.*;

@Mod(ControlsMod.ID)
public final class ControlsMod {
 public static final String ID="aerowalker";
 static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(Registries.BLOCK,"aerowalker");
 static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,"aerowalker");
 static final DeferredRegister<net.minecraft.sounds.SoundEvent> SOUNDS=DeferredRegister.create(Registries.SOUND_EVENT,ID);
 public static final DeferredHolder<net.minecraft.sounds.SoundEvent,net.minecraft.sounds.SoundEvent> ION_SOUND=SOUNDS.register("ion_thruster",()->net.minecraft.sounds.SoundEvent.createVariableRangeEvent(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ID,"ion_thruster")));
 public static final DeferredHolder<net.minecraft.sounds.SoundEvent,net.minecraft.sounds.SoundEvent> ION_CLOSE=SOUNDS.register("ion_thruster_close",()->net.minecraft.sounds.SoundEvent.createVariableRangeEvent(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ID,"ion_thruster_close")));
 public static final DeferredHolder<net.minecraft.sounds.SoundEvent,net.minecraft.sounds.SoundEvent> HOVER_SOUND=SOUNDS.register("hover_jet",()->net.minecraft.sounds.SoundEvent.createVariableRangeEvent(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ID,"hover_jet")));
 public static final DeferredHolder<net.minecraft.sounds.SoundEvent,net.minecraft.sounds.SoundEvent> HOVER_CLOSE=SOUNDS.register("hover_jet_close",()->net.minecraft.sounds.SoundEvent.createVariableRangeEvent(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ID,"hover_jet_close")));
 public static final DeferredHolder<Item,Item> PAINT_SCRAPER=ITEMS.register("paint_scraper",()->new aerowalker.paint.PaintScraper(new Item.Properties().stacksTo(1)));
 public static final DeferredHolder<Item,Item> LIMB_TUNER=ITEMS.register("tuner",()->new aerowalker.legs.LimbTuningItem(new Item.Properties().stacksTo(1)));
 public static final DeferredHolder<Block,aerowalker.legs.DynamicOffsetterBlock> OFFSETTER=BLOCKS.register("dynamic_offsetter",()->new aerowalker.legs.DynamicOffsetterBlock(BlockBehaviour.Properties.of().strength(3).sound(SoundType.METAL).noOcclusion()));
 public static final DeferredHolder<Item,BlockItem> OFFSETTER_ITEM=ITEMS.register("dynamic_offsetter",()->new BlockItem(OFFSETTER.get(),new Item.Properties()));
 public static final DeferredHolder<Block,aerowalker.legs.DynamicFootBlock> DYNAMIC_FOOT=BLOCKS.register("dynamic_foot",()->new aerowalker.legs.DynamicFootBlock(BlockBehaviour.Properties.of().strength(3).sound(SoundType.METAL).noOcclusion()));
 public static final DeferredHolder<Item,BlockItem> DYNAMIC_FOOT_ITEM=ITEMS.register("dynamic_foot",()->new BlockItem(DYNAMIC_FOOT.get(),new Item.Properties()));
 static final DeferredRegister<BlockEntityType<?>> ENTITIES=DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,"aerowalker");

 public static final DeferredHolder<Block,StabilizerBlock> STABILIZER=BLOCKS.register("kinetic_stabilizer",()->new StabilizerBlock(BlockBehaviour.Properties.of().strength(3).sound(SoundType.METAL).noOcclusion()));
 public static final DeferredHolder<Block,ControllerBlock> CONTROLLER=BLOCKS.register("redstone_walker_controller",()->new ControllerBlock(BlockBehaviour.Properties.of().strength(3).sound(SoundType.METAL)));
 public static final DeferredHolder<Block,WaterJetBlock> WATER_JET=BLOCKS.register("water_jet_foot",()->new WaterJetBlock(BlockBehaviour.Properties.of().strength(3).sound(SoundType.METAL).noOcclusion()));
 public static final DeferredHolder<Block,IonJetBlock> ION_JET=BLOCKS.register("ion_thruster_foot",()->new IonJetBlock(BlockBehaviour.Properties.of().strength(3).sound(SoundType.METAL).noOcclusion()));
 public static final DeferredHolder<Item,BlockItem> ION_ITEM=ITEMS.register("ion_thruster_foot",()->new BlockItem(ION_JET.get(),new Item.Properties()));
 public static final DeferredHolder<Item,BlockItem> WATER_ITEM=ITEMS.register("water_jet_foot",()->new BlockItem(WATER_JET.get(),new Item.Properties()));
 static final DeferredHolder<Item,BlockItem> SI=ITEMS.register("kinetic_stabilizer",()->new BlockItem(STABILIZER.get(),new Item.Properties()));
 static final DeferredHolder<Item,BlockItem> CI=ITEMS.register("redstone_walker_controller",()->new BlockItem(CONTROLLER.get(),new Item.Properties()));
 public static final DeferredHolder<BlockEntityType<?>,BlockEntityType<StabilizerEntity>> SE=ENTITIES.register("kinetic_stabilizer",()->BlockEntityType.Builder.of(StabilizerEntity::new,STABILIZER.get()).build(null));
 public static final DeferredHolder<BlockEntityType<?>,BlockEntityType<ControllerEntity>> CE=ENTITIES.register("redstone_walker_controller",()->BlockEntityType.Builder.of(ControllerEntity::new,CONTROLLER.get()).build(null));
 public static final DeferredHolder<Block,aerowalker.animation.SequencedAnimatorBlock> ANIMATOR=BLOCKS.register("sequenced_animator",()->new aerowalker.animation.SequencedAnimatorBlock(BlockBehaviour.Properties.of().strength(3).sound(SoundType.METAL)));
 public static final DeferredHolder<Item,aerowalker.animation.SequencedAnimatorItem> ANIMATOR_ITEM=ITEMS.register("sequenced_animator",()->new aerowalker.animation.SequencedAnimatorItem(ANIMATOR.get(),new Item.Properties().stacksTo(1)));
 public static final DeferredHolder<BlockEntityType<?>,BlockEntityType<aerowalker.animation.SequencedAnimatorEntity>> ANIMATOR_BE=ENTITIES.register("sequenced_animator",()->BlockEntityType.Builder.of(aerowalker.animation.SequencedAnimatorEntity::new,ANIMATOR.get()).build(null));
 public static final DeferredHolder<Block,aerowalker.legs.AmphibiousFootBlock> AMPHIBIOUS=BLOCKS.register("amphibious_foot",()->new aerowalker.legs.AmphibiousFootBlock(BlockBehaviour.Properties.of().strength(3).sound(SoundType.METAL).noOcclusion()));
 public static final DeferredHolder<Item,BlockItem> AMPHIBIOUS_ITEM=ITEMS.register("amphibious_foot",()->new BlockItem(AMPHIBIOUS.get(),new Item.Properties()));
 public static final DeferredHolder<Block,aerowalker.power.PowerNodeBlock> GENERATOR=powerBlock("coal_generator",aerowalker.power.PowerNodeBlock.Kind.GENERATOR);
 public static final DeferredHolder<Block,aerowalker.power.PowerNodeBlock> TRANSFORMER=powerBlock("transformer",aerowalker.power.PowerNodeBlock.Kind.TRANSFORMER);
 public static final DeferredHolder<Block,aerowalker.power.PowerNodeBlock> FE_CONNECTOR=powerBlock("fe_connector",aerowalker.power.PowerNodeBlock.Kind.CONNECTOR);
 private static DeferredHolder<Block,aerowalker.power.PowerNodeBlock> powerBlock(String name,aerowalker.power.PowerNodeBlock.Kind kind){return BLOCKS.register(name,()->new aerowalker.power.PowerNodeBlock(kind,BlockBehaviour.Properties.of().strength(3).sound(SoundType.METAL).noOcclusion().lightLevel(s->s.getValue(aerowalker.power.PowerNodeBlock.LIT)?8:0)));}
 public static final DeferredHolder<Item,BlockItem> GENERATOR_ITEM=ITEMS.register("coal_generator",()->new BlockItem(GENERATOR.get(),new Item.Properties()));
 public static final DeferredHolder<Item,BlockItem> TRANSFORMER_ITEM=ITEMS.register("transformer",()->new BlockItem(TRANSFORMER.get(),new Item.Properties()));
 public static final DeferredHolder<Item,BlockItem> FE_CONNECTOR_ITEM=ITEMS.register("fe_connector",()->new BlockItem(FE_CONNECTOR.get(),new Item.Properties()));
 public static final DeferredHolder<Item,Item> COPPER_SPOOL=ITEMS.register("copper_spool",()->new aerowalker.power.CopperSpoolItem(new Item.Properties().stacksTo(1)));
 public static final DeferredHolder<BlockEntityType<?>,BlockEntityType<aerowalker.power.PowerNodeEntity>> POWER_BE=ENTITIES.register("power_node",()->BlockEntityType.Builder.of(aerowalker.power.PowerNodeEntity::new,GENERATOR.get(),TRANSFORMER.get(),FE_CONNECTOR.get()).build(null));
 public ControlsMod(IEventBus bus, net.neoforged.fml.ModContainer container){new aerowalker.engine.WalkerEngine(bus,container);new aerowalker.linkage.ConvoyModule(bus);BLOCKS.register(bus);ITEMS.register(bus);ENTITIES.register(bus);SOUNDS.register(bus);net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(aerowalker.engine.content.CalciferCoreBlock::feed);bus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent e)->e.enqueueWork(aerowalker.SimulatedInventory::register));bus.addListener(this::capabilities);bus.addListener(aerowalker.legs.TuningPackets::register);bus.addListener(aerowalker.legs.MachineSettings::register);bus.addListener(aerowalker.animation.AnimatorPackets::register);net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(aerowalker.animation.SequencedAnimatorItem::onUse);net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(aerowalker.power.CopperSpoolItem::onUse);net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(aerowalker.power.PowerNodeBlock::onFuelUse);net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(aerowalker.linkage.SolidChain::unload);net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(aerowalker.legs.StandaloneLimb::unload);net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(aerowalker.legs.StandaloneLimb::onServerTick);net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(aerowalker.legs.TuningPackets::onUse);net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(aerowalker.paint.PaintState::use);}
 private void capabilities(net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent e){e.registerBlockEntity(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK,aerowalker.engine.ModContent.WALKER_CORE_BE.get(),(core,side)->core.isCalcifer()?null:ElectricDrive.storage(core,side));e.registerBlockEntity(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK,POWER_BE.get(),aerowalker.power.PowerNodeEntity::storage);}
}
