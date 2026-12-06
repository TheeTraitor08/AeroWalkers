package aerowalker.engine.content;

import aerowalker.engine.ModContent;
import aerowalker.engine.walker.BuiltLegAssembler;
import aerowalker.engine.walker.WalkerCopy;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.ryanhcode.sable.api.schematic.SubLevelSchematicSerializationContext.Type;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

public class LegJointBlockEntity extends SmartBlockEntity implements dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor {
   public static final int OFFSET_STEP = 5;
   public static final int MAX_POSE = 90;
   private @Nullable UUID child;
   private @Nullable Vector3f axis;
   private @Nullable Direction mount;
   private @Nullable Direction locked;
   private int restOffset;
   private boolean inArm;
   private boolean still;
   private LimbMode limbMode = LimbMode.LEG;

   public LegJointBlockEntity(BlockPos pos, BlockState state) {
      super((BlockEntityType)ModContent.LEG_JOINT_BE.get(), pos, state);
   }

   public void addBehaviours(List<BlockEntityBehaviour> behaviours) {

   }

   public LimbMode limbMode() {
      return limbMode;
   }

   public @Nullable UUID child() {
      return this.child;
   }

   public @Nullable Vector3f axis() {
      return this.axis;
   }

   public @Nullable Direction mount() {
      return this.locked != null ? this.locked : this.mount;
   }

   public @Nullable Direction locked() {
      return this.locked;
   }

   public void setLocked(@Nullable Direction side) {
      this.locked = side;
      this.changed();
   }

   public int restOffset() {
      return this.restOffset;
   }

   public boolean inArm() {
      return this.inArm || this.limbMode() == LimbMode.ARM;
   }

   public void setInArm(boolean arm) {
      if (arm != this.inArm) {
         this.inArm = arm;
         this.changed();
      }
   }

   public boolean still() {
      return this.still;
   }

   public void setStill(boolean still) {
      this.still = still;
      this.changed();
   }

   public int setRestOffset(int degrees) {
      if (aerowalker.legs.OffsetterSettings.isOffsetter(this)) return 0;

      this.restOffset = Math.max(-90, Math.min(90, degrees));
      this.changed();
      return this.restOffset;
   }

   public void setChild(@Nullable UUID child, @Nullable Vec3 axis, @Nullable Direction mount) {
      boolean sameAxis = axis == null ? this.axis == null : this.axis != null && this.axis.distanceSquared((float)axis.x, (float)axis.y, (float)axis.z) < 1.0E-6F;
      if (!Objects.equals(child, this.child) || !sameAxis || mount != this.mount) {
         this.child = child;
         this.axis = axis == null ? null : new Vector3f((float)axis.x, (float)axis.y, (float)axis.z);
         this.mount = mount;
         this.changed();
      }
   }

   private void changed() {
      this.setChanged();
      if (this.level != null && !this.level.isClientSide) {
         this.sendData();
      }

   }

   protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
      super.write(tag, registries, clientPacket);
      if (this.child != null) {
         tag.putUUID("child", this.child);
      }

      if (!clientPacket) {
         WalkerCopy.schematicJoint(tag, Type.SAVE);
      }

      if (this.axis != null) {
         tag.putFloat("ax", this.axis.x);
         tag.putFloat("ay", this.axis.y);
         tag.putFloat("az", this.axis.z);
      }

      if (this.mount != null) {
         tag.putByte("mount", (byte)this.mount.get3DDataValue());
      }

      if (this.restOffset != 0) {
         tag.putInt("offset", this.restOffset);
      }

      if (this.locked != null) {
         tag.putByte("lock", (byte)this.locked.get3DDataValue());
      }

      if (this.inArm) {
         tag.putBoolean("arm", true);
      }

      if (this.still) {
         tag.putBoolean("still", true);
      }


      tag.putInt("ScrollValue", limbMode.ordinal());
      if(aerowalker.legs.OffsetterSettings.isOffsetter(this)) tag.put(aerowalker.legs.MachineSettings.KEY,getPersistentData().getCompound(aerowalker.legs.MachineSettings.KEY).copy());
   }

   protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
      super.read(tag, registries, clientPacket);
      if (!clientPacket) {
         WalkerCopy.schematicJoint(tag, Type.PLACE);
      }

      this.child = tag.hasUUID("child") ? tag.getUUID("child") : null;
      this.axis = tag.contains("ax") ? new Vector3f(tag.getFloat("ax"), tag.getFloat("ay"), tag.getFloat("az")) : null;
      this.mount = tag.contains("mount") ? Direction.from3DDataValue(tag.getByte("mount")) : null;
      this.restOffset = Math.max(-90, Math.min(90, tag.getInt("offset")));
      this.locked = tag.contains("lock") ? Direction.from3DDataValue(tag.getByte("lock")) : null;
      this.inArm = tag.getBoolean("arm");
      this.still = tag.getBoolean("still");

      limbMode = tag.getInt("ScrollValue") == 1 ? LimbMode.ARM : LimbMode.LEG;
      if(aerowalker.legs.OffsetterSettings.isOffsetter(this)&&tag.contains(aerowalker.legs.MachineSettings.KEY)) getPersistentData().put(aerowalker.legs.MachineSettings.KEY,tag.getCompound(aerowalker.legs.MachineSettings.KEY).copy());
   }

   public void setLimbMode(LimbMode mode) {
      if (limbMode != mode) { limbMode = Objects.requireNonNull(mode); changed(); BuiltLegAssembler.markEdited(); }
   }

   @Override public void tick(){super.tick();aerowalker.legs.StandaloneLimb.tick(this);}
   @Override public void invalidate(){aerowalker.legs.StandaloneLimb.release(this);super.invalidate();}
   public void sable$tick(dev.ryanhcode.sable.sublevel.ServerSubLevel sub){aerowalker.legs.StandaloneLimb.tick(this);}
   public Iterable<dev.ryanhcode.sable.sublevel.SubLevel> sable$getLoadingDependencies(){return aerowalker.legs.StandaloneLimb.dependencies(this);}
   public Iterable<dev.ryanhcode.sable.sublevel.SubLevel> sable$getConnectionDependencies(){return aerowalker.legs.StandaloneLimb.dependencies(this);}
}
