package aerowalker.engine.content;

import com.simibubi.create.foundation.gui.menu.HeldItemGhostItemMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

public class RemoteControllerMenu extends HeldItemGhostItemMenu {
   public RemoteControllerMenu(MenuType<?> type, int id, Inventory inv, RegistryFriendlyByteBuf extraData) {
      super(type, id, inv, extraData);
   }

   public RemoteControllerMenu(MenuType<?> type, int id, Inventory inv, ItemStack stack) {
      super(type, id, inv, stack);
   }

   protected ItemStackHandler createGhostInventory() {
      return RemoteControllerItem.frequencies((ItemStack)this.contentHolder);
   }

   protected void addSlots() {
      this.addPlayerSlots(24, 131);
      int x = 12;
      int slot = 0;

      for(int column = 0; column < PilotControlsBlockEntity.REDSTONE_KEYS.length; ++column) {
         for(int row = 0; row < 2; ++row) {
            this.addSlot(new SlotItemHandler(this.ghostInventory, slot++, x, 34 + row * 18));
         }

         x += 24;
      }

   }

   protected void saveData(ItemStack stack) {
      RemoteControllerItem.setFrequencies(stack, this.ghostInventory);
   }

   protected boolean allowRepeats() {
      return true;
   }
}
