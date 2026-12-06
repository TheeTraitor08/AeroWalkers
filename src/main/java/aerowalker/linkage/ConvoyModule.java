package aerowalker.linkage;

import aerowalker.engine.ModContent;
import com.mojang.datafixers.types.Type;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityType.Builder;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ConvoyModule {
   public static final String ID = "aerowalker";
   private static final DeferredRegister<Block> BLOCKS;
   private static final DeferredRegister<Item> ITEMS;
   public static final DeferredHolder<Block, ChainWinchBlock> CHAIN_WINCH;
   public static final DeferredHolder<Block, ConvoyCouplerBlock> CHAIN_CONNECTOR;
   public static final DeferredHolder<Item, BlockItem> WINCH_ITEM;
   public static final DeferredHolder<Item, BlockItem> CONNECTOR_ITEM;
   private static final DeferredRegister<BlockEntityType<?>> ENTITIES;
   public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChainWinchBlock.Winch>> CHAIN_WINCH_ENTITY;

   public ConvoyModule(IEventBus bus) {
      BLOCKS.register(bus);
      ITEMS.register(bus);
      ENTITIES.register(bus);
      bus.addListener(ConvoyChainPayload::register);
      bus.addListener(ChainPreviewPayload::register);
      bus.addListener(WirelessGapPayload::register);
   }

   static {
      BLOCKS = DeferredRegister.create(Registries.BLOCK, "aerowalker");
      ITEMS = DeferredRegister.create(Registries.ITEM, "aerowalker");
      CHAIN_WINCH = BLOCKS.register("chain_winch", () -> new ChainWinchBlock(Properties.of().strength(3.5F).noOcclusion()));
      CHAIN_CONNECTOR = BLOCKS.register("chain_connector", () -> new ConvoyCouplerBlock(Properties.of().strength(3.5F).noOcclusion(), true));
      WINCH_ITEM = ITEMS.register("chain_winch", () -> new BlockItem((Block)CHAIN_WINCH.get(), new Item.Properties()));
      CONNECTOR_ITEM = ITEMS.register("chain_connector", () -> new BlockItem((Block)CHAIN_CONNECTOR.get(), new Item.Properties()));
      ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, "aerowalker");
      CHAIN_WINCH_ENTITY = ENTITIES.register("chain_winch", () -> Builder.of(ChainWinchBlock.Winch::new, new Block[]{(Block)CHAIN_WINCH.get()}).build((Type)null));
   }

}
