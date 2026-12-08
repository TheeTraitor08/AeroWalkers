package aerowalker.engine.walker;

import aerowalker.engine.content.WalkerCoreBlockEntity;
import aerowalker.engine.core.JointChain;
import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.api.physics.PhysicsPipelineBody;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.FreeConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.physics.mass.MassData;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.joml.Vector3dc;

public final class BuiltLegDriver {
   private static final double MAX_SPEED = (double)40.0F;
   private static final double MAX_JOINT_STEP = 0.2;
   private static final double MANUAL_JOINT_STEP = 0.15;
   private static final double MANUAL_HAND_STEP = 0.08;

   private BuiltLegDriver() {
   }

   public static boolean ensureContactFilters(WalkerCoreBlockEntity be, ServerLevel level) {
      ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
      if (container == null) {
         return false;
      } else {
         PhysicsPipeline pipeline = container.physicsSystem().getPipeline();
         boolean all = true;

         for(LegRuntime leg : be.legs) {
            BuiltLeg built = leg.built;
            int count = Math.min(built.joints.size(),built.segments.size());
            long expected = (long)count*(count+1)/2;
            if (count>0 && (built.contactFilters.size()!=expected || !built.contactFilters.stream().allMatch(PhysicsConstraintHandle::isValid))) {
               releaseFilters(built);
               ServerSubLevel hull = sub(container, ((BuiltLeg.Joint)built.joints.get(0)).parent);
               if (hull == null) {
                  all = false;
               } else {
                  Vec3 hullAnchor = ((BuiltLeg.Joint)built.joints.get(0)).parentPlot;

                  for(int k = 0; k < built.segments.size() && k < built.joints.size(); ++k) {
                     ServerSubLevel seg = sub(container, (UUID)built.segments.get(k));
                     if (seg == null) {
                        all = false;
                     } else {
                        Vec3 segAnchor = ((BuiltLeg.Joint)built.joints.get(k)).childPlot;
                        all &= addFilter(pipeline, built, hull, seg, hullAnchor, segAnchor);

                        int first = 0;
                        for(int j=first;j<k;j++) {
                           ServerSubLevel parent = sub(container, built.segments.get(j));
                           if(parent!=null) all &= addFilter(pipeline,built,parent,seg,built.joints.get(j).childPlot,segAnchor);
                           else all=false;
                        }
                     }
                  }
               }
            }
         }

         return ensureCrossFilters(be, container, pipeline) && all;
      }
   }

   private static boolean ensureCrossFilters(WalkerCoreBlockEntity be, ServerSubLevelContainer container, PhysicsPipeline pipeline) {
      long expected=0, prior=0;
      for(LegRuntime leg:be.legs){long n=Math.min(leg.built.segments.size(),leg.built.joints.size());expected+=prior*n;prior+=n;}
      if (be.crossFilters.size()==expected && be.crossFilters.stream().allMatch(PhysicsConstraintHandle::isValid)) {
         return true;
      } else {
         for(PhysicsConstraintHandle h : be.crossFilters) {
            if (h.isValid()) {
               h.remove();
            }
         }

         be.crossFilters.clear();
         boolean all = true;

         for(int i = 0; i < be.legs.size(); ++i) {
            BuiltLeg a = ((LegRuntime)be.legs.get(i)).built;

            for(int j = i + 1; j < be.legs.size(); ++j) {
               BuiltLeg b = ((LegRuntime)be.legs.get(j)).built;

               for(int ka = 0; ka < a.segments.size() && ka < a.joints.size(); ++ka) {
                  ServerSubLevel sa = sub(container, (UUID)a.segments.get(ka));
                  if (sa == null) {
                     all = false;
                  } else {
                     for(int kb = 0; kb < b.segments.size() && kb < b.joints.size(); ++kb) {
                        ServerSubLevel sb = sub(container, (UUID)b.segments.get(kb));
                        if (sb == null) {
                           all = false;
                        } else if (!ConstraintGuard.empty(sa) && !ConstraintGuard.empty(sb)) {
                           Vec3 pa = ((BuiltLeg.Joint)a.joints.get(ka)).childPlot;
                           Vec3 pb = ((BuiltLeg.Joint)b.joints.get(kb)).childPlot;
                           PhysicsConstraintHandle h = safeFilter(pipeline, sa, sb, pa, pb);
                           if (h != null && h.isValid()) {
                              h.setContactsEnabled(false);
                              be.crossFilters.add(h);
                           } else all=false;
                        } else all=false;
                     }
                  }
               }
            }
         }

         return all;
      }
   }

   private static boolean addFilter(PhysicsPipeline pipeline, BuiltLeg built, ServerSubLevel a, ServerSubLevel b, Vec3 anchorA, Vec3 anchorB) {
      if (!ConstraintGuard.empty(a) && !ConstraintGuard.empty(b)) {
         PhysicsConstraintHandle h = safeFilter(pipeline, a, b, anchorA, anchorB);
         if (h != null && h.isValid()) {
            h.setContactsEnabled(false);
            built.contactFilters.add(h);
            return true;
         }

      }
      return false;
   }

   private static @Nullable PhysicsConstraintHandle safeFilter(PhysicsPipeline pipeline, ServerSubLevel a, ServerSubLevel b, Vec3 p, Vec3 q) {
      if (a == b || ConstraintGuard.empty(a) || ConstraintGuard.empty(b)) return null;
      try {
         return pipeline.addConstraint(a,b,new FreeConstraintConfiguration(new Vector3d(p.x,p.y,p.z),new Vector3d(q.x,q.y,q.z),new Quaterniond()));
      } catch (IllegalArgumentException | IllegalStateException failure) {

         return null;
      }
   }

   public static void solve(WalkerCoreBlockEntity be, ServerSubLevel body, long time) {
      aerowalker.legs.OffsetterSettings.enforce(be);
      if(!be.flying&&!be.swimming)aerowalker.legs.LegSettings.enter(be);else aerowalker.legs.LegSettings.leave();
      try { aerowalker.legs.LimbIK.begin(be,body);
      BlockPos core = be.getBlockPos();
      Pose3dc framePose = WalkerFrame.pose(body.logicalPose(), be.toSurface, WalkerFrame.scaleOf(body.logicalPose()));

      for(LegRuntime leg : aerowalker.legs.LimbIK.unmanaged(be)) {
         if (leg.damaged) continue;
         if (!leg.arm || leg.manualFoot != null || leg.grip != null) {
            BuiltLeg built = leg.built;
            if (leg.grip != null && leg.grip.segment() < built.segmentOffsets.length) {
               WalkerCargo.Grip grip = leg.grip;
               Vec3 off = built.segmentOffsets[grip.segment()];
               double[] rest = new double[]{grip.plot().x + off.x, grip.plot().y + off.y, grip.plot().z + off.z};
               Vec3 at = framePose.transformPositionInverse(grip.world().scale((double)1.0F / WalkerFrame.scaleOf(body.logicalPose()))).subtract(Vec3.atLowerCornerOf(core));
               double[] goal = (double[])built.angles.clone();
               leg.gripStrain = built.chain.solvePoint(grip.segment(), rest, new double[]{at.x, at.y, at.z}, goal, 10);

               for(int i = 0; i < goal.length; ++i) {
                  double[] var35 = built.angles;
                  var35[i] += Math.max(-0.2, Math.min(0.2, goal[i] - built.angles[i]));
               }
            } else {
               if (!leg.arm && !leg.heldElsewhere()) {
                  if(projectedMode(be)) originalGroundIK(be,body,leg,framePose,time);
                  else solveWalkingPose(be, body, leg, framePose, time);
                  continue;
               }
               Vec3 t = leg.airFootLocal(core, (double)time, framePose::transformPositionInverse).subtract(Vec3.atLowerCornerOf(core));
               double[] goal = built.angles.clone();
               JointChain chain = leg.arm && leg.armChain != null ? leg.armChain : built.chain;
               chain.solve(new double[]{t.x,t.y,t.z},goal,10);
               for(int i=0;i<goal.length;i++) built.angles[i] += Math.max(-.15,Math.min(.15,goal[i]-built.angles[i]));
            }
         }
      }

      } finally {try{aerowalker.legs.OffsetterSettings.enforce(be);aerowalker.legs.LimbIK.end();}finally{aerowalker.legs.LegSettings.leave();}}
   }

   public static boolean projectedMode(WalkerCoreBlockEntity c) {
      return !c.flying && !c.swimming && !c.climbing && !c.folded && !aerowalker.linkage.ConvoyFuelBalance.linked(c) && !aerowalker.legs.FootModes.amphibious(c,c.walking());
   }
   private static void originalGroundIK(WalkerCoreBlockEntity be, ServerSubLevel hull, LegRuntime leg, Pose3dc frame, long time) {
      if(!be.upright() || !be.groundPoseValid(hull)) return;
      BuiltLeg b=leg.built;
      BlockPos core=be.getBlockPos();
      Vec3 foot = leg.state==LegRuntime.State.STANCE && !leg.grounded && !leg.groundSeek
          ? frame.transformPosition(leg.airFootLocal(core,be.gaitSampleTime,frame::transformPositionInverse))
          : leg.footWorld(be.gaitSampleTime).add(0,.04,0);
      Vec3 target=frame.transformPositionInverse(foot).subtract(Vec3.atLowerCornerOf(core));
      double[] goal=b.angles.clone();
      if(b.dynamicFoot()) aerowalker.legs.DynamicFeet.solve(be,hull,leg,frame,foot,target,goal);
      else b.chain.solveRobust(new double[]{target.x,target.y,target.z},goal,6,.05);
      if(finite(goal)) for(int i=0;i<goal.length;i++) {
          
         if(b.dynamicFoot() && i==goal.length-1) b.angles[i]=goal[i];
         else b.angles[i]+=Math.max(-.2,Math.min(.2,goal[i]-b.angles[i]));
      }
   }
   private static Map<UUID, WalkerCargo.Pose> projectedGround(WalkerCoreBlockEntity be, ServerSubLevel body, double dt) {
      Map<UUID, WalkerCargo.Pose> posed = new HashMap();
      Level var6 = be.getLevel();
      if (!(var6 instanceof ServerLevel level)) {
         return posed;
      } else {
         ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
         if (container == null) {
            return posed;
         } else {
            Quaterniondc qBody = body.logicalPose().orientation();
            Vec3 coreCorner = Vec3.atLowerCornerOf(be.getBlockPos());

            for(LegRuntime leg : be.legs) {
               if (leg.arm || leg.damaged || leg.heldElsewhere()) continue;
               BuiltLeg built = leg.built;
               int n = Math.min(Math.min(built.segments.size(), built.joints.size()), built.segmentOffsets.length);
               if (finite(built.angles) && finite((Vector3dc)body.logicalPose().position())) {
                  if (built.prevDesired == null || built.prevDesired.length != n) {
                     built.prevDesired = new Vec3[n];
                     built.prevDesiredRot = new Quaterniond[n];
                  }

                  double[] pose = aerowalker.animation.LegAnimations.pose(be,leg,built.angles);
                  double[][] pts = built.chain.forward(pose, null);
                  Quaterniond q = new Quaterniond();

                  for(int k = 0; k < n; ++k) {
                     double[] a = built.restAxes[k];
                     q.mul((new Quaterniond()).fromAxisAngleRad(a[0], a[1], a[2], pose[k]));
                     ServerSubLevel seg = sub(container, (UUID)built.segments.get(k));
                     if (seg != null && !ConstraintGuard.empty(seg)) {
                        RigidBodyHandle h = RigidBodyHandle.of(seg);
                        if (h != null && h.isValid()) {
                           Vector3dc origin = seg.logicalPose().rotationPoint();
                           Vec3 off = built.segmentOffsets[k];
                           double[] pr = built.restPivots[k];
                           double[] pc = pts[k];
                           Vector3d rel = q.transform(new Vector3d(origin.x() + off.x - pr[0], origin.y() + off.y - pr[1], origin.z() + off.z - pr[2])).add(pc[0], pc[1], pc[2]);
                           Vec3 desired = body.logicalPose().transformPosition(coreCorner.add(rel.x, rel.y, rel.z));
                           Quaterniond qDesired = (new Quaterniond(qBody)).mul(q);
                           Vec3 prev = built.prevDesired[k];
                           Vector3d v = prev == null ? new Vector3d() : new Vector3d((desired.x - prev.x) / dt, (desired.y - prev.y) / dt, (desired.z - prev.z) / dt);
                           if (v.length() > (double)40.0F) {
                              v.normalize((double)40.0F);
                           }

                           Quaterniond prevRot = built.prevDesiredRot[k];
                           Vector3d w = new Vector3d();
                           if (prevRot != null) {
                              Quaterniond d = (new Quaterniond(qDesired)).mul((new Quaterniond(prevRot)).conjugate());
                              if (d.w < (double)0.0F) {
                                 d.set(-d.x, -d.y, -d.z, -d.w);
                              }

                              double sh = Math.sqrt(d.x * d.x + d.y * d.y + d.z * d.z);
                              if (sh > 1.0E-9) {
                                 w = (new Vector3d(d.x, d.y, d.z)).mul((double)2.0F * Math.atan2(sh, d.w) / sh / dt);
                              }

                              if (w.length() > (double)40.0F) {
                                 w.normalize((double)40.0F);
                              }
                           }

                           built.prevDesired[k] = desired;
                           built.prevDesiredRot[k] = new Quaterniond(qDesired);
                           h.teleport(new Vector3d(desired.x, desired.y, desired.z), qDesired);
                           

                           Vector3d vNow = h.getLinearVelocity(new Vector3d());
                           Vector3d wNow = h.getAngularVelocity(new Vector3d());
                           posed.put((UUID)built.segments.get(k), new WalkerCargo.Pose(new Vector3d(desired.x, desired.y, desired.z), new Quaterniond(qDesired), new Vector3d(origin), new Vector3d(v), new Vector3d(w)));
                           h.addLinearAndAngularVelocity(v.sub(vNow, new Vector3d()), w.sub(wNow, new Vector3d()));
                        }
                     }
                  }
                  WalkerSnap.connected(be,body,leg,pose);
               } else {
                  
                  Arrays.fill(built.angles, (double)0.0F);
                  built.prevDesired = null;
               }
            }

            return posed;
         }
      }
   }

   static void solveWalkingPose(WalkerCoreBlockEntity be, ServerSubLevel hull, LegRuntime leg, Pose3dc frame, long time) {
      if (leg.arm || leg.damaged || leg.heldElsewhere() || !be.groundPoseValid(hull)&&!be.climbing) return;
      BuiltLeg b=leg.built;
      GroundLimbSafety.configure(be,leg);
      BlockPos core=be.getBlockPos();
      boolean ground=be.upright()&&!be.climbing&&!be.flying&&!be.swimming&&!be.folded&&be.airTicks==0&&!leg.jumpReleased;
      boolean planted=leg.state==LegRuntime.State.STANCE&&leg.grounded;

      if(FootContactDrive.standaloneGround(be)&&!leg.jumpReleased&&leg.actualFoot!=null){
         double depth=FootTerrainGuard.solePenetration(be,hull,leg);
         if(Double.isFinite(depth)&&depth>.08){
            Vec3 current=leg.actualFoot;
            Vec3 hip=frame.transformPosition(leg.hipLocal(core));
            double lift=Math.min(.35,Math.max(.12,depth+.04));
            Vec3 raised=current.add(0,lift,0);
            if(raised.y<hip.y-.08){
               double[] prior=b.lastAppliedAngles!=null?b.lastAppliedAngles.clone():b.angles.clone();
               double[] goal=prior.clone();
               double[] oldAxis=b.dynamicFoot()?b.restAxes[goal.length-1].clone():null;
               solveTarget(be,hull,leg,frame,raised,frame.transformPositionInverse(raised).subtract(Vec3.atLowerCornerOf(core)),goal);
               double[] next=GroundLimbSafety.boundedPose(be,hull,leg,prior,goal,.10);
               if(next!=null&&!java.util.Arrays.equals(next,prior)){
                  System.arraycopy(next,0,b.angles,0,next.length);

                  leg.grounded=false;leg.groundSeek=true;leg.anchor=raised;
                  return;
               }
               restoreAnkle(b,oldAxis);
            }
         }
      }
      boolean airborneDrop=false;
      if(FootContactDrive.standaloneGround(be)&&!planted&&be.stanceCount==0){
         var body=RigidBodyHandle.of(hull);
         if(body!=null&&body.isValid())airborneDrop=be.airTicks>0||be.toSurface.transform(body.getLinearVelocity(new Vector3d())).y<-.20;
      }
      if(airborneDrop){

         Vec3 local=leg.neutralLocal(core);
         if(leg.jumpReleased)local=leg.airFootLocal(core,be.gaitSampleTime,frame::transformPositionInverse);
         Vec3 world=frame.transformPosition(local);
         double[] prior=b.lastAppliedAngles!=null?b.lastAppliedAngles.clone():b.angles.clone();
         double[] goal=prior.clone();
         double[] oldAxis=b.dynamicFoot()?b.restAxes[goal.length-1].clone():null;
         Vec3 target=local.subtract(Vec3.atLowerCornerOf(core));
         solveTarget(be,hull,leg,frame,world,target,goal);
         double[] next=GroundLimbSafety.boundedPose(be,hull,leg,prior,goal,.10);
         if(next!=null)System.arraycopy(next,0,b.angles,0,next.length);
         else {restoreAnkle(b,oldAxis);System.arraycopy(prior,0,b.angles,0,prior.length);}
         return;
      }
      Vec3 foot;
      if(FootContactDrive.standaloneGround(be)&&leg.escapingTree(time)){
         leg.grounded=false;leg.groundSeek=false;planted=false;
         foot=frame.transformPosition(leg.neutralLocal(core));
      }
      else if (planted) foot=leg.anchor;
      else if (leg.state==LegRuntime.State.SWING) foot=leg.footWorld(be.gaitSampleTime);
      else if (ground&&leg.groundSeek) foot=leg.anchor;
      else foot=frame.transformPosition(leg.airFootLocal(core,be.gaitSampleTime,frame::transformPositionInverse));

      if (!be.flying && !be.climbing && !be.swimming && !be.folded && !leg.jumpReleased && !(FootContactDrive.standaloneGround(be)&&leg.escapingTree(time))) {
         TerrainProbe.Ground surface=aerowalker.legs.GroundProbe.plannedContact(be,hull,leg,foot,
            Math.min(2,Math.max(.5,leg.gait().stepHeight())),.12);
         if(surface!=null && surface.point().y>foot.y+.025
               && (!FootContactDrive.standaloneGround(be)||!aerowalker.engine.WalkersConfig.ignoreNaturalLeaves()||!surface.state().is(net.minecraft.tags.BlockTags.LOGS))){
            foot=new Vec3(foot.x,surface.point().y+.015,foot.z);
            if(planted){leg.grounded=false;leg.groundSeek=true;leg.anchor=foot;planted=false;}
         }
      }
      Vec3 target=frame.transformPositionInverse(foot).subtract(Vec3.atLowerCornerOf(core));
      double[] angles=b.angles.clone();
      double[] priorAnkleAxis=b.dynamicFoot()?b.restAxes[angles.length-1].clone():null;
      solveTarget(be,hull,leg,frame,foot,target,angles);
      if(!be.flying&&!be.climbing&&!be.folded&&leg.actualFoot!=null
            &&!FootTerrainGuard.clear(be,hull,leg,angles)) {
         Vec3 current=leg.actualFoot;
         var escape=aerowalker.legs.GroundProbe.plannedContact(be,hull,leg,current,Math.min(4,Math.max(1,leg.gait().stepHeight()*2)),.2);
         if(FootContactDrive.standaloneGround(be)&&aerowalker.engine.WalkersConfig.ignoreNaturalLeaves()&&escape!=null&&escape.state().is(net.minecraft.tags.BlockTags.LOGS)) {
            restoreAnkle(b,priorAnkleAxis); return;
         }
         Vec3 raised=new Vec3(current.x,Math.max(Math.max(current.y,foot.y),escape==null?current.y:escape.point().y+.04),current.z);
         leg.grounded=false;leg.groundSeek=true;leg.anchor=raised;
         Vec3 local=frame.transformPositionInverse(raised).subtract(Vec3.atLowerCornerOf(core));
         solveTarget(be,hull,leg,frame,raised,local,angles);
         if(!FootTerrainGuard.clear(be,hull,leg,angles)) {
            restoreAnkle(b,priorAnkleAxis);
            if(FootContactDrive.standaloneGround(be))GroundLimbSafety.recoverPose(be,hull,leg,frame,time);
            return;
         }
      }
      if(FootContactDrive.standaloneGround(be)){
         b.chain.constrain(angles);
         if(!GroundLimbSafety.clearsHull(be,hull,leg,angles)){
            restoreAnkle(b,priorAnkleAxis);GroundLimbSafety.recoverPose(be,hull,leg,frame,time);return;
         }
      }
      if(finite(angles)) System.arraycopy(angles,0,b.angles,0,angles.length);
      else restoreAnkle(b,priorAnkleAxis);
   }

   private static void restoreAnkle(BuiltLeg b,double[] axis) {
      if(axis==null)return;
      int last=b.angles.length-1;
      System.arraycopy(axis,0,b.restAxes[last],0,3);
      b.chain.setJointAxis(last,axis);
      b.chain.lockJoint(last,b.angles[last]);
   }

   private static void solveTarget(WalkerCoreBlockEntity be, ServerSubLevel hull, LegRuntime leg, Pose3dc frame, Vec3 foot, Vec3 target,double[] angles){
      if(leg.built.dynamicFoot()) aerowalker.legs.DynamicFeet.solve(be,hull,leg,frame,foot,target,angles);
      else leg.built.chain.solveContact(angles.length-1,leg.built.restFoot,new double[]{target.x,target.y,target.z},angles,16,.025,leg.stanceReference());
   }

   public static Map<UUID, WalkerCargo.Pose> substep(WalkerCoreBlockEntity be, ServerSubLevel body, double dt) {
      aerowalker.animation.ArmAnimations.apply(be);aerowalker.legs.OffsetterSettings.enforce(be);for(var leg:be.legs)if(leg.arm&&leg.built.dynamicFoot()){int i=leg.built.angles.length-1;leg.built.angles[i]=aerowalker.legs.MotionProfile.blendAngle(leg.built.angles[i],0,dt,12);leg.built.chain.lockJoint(i,leg.built.angles[i]);}

      Map<UUID, WalkerCargo.Pose> posed = new HashMap<>();
      boolean projected = projectedMode(be);
      if(projected) posed.putAll(projectedGround(be,body,dt));
      if (!Double.isFinite(dt) || dt <= 0 || dt > .1) {
         for(var leg:be.legs){leg.built.prevDesired=null;leg.built.prevDesiredRot=null;aerowalker.legs.RigidPoseBlend.reset(leg.built);}
         return posed;
      }
      Level var6 = be.getLevel();
      if (!(var6 instanceof ServerLevel level)) {
         return posed;
      } else {
         ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
         if (container == null) {
            return posed;
         } else {
            Quaterniondc qBody = body.logicalPose().orientation();
            Vec3 coreCorner = Vec3.atLowerCornerOf(be.getBlockPos());

            for(LegRuntime leg : be.legs) {
               BuiltLeg built = leg.built;
               if (leg.damaged || NativeArmDrive.drive(be,leg,dt)) continue;
               if(projected && !leg.arm && !leg.heldElsewhere()) continue;
               int n = Math.min(Math.min(built.segments.size(), built.joints.size()), built.segmentOffsets.length);
               if (finite(built.angles) && finite((Vector3dc)body.logicalPose().position())) {
                  if (built.prevDesired == null || built.prevDesired.length != n) {
                     double[] accepted=built.lastAppliedAngles;
                     aerowalker.legs.RigidPoseBlend.reset(built);
                     if(FootContactDrive.standaloneGround(be))built.lastAppliedAngles=accepted;
                     built.prevDesired = new Vec3[n];
                     built.prevDesiredRot = new Quaterniond[n];
                  }

                  boolean groundMotion = !leg.arm && !leg.heldElsewhere() && be.upright() && !be.climbing && !be.swimming && !be.flying && !be.folded && be.airTicks == 0 && !leg.jumpReleased;
                  double[] poseAngles = aerowalker.legs.RigidPoseBlend.sample(built, dt, groundMotion || leg.jumpReleased || !leg.arm && leg.grounded && leg.state == LegRuntime.State.STANCE && !leg.heldElsewhere()).clone();
                  boolean freePose=!be.climbing&&!be.groundPoseValid(body);
                  if (!leg.arm && !leg.heldElsewhere() && !leg.damaged) {
                     if(freePose && built.lastAppliedAngles!=null) poseAngles=built.lastAppliedAngles.clone();
                     else if(!freePose) poseAngles=aerowalker.animation.LegAnimations.pose(be,leg,built.angles);
                  }
                  if(n==0 || n!=built.joints.size() || n!=built.segments.size() || poseAngles.length!=n)continue;
                  boolean complete=true;
                  for(int k=0;k<n;k++){
                     ServerSubLevel seg=sub(container,built.segments.get(k));
                     var h=seg==null?null:RigidBodyHandle.of(seg);
                     if(seg==null||ConstraintGuard.empty(seg)||h==null||!h.isValid()){complete=false;break;}
                  }
                  if(!FootContactDrive.standaloneGround(be)&&complete&&!leg.arm&&!leg.damaged&&!leg.heldElsewhere()&&!FootTerrainGuard.clearSole(be,body,leg,poseAngles)){
                     leg.grounded=false;leg.groundSeek=false;

                     if(built.lastAppliedAngles!=null && built.lastAppliedAngles.length==n && finite(built.lastAppliedAngles)) poseAngles=built.lastAppliedAngles.clone();
                     else poseAngles=built.angles.clone();
                  }
                  poseAngles=GroundLimbSafety.safePose(be,body,leg,poseAngles);
                  if(FootContactDrive.standaloneGround(be)&&!leg.arm&&!leg.heldElsewhere()){
                     if(!complete)continue;

                     for(UUID id:built.segments){var part=sub(container,id);if(part!=null)container.physicsSystem().updatePose(part);}
                     poseAngles=GroundLimbSafety.collisionSafePose(be,body,leg,poseAngles);
                     if(poseAngles==null){

                        var last=sub(container,built.segments.getLast());
                        if(last!=null)leg.actualFoot=WalkerFrame.intoFrame(be.toSurface,be.frameScale,last.logicalPose().transformPosition(built.footPlot));
                        built.prevDesired=null;built.prevDesiredRot=null;continue;
                     }
                  }
                  built.lastAppliedAngles=poseAngles.clone();
                  if(complete&&!leg.arm&&!leg.damaged)WalkerSnap.connected(be,body,leg,poseAngles);
                  double[][] pts = built.chain.forward(poseAngles, null);
                  Quaterniond q = new Quaterniond();

                  for(int k = 0; k < n; ++k) {
                     double[] a = built.restAxes[k];
                     q.mul((new Quaterniond()).fromAxisAngleRad(a[0], a[1], a[2], poseAngles[k]));
                     ServerSubLevel seg = sub(container, (UUID)built.segments.get(k));
                     if (seg != null && !ConstraintGuard.empty(seg)) {
                        RigidBodyHandle h = RigidBodyHandle.of(seg);
                        if (h != null && h.isValid()) {
                           Vector3dc origin = seg.logicalPose().rotationPoint();
                           Vec3 off = built.segmentOffsets[k];
                           double[] pr = built.restPivots[k];
                           double[] pc = pts[k];
                           Vector3d rel = q.transform(new Vector3d(origin.x() + off.x - pr[0], origin.y() + off.y - pr[1], origin.z() + off.z - pr[2])).add(pc[0], pc[1], pc[2]);
                           Vec3 desired = body.logicalPose().transformPosition(coreCorner.add(rel.x, rel.y, rel.z));
                           Quaterniond qDesired = (new Quaterniond(qBody)).mul(q);
                           Vec3 prev = built.prevDesired[k];
                           Vector3d v = prev == null ? new Vector3d() : new Vector3d((desired.x - prev.x) / dt, (desired.y - prev.y) / dt, (desired.z - prev.z) / dt);
                           double speedCap=aerowalker.engine.WalkersConfig.limbLinearSpeed();
                           if (v.length() > speedCap) v.normalize(speedCap);

                           Quaterniond prevRot = built.prevDesiredRot[k];
                           Vector3d w = new Vector3d();
                           if (prevRot != null) {
                              Quaterniond d = (new Quaterniond(qDesired)).mul((new Quaterniond(prevRot)).conjugate());
                              if (d.w < (double)0.0F) {
                                 d.set(-d.x, -d.y, -d.z, -d.w);
                              }

                              double sh = Math.sqrt(d.x * d.x + d.y * d.y + d.z * d.z);
                              if (sh > 1.0E-9) {
                                 w = (new Vector3d(d.x, d.y, d.z)).mul((double)2.0F * Math.atan2(sh, d.w) / sh / dt);
                              }

                              double angularCap=aerowalker.engine.WalkersConfig.limbAngularSpeed()/LegRuntime.sizeScale(built.chain.motionReach());
                              if (w.length() > angularCap) w.normalize(angularCap);
                           }

                           if(!leg.arm && !leg.heldElsewhere() && (freePose || leg.jumpReleased || be.stanceCount==0 && leg.state!=LegRuntime.State.SWING)) {
                              var hh=RigidBodyHandle.of(body);
                              if(hh!=null&&hh.isValid()) {
                                 var mass=body.getMassTracker();
                                 var mc=mass==null||mass.isInvalid()?null:mass.getCenterOfMass();
                                 Vec3 center=mc==null?new Vec3(body.logicalPose().position().x(),body.logicalPose().position().y(),body.logicalPose().position().z()):body.logicalPose().transformPosition(new Vec3(mc.x(),mc.y(),mc.z()));
                                 var spin=hh.getAngularVelocity(new Vector3d());
                                 v=hh.getLinearVelocity(new Vector3d()).add(new Vector3d(spin).cross(new Vector3d(desired.x-center.x,desired.y-center.y,desired.z-center.z)));
                                 w=spin;
                              }
                           }
                           if(!leg.arm && !leg.heldElsewhere() && be.upright() && !be.climbing && !be.flying && !be.swimming && k==n-1) {
                              if(built.dynamicFoot() && w.length()>12)w.normalize(12);
                              if(leg.jumpReleased){var hullHandle=RigidBodyHandle.of(body);if(hullHandle!=null&&hullHandle.isValid())v.y=Math.max(v.y,hullHandle.getLinearVelocity(new Vector3d()).y);}
                           }

                           if (groundMotion && leg.grounded && leg.state==LegRuntime.State.STANCE && k==n-1) {
                              if (built.dynamicFoot()) w.zero();
                              Vec3 sole=WalkerFrame.outOfFrame(be.toSurface,be.frameScale,leg.anchor);
                              Vector3d lever=new Vector3d(sole.x-desired.x,sole.y-desired.y,sole.z-desired.z);
                              v.set(new Vector3d(w).cross(lever).negate());
                           }
                           if(!v.isFinite()||!w.isFinite()||!qDesired.isFinite()||!Double.isFinite(desired.x+desired.y+desired.z))continue;
                           built.prevDesired[k] = desired;
                           built.prevDesiredRot[k] = new Quaterniond(qDesired);
                           h.teleport(new Vector3d(desired.x, desired.y, desired.z), qDesired);

                           Vector3d vNow = h.getLinearVelocity(new Vector3d());
                           Vector3d wNow = h.getAngularVelocity(new Vector3d());
                           posed.put((UUID)built.segments.get(k), new WalkerCargo.Pose(new Vector3d(desired.x, desired.y, desired.z), new Quaterniond(qDesired), new Vector3d(origin), new Vector3d(v), new Vector3d(w)));
                           h.addLinearAndAngularVelocity(v.sub(vNow, new Vector3d()), w.sub(wNow, new Vector3d()));
                        }
                     }
                  }
               } else {
                  Arrays.fill(built.angles, (double)0.0F);
                  built.prevDesired = null;
               }
            }

            return posed;
         }
      }
   }

   public static void holdInWorld(WalkerCoreBlockEntity be, ServerLevel level) {
      if (be.worldHolds.isEmpty() || !be.worldHolds.stream().allMatch(PhysicsConstraintHandle::isValid)) {
         releaseWorldHolds(be);
         ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
         if (container != null) {
            PhysicsPipeline pipeline = container.physicsSystem().getPipeline();

            for(LegRuntime leg : be.legs) {
               for(UUID id : leg.built.segments) {
                  ServerSubLevel seg = sub(container, id);
                  if (seg != null && !ConstraintGuard.empty(seg)) {
                     Pose3dc p = seg.logicalPose();
                     PhysicsConstraintHandle h = pipeline.addConstraint(seg, (PhysicsPipelineBody)null, new FixedConstraintConfiguration(new Vector3d(p.rotationPoint()), new Vector3d(p.position()), (new Quaterniond(p.orientation())).conjugate()));
                     if (h != null) {
                        be.worldHolds.add(h);
                     }
                  }
               }
            }

         }
      }
   }

   public static void releaseWorldHolds(WalkerCoreBlockEntity be) {
      for(PhysicsConstraintHandle h : be.worldHolds) {
         if (h.isValid()) {
            h.remove();
         }
      }

      be.worldHolds.clear();
   }

   public static boolean valid(ServerSubLevel sub) {
      RigidBodyHandle h = RigidBodyHandle.of(sub);
      return h != null && h.isValid();
   }

   static boolean finite(double[] values) {
      for(double v : values) {
         if (!Double.isFinite(v)) {
            return false;
         }
      }

      return true;
   }

   static boolean finite(Vector3dc v) {
      return Double.isFinite(v.x()) && Double.isFinite(v.y()) && Double.isFinite(v.z());
   }

   public static boolean hasPoseOverride(LegRuntime leg){
      return !leg.arm && leg.built.lastAppliedAngles!=null && !Arrays.equals(leg.built.lastAppliedAngles,leg.built.angles);
   }
   public static Vec3 plannedFoot(WalkerCoreBlockEntity be,ServerSubLevel hull,LegRuntime leg){
      double[][] points=leg.built.chain.forward(leg.built.angles,null);
      double[] end=points[points.length-1];
      Vec3 local=Vec3.atLowerCornerOf(be.getBlockPos()).add(end[0],end[1],end[2]);
      return WalkerFrame.intoFrame(be.toSurface,be.frameScale,hull.logicalPose().transformPosition(local));
   }

   public static void updateActualFeet(WalkerCoreBlockEntity be, ServerLevel level) {
      ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
      if (container != null) {
         boolean changed = false;
         for(LegRuntime leg : be.legs) {
            boolean damaged = !(dev.ryanhcode.sable.Sable.HELPER.getContaining(level,be.getBlockPos()) instanceof ServerSubLevel root)
                || !WalkerStructure.available(level,root,leg);
            if (damaged != leg.damaged) { leg.damaged = damaged; changed = true; }
            if (damaged) { leg.grounded=false; leg.groundSeek=false; leg.actualFoot=null; continue; }
            if (!leg.built.segments.isEmpty()) {
               ServerSubLevel last = sub(container, (UUID)leg.built.segments.get(leg.built.segments.size() - 1));
               if(((projectedMode(be) && !leg.arm && !leg.heldElsewhere()) || (!GroundLimbSafety.shoreEligible(be) && hasPoseOverride(leg))) && dev.ryanhcode.sable.Sable.HELPER.getContaining(level,be.getBlockPos()) instanceof ServerSubLevel hull){
                  leg.actualFoot=plannedFoot(be,hull,leg);continue;
               }
               leg.actualFoot = last != null ? WalkerFrame.intoFrame(be.toSurface, be.frameScale, last.logicalPose().transformPosition(leg.built.footPlot)) : null;
            }
         }
         if (changed) {LegRuntime.countLegs(be.legs);be.invalidateGroundSupport();aerowalker.Propulsion.invalidate(be);}
      }
   }

   public static List<SubLevel> segments(WalkerCoreBlockEntity be) {
      List<SubLevel> out = new ArrayList<>();
      Level var3 = be.getLevel();
      if (!(var3 instanceof ServerLevel level)) {
         return out;
      } else {
         ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
         if (container == null) {
            return out;
         } else {
            for(LegRuntime leg : be.legs) {
               for(UUID s : leg.built.segments) {
                  SubLevel sub = container.getSubLevel(s);
                  if (sub != null) {
                     out.add(sub);
                  }
               }
            }

            return out;
         }
      }
   }

   public static long signature(WalkerCoreBlockEntity be, ServerLevel level, ServerSubLevel hull) {
      ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
      long h = mix(1469598103934665603L, hull);

      for(LegRuntime leg : be.legs) {
         for(UUID id : leg.built.segments) {
            ServerSubLevel s = container != null ? sub(container, id) : null;
            h = s != null ? mix(h, s) : h * 1099511628211L + 7L;
         }
      }

      return h;
   }

   private static long mix(long h, ServerSubLevel s) {
      MassData mass = s.getSelfMassTracker();
      if (mass != null && !mass.isInvalid()) {
         h = h * 1099511628211L + Math.round(mass.getMass() * (double)1000.0F);
         Vector3dc com = mass.getCenterOfMass();
         if (com != null) {
            h = h * 1099511628211L + Math.round(com.x() * (double)1000.0F);
            h = h * 1099511628211L + Math.round(com.y() * (double)1000.0F);
            h = h * 1099511628211L + Math.round(com.z() * (double)1000.0F);
         }

         return h;
      } else {
         return h * 1099511628211L + 3L;
      }
   }

   public static double totalMass(WalkerCoreBlockEntity be, ServerLevel level, ServerSubLevel hull) {
      ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
      MassData hullMass = hull.getMassTracker();
      double mass = hullMass != null && !hullMass.isInvalid() ? hullMass.getMass() : (double)0.0F;

      var seen = new java.util.HashSet<UUID>();
      seen.add(hull.getUniqueId());
      for(LegRuntime leg : be.legs) {
         if(leg.damaged)continue;
         for(UUID id : leg.built.segments) {
            if(!seen.add(id))continue;
            ServerSubLevel s = container != null ? sub(container, id) : null;
            MassData m = s != null ? s.getSelfMassTracker() : null;
            if (m != null && !m.isInvalid() && Double.isFinite(m.getMass()) && m.getMass()>0) {
               mass += m.getMass();
            }
         }
      }

      return mass;
   }

   public static int missingBodies(WalkerCoreBlockEntity be, ServerLevel level) {
      ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
      if (container == null) {
         return 0;
      } else {
         int missing = 0;

         for(LegRuntime leg : be.legs) {
            for(UUID id : leg.built.segments) {
               if (sub(container, id) == null) {
                  ++missing;
               }
            }
         }

         return missing;
      }
   }

   public static void releaseAll(WalkerCoreBlockEntity be) {
      LegAnchorLinks.release(be);
      releaseForRescan(be);
   }

   static void releaseForRescan(WalkerCoreBlockEntity be) {
      NativeArmDrive.release(be);
      WalkerSnap.release(be);
      for(LegRuntime leg : be.legs) {
         releaseFilters(leg.built);
      }

      for(PhysicsConstraintHandle h : be.crossFilters) {
         if (h.isValid()) {
            h.remove();
         }
      }

      be.crossFilters.clear();
      WalkerCargo.releaseAll(be);
   }

   static void releaseFilters(BuiltLeg built) {
      for(PhysicsConstraintHandle h : built.contactFilters) {
         if (h.isValid()) {
            h.remove();
         }
      }

      built.contactFilters.clear();
   }

   private static @Nullable ServerSubLevel sub(ServerSubLevelContainer container, UUID id) {
      SubLevel s = container.getSubLevel(id);
      ServerSubLevel var10000;
      if (s instanceof ServerSubLevel ss) {
         if (!ss.isRemoved()) {
            var10000 = ss;
            return var10000;
         }
      }

      var10000 = null;
      return var10000;
   }

}
