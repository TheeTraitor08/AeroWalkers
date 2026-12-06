package aerowalker.engine.content;

import aerowalker.engine.ModContent;
import aerowalker.engine.client.JetSounds;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public class JetMountBlockEntity extends BlockEntity implements JetSource {
   public static final int STEP = 15;
   private static final Vector3f ANCHOR = new Vector3f(0.5F, 0.5F, 0.1875F);
   private Attachment attachment;
   public @Nullable PhysicsConstraintHandle grab;
   private boolean gripping;
   public float spikeTime;
   public float spikeTimeOld;
   private int yaw;
   private int pitch;
   private long firingUntil;
   public float jetPower;
   public float jetPowerOld;
   private float shownYaw;
   private float shownPitch;
   private float shownYawOld;
   private float shownPitchOld;
   private boolean shownSet;

   public JetMountBlockEntity(BlockPos pos, BlockState state) {
      super((BlockEntityType)ModContent.JET_MOUNT_BE.get(), pos, state);
      this.attachment = JetMountBlockEntity.Attachment.NONE;
      this.firingUntil = Long.MIN_VALUE;
   }

   public boolean hasEngine() {
      return this.attachment == JetMountBlockEntity.Attachment.JET;
   }

   public boolean hasSpike() {
      return this.attachment == JetMountBlockEntity.Attachment.SPIKE;
   }

   public Attachment attachment() {
      return this.attachment;
   }

   public void setAttachment(Attachment attachment) {
      if (attachment != JetMountBlockEntity.Attachment.SPIKE) {
         this.letGo();
      }

      this.attachment = attachment;
      this.changed();

var be=this;var world=be.getLevel();if(attachment!=JetMountBlockEntity.Attachment.JET&&world!=null&&!world.isClientSide){var state=world.getBlockState(be.getBlockPos());if(state.hasProperty(aerowalker.ElectricDrive.MOUNT_ION)&&state.getValue(aerowalker.ElectricDrive.MOUNT_ION))world.setBlock(be.getBlockPos(),state.setValue(aerowalker.ElectricDrive.MOUNT_ION,false),3);}
   }

   public boolean gripping() {
      return this.gripping;
   }

   public void holdWith(PhysicsConstraintHandle handle) {
      this.letGo();
      this.grab = handle;
      this.gripping = true;
      this.changed();
   }

   public void letGo() {
      if (this.grab != null && this.grab.isValid()) {
         this.grab.remove();
      }

      this.grab = null;
      if (this.gripping) {
         this.gripping = false;
         this.changed();
      }

   }

   public void setRemoved() {
      if (this.level != null && !this.level.isClientSide && this.grab != null && this.grab.isValid()) {
         this.grab.remove();
      }

      super.setRemoved();
   }

   public int yaw() {
      return this.yaw;
   }

   public int pitch() {
      return this.pitch;
   }

   public void aim(int yawSteps, int pitchSteps) {
      int y;
      for(y = this.yaw + yawSteps * 15; y > 180; y -= 360) {
      }

      while(y <= -180) {
         y += 360;
      }

      this.yaw = y;
      this.pitch = Math.max(-90, Math.min(90, this.pitch + pitchSteps * 15));
      this.changed();
   }

   public void fire(long until) {
      this.firingUntil = until;
      this.changed();
   }

   public boolean firing() {
      return this.level != null && this.level.getGameTime() < this.firingUntil;
   }

   public Matrix4f engineTransform(BlockState state) {
      return engineTransform(state, (float)this.yaw, (float)this.pitch);
   }

   public Matrix4f shownTransform(BlockState state, float partialTick) {
      float dy = this.shownYaw - this.shownYawOld;
      if (dy > 180.0F) {
         dy -= 360.0F;
      }

      if (dy < -180.0F) {
         dy += 360.0F;
      }

      return engineTransform(state, this.shownYawOld + dy * partialTick, this.shownPitchOld + (this.shownPitch - this.shownPitchOld) * partialTick);
   }

   public static Matrix4f engineTransform(BlockState state, float yaw, float pitch) {
      Matrix4f m = (new Matrix4f()).translate(0.5F, 0.5F, 0.5F).rotateY((float)Math.toRadians((double)(-JetMountBlock.rotY(state)))).rotateX((float)Math.toRadians((double)(-JetMountBlock.rotX(state)))).translate(-0.5F, -0.5F, -0.5F).translate(ANCHOR).rotateY((float)Math.toRadians((double)yaw)).rotateX((float)Math.toRadians((double)pitch)).rotateX((float)Math.toRadians((double)-90.0F)).translate(-0.5F, -1.0F, -0.5F);
      return m;
   }

   public Vec3 nozzleAxis() {
      Vector3f d = this.engineTransform(this.getBlockState()).transformDirection(new Vector3f(0.0F, -1.0F, 0.0F)).normalize();
      return new Vec3((double)d.x, (double)d.y, (double)d.z);
   }

   public Vec3 nozzlePlot() {
      Vector3f p = this.engineTransform(this.getBlockState()).transformPosition(new Vector3f(0.5F, 0.0F, 0.5F));
      return Vec3.atLowerCornerOf(this.worldPosition).add((double)p.x, (double)p.y, (double)p.z);
   }

   public float jetPower(float partialTick) {
      return this.jetPowerOld + (this.jetPower - this.jetPowerOld) * partialTick;
   }

   void clientTick() {
      if (!this.shownSet) {
         this.shownYaw = this.shownYawOld = (float)this.yaw;
         this.shownPitch = this.shownPitchOld = (float)this.pitch;
         this.shownSet = true;
      }

      this.shownYawOld = this.shownYaw;
      this.shownPitchOld = this.shownPitch;

      float dy;
      for(dy = (float)this.yaw - this.shownYaw; dy > 180.0F; dy -= 360.0F) {
      }

      while(dy < -180.0F) {
         dy += 360.0F;
      }

      this.shownYaw += dy * 0.3F;
      if (this.shownYaw > 180.0F) {
         this.shownYaw -= 360.0F;
         this.shownYawOld -= 360.0F;
      } else if (this.shownYaw <= -180.0F) {
         this.shownYaw += 360.0F;
         this.shownYawOld += 360.0F;
      }

      this.shownPitch += ((float)this.pitch - this.shownPitch) * 0.3F;
      this.jetPowerOld = this.jetPower;
      this.jetPower = this.firing() ? Math.min(1.0F, this.jetPower + 0.34F) : Math.max(0.0F, this.jetPower - 0.08F);
      this.spikeTimeOld = this.spikeTime;
      this.spikeTime = this.gripping ? Math.min(0.5F, this.spikeTime + 0.05F) : Math.max(0.0F, this.spikeTime - 0.05F);
      if (this.jetPower > 0.0F) {
         JetSounds.tick(this);
      }

   }

   private void changed() {
      this.setChanged();
      if (this.level != null && !this.level.isClientSide) {
         this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
      }

   }

   protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
      super.saveAdditional(tag, registries);
      tag.putString("attachment", this.attachment.name());
      tag.putBoolean("gripping", this.gripping);
      tag.putInt("yaw", this.yaw);
      tag.putInt("pitch", this.pitch);
      tag.putLong("firing", this.firingUntil);
   }

   protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
      super.loadAdditional(tag, registries);
      Attachment a = JetMountBlockEntity.Attachment.NONE;
      if (tag.contains("attachment")) {
         try {
            a = JetMountBlockEntity.Attachment.valueOf(tag.getString("attachment"));
         } catch (IllegalArgumentException var5) {
         }
      } else if (tag.getBoolean("engine")) {
         a = JetMountBlockEntity.Attachment.JET;
      }

      this.attachment = a;
      this.gripping = tag.getBoolean("gripping");
      this.yaw = tag.getInt("yaw");
      this.pitch = tag.getInt("pitch");
      this.firingUntil = tag.contains("firing") ? tag.getLong("firing") : Long.MIN_VALUE;
   }

   public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
      return this.saveWithoutMetadata(registries);
   }

   public Packet<ClientGamePacketListener> getUpdatePacket() {
      return ClientboundBlockEntityDataPacket.create(this);
   }

   public static enum Attachment {
      NONE,
      JET,
      SPIKE;
   }
}
