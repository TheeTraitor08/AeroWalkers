package aerowalker.engine.walker;

import aerowalker.engine.WalkerEngine;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.api.physics.constraint.FreeConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.api.physics.constraint.RotaryConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.RotaryConstraintHandle;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.slf4j.Logger;

public final class WalkerRemnants extends SavedData {
   private static final String NAME = aerowalker.RegistryMigration.REMNANTS_DATA;
   private static final double JOINT_DAMPING = (double)1.5F;
   private final Map<UUID, CompoundTag> entries = new HashMap<>();
   private static final Map<UUID, List<PhysicsConstraintHandle>> RAGDOLLS = new HashMap<>();
   private static final java.util.Set<UUID> GRACE = new java.util.HashSet<>();

   private WalkerRemnants() {
   }

   private static WalkerRemnants get(ServerLevel level) {
      return (WalkerRemnants)level.getDataStorage().computeIfAbsent(new SavedData.Factory<WalkerRemnants>(WalkerRemnants::new, WalkerRemnants::load, (DataFixTypes)null), aerowalker.RegistryMigration.REMNANTS_DATA);
   }

   private static WalkerRemnants load(CompoundTag tag, HolderLookup.Provider registries) {
      WalkerRemnants data = new WalkerRemnants();

      for(Tag t : tag.getList("walkers", 10)) {
         CompoundTag c = (CompoundTag)t;
         if (c.hasUUID("hull")) {
            data.entries.put(c.getUUID("hull"), c.getCompound("data"));
         }
      }

      return data;
   }

   public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
      ListTag list = new ListTag();

      for(Map.Entry<UUID, CompoundTag> e : this.entries.entrySet()) {
         CompoundTag c = new CompoundTag();
         c.putUUID("hull", (UUID)e.getKey());
         c.put("data", (Tag)e.getValue());
         list.add(c);
      }

      tag.put("walkers", list);
      return tag;
   }

   public static void store(ServerLevel level, ServerSubLevel hull, WalkerCoreBlockEntity core) {
      CompoundTag data = new CompoundTag();
      data.putLong("core", core.getBlockPos().asLong());
      data.put("legs", core.saveLegs());
      data.putLong("graceUntil",level.getGameTime()+300L);
      WalkerRemnants remnants = get(level);
      remnants.entries.put(hull.getUniqueId(), data);
      remnants.setDirty();
      releaseRagdoll(hull.getUniqueId());
      var container=SubLevelContainer.getContainer(level);
      if(container!=null){RAGDOLLS.put(hull.getUniqueId(),buildRagdoll(container,data,true));GRACE.add(hull.getUniqueId());}
   }

   static void storeDetached(ServerLevel level,LegRuntime leg,UUID root,int firstJoint) {
      if(firstJoint<0||firstJoint>=leg.built.joints.size())return;
      var data=new CompoundTag();var legs=new ListTag();legs.add(leg.save());data.put("legs",legs);
      data.putInt("firstJoint",firstJoint);data.putBoolean("detached",true);
      var remnants=get(level);remnants.entries.put(root,data);remnants.setDirty();
      releaseRagdoll(root);
      var container=SubLevelContainer.getContainer(level);
      if(container!=null)RAGDOLLS.put(root,buildRagdoll(container,data,false));
   }

   public static void adopt(WalkerCoreBlockEntity core, ServerLevel level, ServerSubLevel hull) {
      WalkerRemnants remnants = get(level);
      CompoundTag data = (CompoundTag)remnants.entries.remove(hull.getUniqueId());
      if (data != null) {
         remnants.setDirty();
         releaseRagdoll(hull.getUniqueId());
         if(data.getBoolean("detached"))return;
         BlockPos oldCore = BlockPos.of(data.getLong("core"));
         Vec3 shift = Vec3.atLowerCornerOf(oldCore.subtract(core.getBlockPos()));
         List<LegRuntime> legs = new ArrayList<>();

         for(Tag t : data.getList("legs", 10)) {
            LegRuntime leg = LegRuntime.load((CompoundTag)t);
            if (leg != null) {
               BuiltLeg b = leg.built;

               for(double[] p : b.restPivots) {
                  p[0] += shift.x;
                  p[1] += shift.y;
                  p[2] += shift.z;
               }

               double[] var10000 = b.restFoot;
               var10000[0] += shift.x;
               var10000 = b.restFoot;
               var10000[1] += shift.y;
               var10000 = b.restFoot;
               var10000[2] += shift.z;
               if (b.standFoot != b.restFoot) {
                  var10000 = b.standFoot;
                  var10000[0] += shift.x;
                  var10000 = b.standFoot;
                  var10000[1] += shift.y;
                  var10000 = b.standFoot;
                  var10000[2] += shift.z;
               }

               for(int i = 0; i < b.segmentOffsets.length; ++i) {
                  b.segmentOffsets[i] = b.segmentOffsets[i].add(shift);
               }

               leg.state = LegRuntime.State.STANCE;
               leg.grounded = false;
               legs.add(leg);
            }
         }

         if (!legs.isEmpty()) {
            core.setLegs(legs);
            BuiltLegAssembler.rescan(core, level, hull);
            core.structureSignature = BuiltLegDriver.signature(core, level, hull);
            core.seenEdits = BuiltLegAssembler.edits();
            startFromHangingPose(core, level, hull);
            Logger var22 = WalkerEngine.LOGGER;
            String var10001 = "Walker core at {} took over {} limp legs";
            core.getBlockPos();
            Integer var10003 = core.legs.size();
         }
      }
   }

   private static void startFromHangingPose(WalkerCoreBlockEntity core, ServerLevel level, ServerSubLevel hull) {
      ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
      if (container != null) {
         for(LegRuntime leg : core.legs) {
            BuiltLeg b = leg.built;
            leg.grounded = false;
            leg.state = LegRuntime.State.STANCE;
            leg.anchor = hull.logicalPose().transformPosition(leg.hangFootLocal(core.getBlockPos()));
            Quaterniond parent = new Quaterniond(hull.logicalPose().orientation());

            for(int k = 0; k < b.joints.size() && k < b.segments.size(); ++k) {
               SubLevel seg = container.getSubLevel((UUID)b.segments.get(k));
               if (seg == null) {
                  break;
               }

               Quaterniond child = new Quaterniond(seg.logicalPose().orientation());
               Quaterniond rel = (new Quaterniond(parent)).conjugate().mul(child);
               double[] a = b.restAxes[k];
               double along = rel.x * a[0] + rel.y * a[1] + rel.z * a[2];
               b.angles[k] = WalkerBrain.wrap((double)2.0F * Math.atan2(along, rel.w));
               parent = child;
            }
         }

      }
   }

   public static void tick(ServerLevel level) {
      if (level.getGameTime() % 10L == 0L) {
         WalkerRemnants remnants = get(level);
         if (!remnants.entries.isEmpty()) {
            ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
            if (container != null) {
               for(Map.Entry<UUID, CompoundTag> e : remnants.entries.entrySet()) {
                  List<PhysicsConstraintHandle> live = (List)RAGDOLLS.get(e.getKey());
                  boolean grace=level.getGameTime()<e.getValue().getLong("graceUntil");
                  if (live == null || live.isEmpty() || GRACE.contains(e.getKey())!=grace || !live.stream().allMatch(PhysicsConstraintHandle::isValid)) {
                     releaseRagdoll((UUID)e.getKey());
                     SubLevel var7 = container.getSubLevel((UUID)e.getKey());
                     if (var7 instanceof ServerSubLevel) {
                        ServerSubLevel hull = (ServerSubLevel)var7;
                        if (!hull.isRemoved()) {
                           RAGDOLLS.put((UUID)e.getKey(), buildRagdoll(container, (CompoundTag)e.getValue(),grace));
                           if(grace)GRACE.add(e.getKey());
                        }
                     }
                  }
               }

            }
         }
      }
   }

   private static List<PhysicsConstraintHandle> buildRagdoll(ServerSubLevelContainer container, CompoundTag data,boolean grace) {
      PhysicsPipeline pipeline = container.physicsSystem().getPipeline();
      List<PhysicsConstraintHandle> out = new ArrayList<>();

      for(Tag t : data.getList("legs", 10)) {
         LegRuntime leg = LegRuntime.load((CompoundTag)t);
         if (leg != null) {
            BuiltLeg b = leg.built;

            int start=Math.max(0,data.getInt("firstJoint"));
            for(int k = start; k < b.joints.size(); ++k) {
               BuiltLeg.Joint j = (BuiltLeg.Joint)b.joints.get(k);
               ServerSubLevel parent = body(container, j.parent);
               ServerSubLevel child = body(container, j.child);
               if (parent != null && child != null && !ConstraintGuard.empty(parent) && !ConstraintGuard.empty(child) && LegAnchorLinks.jointPresent(parent.getLevel(),j)) {
                  try {
                  if(grace){
                     var relative=new Quaterniond(parent.logicalPose().orientation()).conjugate().mul(child.logicalPose().orientation());
                     var held=pipeline.addConstraint(parent,child,new dev.ryanhcode.sable.api.physics.constraint.FixedConstraintConfiguration(new Vector3d(j.parentPlot.x,j.parentPlot.y,j.parentPlot.z),new Vector3d(j.childPlot.x,j.childPlot.y,j.childPlot.z),relative));
                     if(held!=null){held.setContactsEnabled(false);out.add(held);} continue;
                  }
                  Vector3d axis = (new Vector3d(j.axis.x, j.axis.y, j.axis.z)).normalize();
                  var frame=new Quaterniond().rotationTo(new Vector3d(1,0,0),axis);
                  var hinge=pipeline.addConstraint(parent,child,new dev.ryanhcode.sable.api.physics.constraint.GenericConstraintConfiguration(new Vector3d(j.parentPlot.x,j.parentPlot.y,j.parentPlot.z),new Vector3d(j.childPlot.x,j.childPlot.y,j.childPlot.z),frame,new Quaterniond(frame),java.util.EnumSet.of(dev.ryanhcode.sable.api.physics.constraint.ConstraintJointAxis.LINEAR_X,dev.ryanhcode.sable.api.physics.constraint.ConstraintJointAxis.LINEAR_Y,dev.ryanhcode.sable.api.physics.constraint.ConstraintJointAxis.LINEAR_Z,dev.ryanhcode.sable.api.physics.constraint.ConstraintJointAxis.ANGULAR_Y,dev.ryanhcode.sable.api.physics.constraint.ConstraintJointAxis.ANGULAR_Z)));
                  if (hinge != null) {
                     hinge.setContactsEnabled(false);
                     var limits=aerowalker.legs.LegSettings.limits(parent.getLevel().getBlockEntity(BlockPos.containing(j.parentPlot)));
                     hinge.setLimit(dev.ryanhcode.sable.api.physics.constraint.ConstraintJointAxis.ANGULAR_X,limits.min(),limits.max());
                     hinge.setMotor(RotaryConstraintHandle.DEFAULT_AXIS, (double)0.0F, (double)0.0F, (double)1.5F, false, (double)0.0F);
                     out.add(hinge);
                     if (k > start) {
                        ServerSubLevel hull = body(container, ((BuiltLeg.Joint)b.joints.get(start)).parent);
                        if (hull != null && hull != child) {
                           PhysicsConstraintHandle filter = pipeline.addConstraint(hull, child, new FreeConstraintConfiguration(new Vector3d(((BuiltLeg.Joint)b.joints.get(start)).parentPlot.x, ((BuiltLeg.Joint)b.joints.get(start)).parentPlot.y, ((BuiltLeg.Joint)b.joints.get(start)).parentPlot.z), new Vector3d(j.childPlot.x, j.childPlot.y, j.childPlot.z), new Quaterniond()));
                           if (filter != null) {
                              filter.setContactsEnabled(false);
                              out.add(filter);
                           }
                        }
                     }
                  }
                  } catch (RuntimeException invalidAnchor) {   }
               }
            }
         }
      }

      return out;
   }

   private static void releaseRagdoll(UUID hull) {
      GRACE.remove(hull);
      List<PhysicsConstraintHandle> live = (List)RAGDOLLS.remove(hull);
      if (live != null) {
         for(PhysicsConstraintHandle h : live) {
            if (h.isValid()) {
               h.remove();
            }
         }
      }

   }

   private static @Nullable ServerSubLevel body(ServerSubLevelContainer container, UUID id) {
      SubLevel var3 = container.getSubLevel(id);
      ServerSubLevel var10000;
      if (var3 instanceof ServerSubLevel s) {
         if (!s.isRemoved()) {
            var10000 = s;
            return var10000;
         }
      }

      var10000 = null;
      return var10000;
   }

   public static void clear() {
      RAGDOLLS.clear(); GRACE.clear();
   }
}
