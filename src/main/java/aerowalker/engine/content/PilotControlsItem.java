package aerowalker.engine.content;

import aerowalker.engine.ModContent;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.jetbrains.annotations.Nullable;

public class PilotControlsItem extends BlockItem implements WalkerLink.Linkable {
   public PilotControlsItem(Block block, Item.Properties properties) {
      super(block, properties);
   }

   public void link(ItemStack stack, UUID walker) {
      CompoundTag tag = new CompoundTag();
      tag.putUUID("linkedWalker", walker);
      BlockItem.setBlockEntityData(stack, (BlockEntityType)ModContent.PILOT_CONTROLS_BE.get(), tag);
   }

   public @Nullable UUID linked(ItemStack stack) {
      CustomData data = (CustomData)stack.get(DataComponents.BLOCK_ENTITY_DATA);
      return data == null ? null : WalkerLink.read(data.copyTag());
   }

   public Component linkedMessage() {
      return Component.translatable("aerowalker.link.controls");
   }

   public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
      super.appendHoverText(stack, context, lines, flag);
      WalkerLink.tooltip(stack,this.linked(stack), lines);
   }
}
