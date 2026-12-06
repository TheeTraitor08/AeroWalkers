package aerowalker.engine.content;

import com.simibubi.create.foundation.gui.menu.GhostItemMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

public class PilotControlsMenu extends GhostItemMenu<PilotControlsBlockEntity> {
   public PilotControlsMenu(MenuType<?> type, int id, Inventory inv, RegistryFriendlyByteBuf extraData) {
      super(type, id, inv, extraData);
   }

   public PilotControlsMenu(MenuType<?> type, int id, Inventory inv, PilotControlsBlockEntity be) {
      super(type, id, inv, be);
   }

   @OnlyIn(Dist.CLIENT)
   protected PilotControlsBlockEntity createOnClient(RegistryFriendlyByteBuf extraData) {
      ClientLevel level = Minecraft.getInstance().level;
      PilotControlsBlockEntity var10000;
      if (level != null) {
         BlockEntity var4 = level.getBlockEntity(extraData.readBlockPos());
         if (var4 instanceof PilotControlsBlockEntity) {
            PilotControlsBlockEntity be = (PilotControlsBlockEntity)var4;
            var10000 = be;
            return var10000;
         }
      }

      var10000 = null;
      return var10000;
   }

   protected ItemStackHandler createGhostInventory() {
      ItemStackHandler inv = new ItemStackHandler(PilotControlsBlockEntity.REDSTONE_KEYS.length * 2);
      if (this.contentHolder != null) {
         for(int i = 0; i < inv.getSlots(); ++i) {
            inv.setStackInSlot(i, ((PilotControlsBlockEntity)this.contentHolder).frequencies.getStackInSlot(i).copy());
         }
      }

      return inv;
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

   protected void saveData(PilotControlsBlockEntity be) {
      if (be != null) {
         for(int i = 0; i < this.ghostInventory.getSlots(); ++i) {
            be.frequencies.setStackInSlot(i, this.ghostInventory.getStackInSlot(i).copy());
         }

      }
   }

   protected boolean allowRepeats() {
      return true;
   }

   public boolean stillValid(Player player) {
      return this.contentHolder != null && ((PilotControlsBlockEntity)this.contentHolder).canPlayerUse(player);
   }
}
