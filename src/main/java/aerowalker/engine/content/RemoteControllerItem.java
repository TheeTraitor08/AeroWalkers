package aerowalker.engine.content;

import aerowalker.engine.ModContent;
import com.simibubi.create.foundation.item.ItemHelper;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

public class RemoteControllerItem extends Item implements WalkerLink.Linkable {
   public static final int SLOTS;
   public static Consumer<InteractionHand> clientStartPiloting;
   public static Supplier<ItemStack> clientMainHand;

   public RemoteControllerItem(Item.Properties properties) {
      super(properties);
   }

   public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
      ItemStack stack = player.getItemInHand(hand);
      if (player.isShiftKeyDown()) {
         if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResultHolder.pass(stack);
         } else {
            if (!level.isClientSide && player instanceof ServerPlayer) {
               ServerPlayer sp = (ServerPlayer)player;
               sp.openMenu(new SimpleMenuProvider((id, inv, p) -> new RemoteControllerMenu((MenuType)ModContent.REMOTE_CONTROLLER_MENU.get(), id, inv, stack), stack.getHoverName()), (buf) -> ItemStack.STREAM_CODEC.encode(buf, stack));
            }

            return InteractionResultHolder.consume(stack);
         }
      } else if (this.linked(stack) == null) {
         if (!level.isClientSide) {
            player.displayClientMessage(Component.translatable("aerowalker.link.remote_none"), true);
         }

         return InteractionResultHolder.fail(stack);
      } else {
         if (level.isClientSide) {
            clientStartPiloting.accept(hand);
         }

         return InteractionResultHolder.consume(stack);
      }
   }

   public static ItemStackHandler frequencies(ItemStack stack) {
      ItemStackHandler handler = new ItemStackHandler(SLOTS);
      ItemHelper.fillItemStackHandler((ItemContainerContents)stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY), handler);
      return handler;
   }

   public static void setFrequencies(ItemStack stack, ItemStackHandler handler) {
      stack.set(DataComponents.CONTAINER, ItemHelper.containerContentsFromHandler(handler));
   }

   public static PilotStation station(ItemStack stack, final int[] powered) {
      final ItemStackHandler frequencies = frequencies(stack);
      final UUID walker = WalkerLink.getCustom(stack);
      return new PilotStation() {
         public @Nullable UUID linkedWalker() {
            return walker;
         }

         public ItemStack frequency(int slot) {
            return frequencies.getStackInSlot(slot);
         }

         public int poweredKeys() {
            return powered[0];
         }

         public void setPoweredKeys(int keys) {
            powered[0] = keys;
         }
      };
   }

   public void link(ItemStack stack, UUID walker) {
      WalkerLink.setCustom(stack, walker);
   }

   public @Nullable UUID linked(ItemStack stack) {
      return WalkerLink.getCustom(stack);
   }

   public Component linkedMessage() {
      return Component.translatable("aerowalker.link.remote");
   }

   public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
      super.appendHoverText(stack, context, lines, flag);
      WalkerLink.tooltip(stack,this.linked(stack), lines);
   }

   static {
      SLOTS = PilotControlsBlockEntity.REDSTONE_KEYS.length * 2;
      clientStartPiloting = (hand) -> {
      };
      clientMainHand = () -> ItemStack.EMPTY;
   }
}
