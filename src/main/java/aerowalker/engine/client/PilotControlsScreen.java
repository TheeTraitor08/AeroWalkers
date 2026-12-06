package aerowalker.engine.client;

import aerowalker.engine.ModContent;
import aerowalker.engine.content.PilotControlsBlockEntity;
import aerowalker.engine.content.PilotControlsMenu;
import aerowalker.engine.content.RemoteControllerMenu;
import com.google.common.collect.ImmutableList;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Type;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.menu.AbstractSimiContainerScreen;
import com.simibubi.create.foundation.gui.menu.GhostItemMenu;
import com.simibubi.create.foundation.gui.widget.IconButton;
import com.simibubi.create.foundation.utility.CreateLang;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

public class PilotControlsScreen<M extends GhostItemMenu<?>> extends AbstractSimiContainerScreen<M> {
   private static final ResourceLocation BACKGROUND = ResourceLocation.fromNamespaceAndPath("aerowalker", "textures/gui/pilot_controls.png");
   private static final int WIDTH = 179;
   private static final int HEIGHT = 109;
   private List<Rect2i> extraAreas = Collections.emptyList();
   private final ItemStack shown;
   private final Predicate<M> usable;

   public PilotControlsScreen(M menu, Inventory inv, Component title, ItemStack shown, Predicate<M> usable) {
      super(menu, inv, title);
      this.shown = shown;
      this.usable = usable;
   }

   public static PilotControlsScreen<PilotControlsMenu> controls(PilotControlsMenu menu, Inventory inv, Component title) {
      return new PilotControlsScreen<PilotControlsMenu>(menu, inv, title, new ItemStack((ItemLike)ModContent.PILOT_CONTROLS_ITEM.get()), (m) -> m.contentHolder != null && inv.player != null && ((PilotControlsBlockEntity)m.contentHolder).canPlayerUse(inv.player));
   }


   public static PilotControlsScreen<RemoteControllerMenu> remote(RemoteControllerMenu menu, Inventory inv, Component title) {
      return new PilotControlsScreen<RemoteControllerMenu>(menu, inv, title, new ItemStack((ItemLike)ModContent.REMOTE_CONTROLLER.get()), (m) -> true);
   }

   protected void init() {
      this.setWindowSize(208, 113 + AllGuiTextures.PLAYER_INVENTORY.getHeight());
      this.setWindowOffset(1, 0);
      super.init();
      int x = this.leftPos;
      int y = this.topPos;
      IconButton resetButton = new IconButton(x + 208 - 62, y + 109 - 24, AllIcons.I_TRASH);
      resetButton.withCallback(() -> {
         ((GhostItemMenu)this.menu).clearContents();
         ((GhostItemMenu)this.menu).sendClearPacket();
      });
      IconButton confirmButton = new IconButton(x + 208 - 28, y + 109 - 24, AllIcons.I_CONFIRM);
      confirmButton.withCallback(() -> {
         if (this.minecraft != null && this.minecraft.player != null) {
            this.minecraft.player.closeContainer();
         }

      });
      this.addRenderableWidget(resetButton);
      this.addRenderableWidget(confirmButton);
      this.extraAreas = ImmutableList.of(new Rect2i(x + 208 + 4, y + 109 - 44, 64, 56));
   }

   protected void renderBg(GuiGraphics graphics, float partialTicks, int mouseX, int mouseY) {
      int invX = this.getLeftOfCentered(AllGuiTextures.PLAYER_INVENTORY.getWidth());
      int invY = this.topPos + 109 + 4;
      this.renderPlayerInventory(graphics, invX, invY);
      int x = this.leftPos;
      int y = this.topPos;
      graphics.blit(BACKGROUND, x, y, 0, 0, 208, 109);
      graphics.drawString(this.font, this.title, x + 15, y + 4, 16777215, false);

      for(int i = 0; i < PilotControlsBlockEntity.REDSTONE_KEYS.length; ++i) {
         Component name = keyName(i);
         float scale = this.font.width(name) > 15 ? 0.75F : 1.0F;
         graphics.pose().pushPose();
         graphics.pose().translate((float)(x + 12 + 24 * i + 8), (float)(y + 24), 0.0F);
         graphics.pose().scale(scale, scale, 1.0F);
         graphics.drawString(this.font, name, -this.font.width(name) / 2, scale < 1.0F ? 1 : 0, 16777215, false);
         graphics.pose().popPose();
      }

   }

   protected void containerTick() {
      if ((((GhostItemMenu)this.menu).contentHolder == null || this.minecraft == null || this.minecraft.player == null || !this.usable.test(this.menu)) && this.minecraft != null && this.minecraft.player != null) {
         this.minecraft.player.closeContainer();
      }

      super.containerTick();
   }

   protected void renderTooltip(GuiGraphics graphics, int x, int y) {
      if (((GhostItemMenu)this.menu).getCarried().isEmpty() && this.hoveredSlot != null && this.hoveredSlot.container != ((GhostItemMenu)this.menu).playerInventory) {
         List<Component> list = new LinkedList();
         if (this.hoveredSlot.hasItem()) {
            list = this.getTooltipFromContainerItem(this.hoveredSlot.getItem());
         }

         graphics.renderComponentTooltip(this.font, this.addToTooltip(list, this.hoveredSlot.getSlotIndex()), x, y);
      } else {
         super.renderTooltip(graphics, x, y);
      }
   }

   private List<Component> addToTooltip(List<Component> list, int slot) {
      if (slot >= 0 && slot < PilotControlsBlockEntity.REDSTONE_KEYS.length * 2) {
         list.add(CreateLang.translateDirect("linked_controller.frequency_slot_" + (slot % 2 + 1), new Object[]{keyName(slot / 2).getString()}).withColor(8882829));
         return list;
      } else {
         return list;
      }
   }

   public static Component keyName(int index) {
      KeyMapping key = PilotInput.redstoneKey(index);
      InputConstants.Key bound = key.getKey();
      return (Component)(bound.getType() == Type.MOUSE && bound.getValue() <= 2 ? Component.translatable("aerowalker.key.mouse." + bound.getValue()) : key.getTranslatedKeyMessage());
   }

   public List<Rect2i> getExtraAreas() {
      return this.extraAreas;
   }
}
