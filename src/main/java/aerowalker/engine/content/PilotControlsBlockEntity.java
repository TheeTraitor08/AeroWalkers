package aerowalker.engine.content;

import aerowalker.engine.ModContent;
import dev.ryanhcode.sable.Sable;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

public class PilotControlsBlockEntity extends BlockEntity implements MenuProvider {
   public static final int[] REDSTONE_KEYS = new int[]{2048, 4096, 8192, 16384, 1, 4, 2, 8};
   public final ItemStackHandler frequencies;
   public int keys;
   public boolean walkerFound;
   public boolean walkerPowered;
   public boolean walkerJetJump;
   public int walkerRpm;
   public @Nullable UUID linkedWalker;
   private int poweredKeys;
   public float leftLever;
   public float rightLever;
   public long lastLeverNanos;

   public PilotControlsBlockEntity(BlockPos pos, BlockState state) {
      super((BlockEntityType)ModContent.PILOT_CONTROLS_BE.get(), pos, state);
      this.frequencies = new ItemStackHandler(REDSTONE_KEYS.length * 2) {
         protected void onContentsChanged(int slot) {
            PilotControlsBlockEntity.this.setChanged();
         }
      };
   }

   public void receive(ServerPlayer player, int keys, boolean walkerFound, boolean walkerPowered, int walkerRpm, boolean walkerJetJump) {
      Level var10000 = this.level;
      BlockPos var10001 = this.worldPosition;
      UUID var10002 = player.getUUID();
      ItemStackHandler var10003 = this.frequencies;
      Objects.requireNonNull(var10003);
      int nowPowered = PilotStation.redstone(var10000, var10001, var10002, var10003::getStackInSlot, keys, this.poweredKeys);
      this.poweredKeys = nowPowered;


      int shown = keys & 15;
      if (shown != this.keys || walkerFound != this.walkerFound || walkerPowered != this.walkerPowered || walkerRpm != this.walkerRpm || walkerJetJump != this.walkerJetJump) {
         this.keys = shown;
         this.walkerJetJump = walkerJetJump;
         this.walkerFound = walkerFound;
         this.walkerPowered = walkerPowered;
         this.walkerRpm = walkerRpm;
         this.sync();
      }

   }

   private void sync() {
      this.setChanged();
      if (this.level != null) {
         this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
      }

   }

   public static float[] leverTargets(int keys) {
      float throttle = (float)(((keys & 1) != 0 ? 1 : 0) - ((keys & 2) != 0 ? 1 : 0));
      float steer = (float)(((keys & 4) != 0 ? 1 : 0) - ((keys & 8) != 0 ? 1 : 0));
      return new float[]{clamp(throttle - 1.5F * steer), clamp(throttle + 1.5F * steer)};
   }

   private static float clamp(float v) {
      return Math.max(-1.0F, Math.min(1.0F, v));
   }

   public Component getDisplayName() {
      return this.getBlockState().getBlock().getName();
   }

   public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
      return new PilotControlsMenu((MenuType)ModContent.PILOT_CONTROLS_MENU.get(), id, inventory, this);
   }

   public boolean canPlayerUse(Player player) {
      return this.level != null && this.level.getBlockEntity(this.worldPosition) == this && Sable.HELPER.distanceSquaredWithSubLevels(this.level, player.position(), Vec3.atCenterOf(this.worldPosition)) <= (double)64.0F;
   }

   protected void collectImplicitComponents(DataComponentMap.Builder components) {
      super.collectImplicitComponents(components);
      if (this.linkedWalker != null) {
         CompoundTag tag = new CompoundTag();
         tag.putUUID("linkedWalker", this.linkedWalker);
         BlockEntity.addEntityType(tag, this.getType());
         components.set(DataComponents.BLOCK_ENTITY_DATA, CustomData.of(tag));
      }
   }

   protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
      super.saveAdditional(tag, registries);
      if (this.linkedWalker != null) {
         tag.putUUID("linkedWalker", this.linkedWalker);
      }

      tag.put("frequencies", this.frequencies.serializeNBT(registries));
   }

   protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
      super.loadAdditional(tag, registries);
      this.linkedWalker = WalkerLink.read(tag);
      if (tag.contains("frequencies")) {
         CompoundTag savedFrequencies = tag.getCompound("frequencies").copy();
         savedFrequencies.putInt("Size", REDSTONE_KEYS.length * 2);
         this.frequencies.deserializeNBT(registries, savedFrequencies);
      }

      this.keys = tag.getInt("keys");
      this.walkerFound = tag.getBoolean("walker");
      this.walkerPowered = tag.getBoolean("powered");
      this.walkerRpm = tag.getInt("rpm");
      this.walkerJetJump = tag.getBoolean("jetJump");
   }

   public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
      CompoundTag tag = this.saveWithoutMetadata(registries);
      tag.putInt("keys", this.keys);
      tag.putBoolean("walker", this.walkerFound);
      tag.putBoolean("powered", this.walkerPowered);
      tag.putInt("rpm", this.walkerRpm);
      tag.putBoolean("jetJump", this.walkerJetJump);
      return tag;
   }

   public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
      return ClientboundBlockEntityDataPacket.create(this);
   }
}
