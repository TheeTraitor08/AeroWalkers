package aerowalker.engine.content;

import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;

public final class WalkerLink {
   public static final String KEY = "linkedWalker";

   private WalkerLink() {
   }

   public static void setCustom(ItemStack stack, UUID walker) {
      CustomData.update(DataComponents.CUSTOM_DATA, stack, (tag) -> tag.putUUID("linkedWalker", walker));
   }

   public static @Nullable UUID getCustom(ItemStack stack) {
      CustomData data = (CustomData)stack.get(DataComponents.CUSTOM_DATA);
      return data == null ? null : read(data.copyTag());
   }

   public static @Nullable UUID read(CompoundTag tag) {
      return tag.hasUUID("linkedWalker") ? tag.getUUID("linkedWalker") : null;
   }

   public static void markCalcifer(ItemStack stack,boolean calcifer) {
      CustomData.update(DataComponents.CUSTOM_DATA,stack,tag->tag.putBoolean("linkedCalcifer",calcifer));
   }
   public static void tooltip(ItemStack stack,@Nullable UUID walker,List<Component> lines) {
      CustomData data=stack.get(DataComponents.CUSTOM_DATA);
      if(walker!=null&&data!=null&&data.copyTag().getBoolean("linkedCalcifer")) {
         lines.add(Component.translatable("aerowalker.link.calcifer").withColor(8882829));return;
      }
      tooltip(walker,lines);
   }
   public static void tooltip(@Nullable UUID walker, List<Component> lines) {
      lines.add(walker == null ? Component.translatable("aerowalker.link.none").withStyle(ChatFormatting.GRAY) : Component.translatable("aerowalker.link.linked", new Object[]{walker.toString().substring(0, 8)}).withColor(8882829));
   }

   public interface Linkable {
      void link(ItemStack var1, UUID var2);

      @Nullable UUID linked(ItemStack var1);

      Component linkedMessage();
   }
}
