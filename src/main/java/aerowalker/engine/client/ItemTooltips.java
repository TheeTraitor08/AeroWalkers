package aerowalker.engine.client;

import aerowalker.engine.ModContent;
import com.simibubi.create.foundation.item.ItemDescription;
import com.simibubi.create.foundation.item.KineticStats;
import com.simibubi.create.foundation.item.TooltipModifier;
import net.createmod.catnip.lang.FontHelper.Palette;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredHolder;

final class ItemTooltips {
   private ItemTooltips() {
   }

   static void register() {
      for(DeferredHolder<Item, ? extends Item> item : ModContent.ITEMS.getEntries()) {
         if ((item.get() instanceof BlockItem || item.get() == ModContent.REMOTE_CONTROLLER.get()) && item.get() != ModContent.ALBALITE_CASING_ITEM.get()) {
            TooltipModifier.REGISTRY.register((Item)item.get(), (new ItemDescription.Modifier((Item)item.get(), Palette.STANDARD_CREATE)).andThen(TooltipModifier.mapNull(KineticStats.create((Item)item.get()))));
         }
      }

   }
}
