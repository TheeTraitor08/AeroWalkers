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
import java.util.HashSet;
import java.util.Set;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import net.minecraft.world.level.block.Rotation;
import aerowalker.engine.content.LegJointBlockEntity;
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

    



   public static boolean prepareDetachedMerge(ServerLevel level, ServerSubLevel root) {
      var remnants=get(level);
      UUID id=root.getUniqueId();
      CompoundTag data=remnants.entries.get(id);
      if(data==null||!data.getBoolean("detached"))return true;
      var container=SubLevelContainer.getContainer(level);
      if(container==null||root.isRemoved())return false;
      var tags=data.getList("legs",10);
      if(tags.size()!=1)return false;
      LegRuntime leg=LegRuntime.load(tags.getCompound(0));
      if(leg==null)return false;
      BuiltLeg b=leg.built;
      int first=data.getInt("firstJoint");
      if(first<0||first>b.joints.size()||b.segmentOffsets.length!=b.segments.size()||b.joints.size()!=b.segments.size()||b.restPivots.length!=b.joints.size())return false;
      int rootIndex=b.segments.indexOf(id);
      Vec3 rootOffset;
      if(rootIndex>=0){
         rootOffset=b.segmentOffsets[rootIndex];
         if(first>rootIndex+1)return false;
         first=rootIndex+1;
      }else if(first<b.joints.size()&&b.joints.get(first).parent.equals(id)){
         double[] pivot=b.restPivots[first];
         rootOffset=new Vec3(pivot[0],pivot[1],pivot[2]).subtract(b.joints.get(first).parentPlot);
      }else return false;
       
      if(first==b.joints.size()){remnants.entries.remove(id);remnants.setDirty();releaseRagdoll(id);return true;}
      record Move(ServerSubLevel body,BlockPos offset,Set<BlockPos> cells){}
      List<Move> moves=new ArrayList<>();Set<BlockPos> destinations=new HashSet<>();
      List<BlockPos> joints=new ArrayList<>();
      UUID parent=id;BlockPos parentShift=BlockPos.ZERO;
      long count=0,budget=aerowalker.engine.WalkersConfig.maxBlocks();
      for(int k=first;k<b.joints.size();k++){
         var joint=b.joints.get(k);
         if(!joint.parent.equals(parent)||!joint.child.equals(b.segments.get(k)))return false;
         BlockPos mount=BlockPos.containing(joint.parentPlot);
         if(!level.isLoaded(mount)||!LegAnchorLinks.jointPresent(level,joint)
            ||!(level.getBlockEntity(mount) instanceof LegJointBlockEntity jbe)||!joint.child.equals(jbe.child()))return false;
         if(!(container.getSubLevel(joint.child) instanceof ServerSubLevel child)||child.isRemoved()
            ||WalkerTracker.isWalkerBody(level,joint.child)||ConstraintGuard.empty(child))return false;
         Vec3 delta=b.segmentOffsets[k].subtract(rootOffset);
         BlockPos shift=BlockPos.containing(Math.round(delta.x),Math.round(delta.y),Math.round(delta.z));
         joints.add(mount.offset(parentShift));
         var box=child.getPlot().getBoundingBox();
         long sx=(long)box.maxX()-box.minX()+1,sy=(long)box.maxY()-box.minY()+1,sz=(long)box.maxZ()-box.minZ()+1;
         if(sx<=0||sy<=0||sz<=0||sx>budget||sy>budget||sz>budget||sx*sy>budget*16||sx*sy*sz>budget*16)return false;
         Set<BlockPos> cells=new java.util.LinkedHashSet<>();
         for(int x=box.minX();x<=box.maxX();x++)for(int y=box.minY();y<=box.maxY();y++)for(int z=box.minZ();z<=box.maxZ();z++){
            var source=new BlockPos(x,y,z);
            if(!level.isLoaded(source))return false;
            if(level.getBlockState(source).isAir())continue;
            if(Sable.HELPER.getContaining(level,source)!=child)return false;
            var target=source.offset(shift);
            var owner=Sable.HELPER.getContaining(level,target);
            if(!level.isLoaded(target)||!level.getBlockState(target).isAir()||(owner!=null&&owner!=root)||!destinations.add(target)||++count>budget)return false;
            cells.add(source);
         }
         if(cells.isEmpty())return false;
         moves.add(new Move(child,shift,cells));parent=joint.child;parentShift=shift;
      }
       
       
      var rootBox=root.getPlot().getBoundingBox();
      long rx=(long)rootBox.maxX()-rootBox.minX()+1,ry=(long)rootBox.maxY()-rootBox.minY()+1,rz=(long)rootBox.maxZ()-rootBox.minZ()+1;
      if(rx<=0||ry<=0||rz<=0||rx>budget||ry>budget||rz>budget||rx*ry>budget*16||rx*ry*rz>budget*16)return false;
      for(int x=rootBox.minX();x<=rootBox.maxX();x++)for(int y=rootBox.minY();y<=rootBox.maxY();y++)for(int z=rootBox.minZ();z<=rootBox.maxZ();z++){
         var pos=new BlockPos(x,y,z);if(!level.isLoaded(pos))return false;
         if(!level.getBlockState(pos).isAir()&&++count>budget)return false;
      }
      releaseRagdoll(id);
       
       
      for(int i=moves.size()-1;i>=0;i--){
         Move move=moves.get(i);BlockPos anchor=move.cells().iterator().next();
         BuiltLegAssembler.moveWithGlue(level,new SubLevelAssemblyHelper.AssemblyTransform(anchor,anchor.offset(move.offset()),0,Rotation.NONE,level),move.cells());
         WalkerCargo.dropEmptied(move.body());
      }
      for(BlockPos pos:joints)if(level.getBlockEntity(pos) instanceof LegJointBlockEntity jbe)jbe.setChild(null,null,jbe.mount());
      remnants.entries.remove(id);remnants.setDirty();BuiltLegAssembler.markEdited();
      return true;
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
