package aerowalker.engine.walker;
import aerowalker.StabilizerEntity;

import aerowalker.engine.content.WalkerCoreBlock;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.physics.mass.MassData;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3dc;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.joml.Vector3dc;

public final class WalkerPhysics {
   private static final double LINEAR_GAIN = (double)0.25F;
   private static final double ANGULAR_GAIN = (double)0.25F;
   private static final double HEIGHT_GAIN = (double)4.0F;
   private static final double ROTATION_GAIN = (double)4.0F;
   private static final double MAX_FREE_TILT = Math.toRadians((double)20.0F);
   private static final double MAX_AIR_TILT = Math.toRadians((double)70.0F);
   private static final double BRACE_TILT = Math.toRadians((double)55.0F);
   private static final double AIR_TURN = 1.6;
   public static final double FALL_GRAVITY = 2.8;
   public static final int FALL_AFTER = 3;

   private static void holdTilt(WalkerCoreBlockEntity be, ServerSubLevel sub, RigidBodyHandle handle, MassData mass, double dt) {
      if(gyroGround(be)){recoverOrientation(be,sub,handle,mass,dt);return;}
      Quaterniondc q = sub.logicalPose().orientation();
      Vector3d hullUp = q.transform(new Vector3d((double)0.0F, (double)1.0F, (double)0.0F));
      double tilt = hullUp.angle(be.surfaceUp);
      if (!(tilt < BRACE_TILT)) {
         Vector3d axis = hullUp.cross(be.surfaceUp, new Vector3d());
         if (!(axis.lengthSquared() < 1.0E-12)) {
            axis.normalize();
            Vector3d w = handle.getAngularVelocity(new Vector3d());
            double tipping = -w.dot(axis);
            double brace = Math.min((double)1.0F, (tilt - BRACE_TILT) / (MAX_AIR_TILT - BRACE_TILT));
            Vector3d dw = new Vector3d();
            if (tipping > (double)0.0F) {
               dw.add((new Vector3d(axis)).mul(tipping * brace));
            }

            if (tilt > MAX_AIR_TILT) {
               dw.add((new Vector3d(axis)).mul((tilt - MAX_AIR_TILT) * (double)4.0F));
            }

            Vector3d angular = q.transformInverse(dw, new Vector3d());
            mass.getInertiaTensor().transform(angular).mul((double)0.5F);
            applyStabilizedImpulse(handle,new Vector3d(),angular,true,be,sub,0);
         }
      }
   }

   public static boolean airSteering(WalkerCoreBlockEntity be) {
      return be.leanRollTarget != (double)0.0F || be.leanPitchTarget != (double)0.0F || be.mouseTurnTicks > 0;
   }

   private static void airSteer(WalkerCoreBlockEntity be, ServerSubLevel sub, RigidBodyHandle handle, MassData mass, double dt) {
      Quaterniondc q = sub.logicalPose().orientation();
      Quaterniondc frame = be.toSurface;
      Direction facing = aerowalker.legs.LegSettings.forward(be);
      Vec3i fwd = facing.getNormal();
      Vec3i right = facing.getClockWise().getNormal();
      Quaterniond local = (new Quaterniond(frame)).mul(q);
      Vector3d ahead = local.transform(new Vector3d((double)fwd.getX(), (double)fwd.getY(), (double)fwd.getZ()));
      double yaw = Math.atan2(-ahead.z, ahead.x) - Math.atan2((double)(-fwd.getZ()), (double)fwd.getX());
      if (Double.isNaN(be.airYaw)) {
         be.airYaw = yaw;
      }

      int keys = be.input;
      double side = (double)(((keys & 4) != 0 ? 1 : 0) - ((keys & 8) != 0 ? 1 : 0));
      var gyro=gyroGround(be)?aerowalker.legs.GyroAuthority.budget(sub,be.totalMass):null;
      double turnScale=gyro!=null?gyro.turn():aerowalker.legs.GyroAuthority.turnScale(sub);
      double rate = (side != 0 && (keys & 262144) == 0 ? side * 1.6 : Math.max(-1.6,Math.min(1.6,be.mouseTurnRate))) * turnScale;
      be.airYaw += rate * dt;
      double lag = Math.atan2(Math.sin(be.airYaw - yaw), Math.cos(be.airYaw - yaw));
      if (Math.abs(lag) > 0.3) {
         be.airYaw = yaw + Math.copySign(0.3, lag);
      }

      Quaterniond lean = (new Quaterniond()).rotationAxis(be.leanRoll, (double)fwd.getX(), (double)fwd.getY(), (double)fwd.getZ()).mul((new Quaterniond()).rotationAxis(be.leanPitch, (double)right.getX(), (double)right.getY(), (double)right.getZ()));
      Quaterniond goal = (new Quaterniond(frame)).conjugate().mul((new Quaterniond()).rotationY(be.airYaw)).mul(lean);
      Quaterniond err = goal.mul(q.conjugate(new Quaterniond()));
      if (err.w < (double)0.0F) {
         err.set(-err.x, -err.y, -err.z, -err.w);
      }

      double sinHalf = Math.sqrt(err.x * err.x + err.y * err.y + err.z * err.z);
      Vector3d rotErr = sinHalf > 1.0E-9 ? (new Vector3d(err.x, err.y, err.z)).mul((double)2.0F * Math.atan2(sinHalf, err.w) / sinHalf) : new Vector3d();
      Vector3d w = handle.getAngularVelocity(new Vector3d());
      Vector3d dw = new Vector3d(rotErr).mul((double)4.0F).add(frame.transformInverse(new Vector3d((double)0.0F, rate, (double)0.0F))).sub(w);
      Vector3d angular = q.transformInverse(dw, new Vector3d());
      mass.getInertiaTensor().transform(angular).mul((double)0.25F);
      if(gyro!=null){
         angular=walkerAttitude(be,sub,handle,mass,rotErr,frame.transformInverse(new Vector3d(0,rate,0)),dt,false);
         if(angular.isFinite())handle.applyLinearAndAngularImpulse(new Vector3d(),angular,true);
      }else applyStabilizedImpulse(handle,new Vector3d(),angular,true,be,sub,0);
      be.desiredYaw = be.airYaw;
   }

   private WalkerPhysics() {
   }

   public static double fallGravity(Level level) {
      return DimensionPhysicsData.getGravity(level).length();
   }

   public static void substep(WalkerCoreBlockEntity be, ServerSubLevel sub, RigidBodyHandle handle, double dt) {
      if(!Double.isFinite(dt)||dt<=0||dt>.1||!handle.isValid())return;
      if(be.walking().isEmpty()&&!be.flying&&!be.swimming){be.invalidateGroundSupport();holdOn(be,sub,handle);return;}
      if(!be.climbing&&!be.groundPoseValid(sub)){
         be.releaseUnsupportedPose();
         var mass=sub.getMassTracker();
         if(gyroGround(be)&&!be.walking().isEmpty()&&mass!=null&&!mass.isInvalid())recoverOrientation(be,sub,handle,mass,dt);
         return;
      }
      if(BuiltLegDriver.projectedMode(be)){originalGroundSupport(be,sub,handle,dt);return;}
      boolean applied=false;
      try {
      if (be.dashVelocity != null) {
         applied=true; applyDash(handle,be.dashVelocity,new Vector3d(),be);
         be.dashVelocity = null;
      } else if (be.jumpVelocity > (double)0.0F) {
         Vector3d vNow = handle.getLinearVelocity(new Vector3d());
         Vector3d dv = new Vector3d((double)0.0F, be.jumpVelocity - vNow.y, (double)0.0F);
         if (be.jumpPush != null) {
            dv.add(be.jumpPush.x - vNow.x, (double)0.0F, be.jumpPush.z - vNow.z);
         }

         Vector3d spin=handle.getAngularVelocity(new Vector3d());
         applied=true; launchAssembly(handle,dv,gyroGround(be)?new Vector3d():new Vector3d(-spin.x*.85,0,-spin.z*.85),be);
         be.jumpVelocity = (double)0.0F;
         be.jumpPush = null;
      } else {
         holdOn(be, sub, handle);
         int legs = be.walking().size();
         if (legs != 0) {
            MassData mass = sub.getMassTracker();
            if (mass != null && !mass.isInvalid()) {
               Level level = be.getLevel();
               if (level != null) {
                  if (be.stanceCount == 0 || (be.airTicks > 0 && !be.flying && !be.swimming)) {
                     if (!be.flying && !be.swimming && airSteering(be)) {
                        airSteer(be, sub, handle, mass, dt);
                     } else {
                        be.airYaw = Double.NaN;
                        if (!be.flying && be.targetUp == null) {
                           holdTilt(be, sub, handle, mass, dt);
                        }
                     }

                     if(FootContactDrive.standaloneGround(be))FootContactDrive.arrestUnsupported(be,sub,handle,dt);

                  } else {
                     double m = mass.getMass();
                     Matrix3dc inertia = mass.getInertiaTensor();
                     Quaterniondc q = sub.logicalPose().orientation();
                     Quaterniondc frame = be.toSurface;
                     double scale = WalkerFrame.scaleOf(sub.logicalPose());
                     Vector3d v = frame.transform(handle.getLinearVelocity(new Vector3d())).div(scale);
                     Vector3d w = handle.getAngularVelocity(new Vector3d());
                     Vector3d g = frame.transform(new Vector3d(DimensionPhysicsData.getGravity(level))).div(scale);
                     boolean contactDrive = FootContactDrive.active(be);
                     double support = Math.min((double)1.0F, (double)be.stanceCount / Math.max((double)1.0F, Math.ceil((double)legs / (double)2.0F))) * be.supportScale;

                     boolean assisted=be.upright()&&!be.climbing&&!be.flying&&!be.swimming&&!be.folded;
                     if(assisted) support=1;
                     double heightError=be.heightError;
                     if((assisted||be.swimming)&&Double.isFinite(be.stanceCoreHeight)&&be.stanceHeightTick>=level.getGameTime()-1) {
                        double coreY=WalkerFrame.intoFrame(frame,scale,sub.logicalPose().transformPosition(Vec3.atCenterOf(be.getBlockPos()))).y;
                        heightError=be.stanceCoreHeight-coreY;
                     }
                     double slope = assisted||be.swimming?0:Math.min(-(be.terrainNormal.x * be.targetVelocity.x + be.terrainNormal.z * be.targetVelocity.z) / Math.max(0.3, be.terrainNormal.y), be.groundFallRate);
                     double vyWanted = Math.max((double)-6.0F, Math.min((double)4.0F, (double)4.0F * heightError + slope));
                     if(be.swimming&&heightError>0)vyWanted=Math.max(vyWanted,Math.min(4,heightError*6));
                     Vector3d desired=new Vector3d(be.targetVelocity.x,vyWanted,be.targetVelocity.z);
                     if(assisted&&!gyroGround(be)&&be.supportPoint!=null&&!be.jumpCharging&&be.airTicks==0){
                        Vector3dc localCom=mass.getCenterOfMass();
                        Vec3 worldCom=sub.logicalPose().transformPosition(localCom==null?Vec3.atCenterOf(be.getBlockPos()):new Vec3(localCom.x(),localCom.y(),localCom.z()));
                        Vec3 offset=be.supportPoint.subtract(WalkerFrame.intoFrame(frame,scale,worldCom).add(be.assemblyComOffset));
                        double speed=Math.hypot(desired.x,desired.z);
                        double gain=speed<.12?2.1:.42;
                        double max=speed<.12?.95:.35;
                        if(be.stanceCount==1&&speed>.12)max=.12;
                        Vector3d correction=new Vector3d(offset.x*gain,0,offset.z*gain);
                        if(correction.isFinite()){if(correction.length()>max)correction.normalize(max);desired.add(correction);}
                     }
                     if(assisted&&!gyroGround(be)&&!FootContactDrive.standaloneGround(be)&&!be.parked&&be.stanceCount==1&&be.supportPoint!=null) {

                        Vector3dc comLocal=mass.getCenterOfMass();
                        Vec3 comWorld=sub.logicalPose().transformPosition(comLocal==null?Vec3.atCenterOf(be.getBlockPos()):new Vec3(comLocal.x(),comLocal.y(),comLocal.z()));
                        Vec3 r=WalkerFrame.intoFrame(frame,scale,comWorld).subtract(be.supportPoint);
                        Vector3d angularVelocity=frame.transform(new Vector3d(w));
                        if(Math.hypot(desired.x,desired.z)>.05)angularVelocity.y=0;
                        Vector3d pivotVelocity=angularVelocity.cross(new Vector3d(r.x,r.y,r.z));
                        pivotVelocity.y=0;
                        double max=Math.min(1.25,Math.max(.15,Math.abs(r.y)*.15));
                        if(pivotVelocity.length()>max)pivotVelocity.normalize(max);
                        if(pivotVelocity.isFinite())desired.add(pivotVelocity);
                     }
                     Vector3d impulse = desired.sub(v).mul(m * (contactDrive ? aerowalker.legs.ContactSuspension.gain(dt,17) : 0.25) * support);
                     if (be.dashCarry > 0) {
                        impulse.x *= 0.1;
                        impulse.z *= 0.1;
                     }

                     impulse.add(-g.x * m * dt * support, -g.y * m * dt * support, -g.z * m * dt * support);
                     if (!assisted && be.tippingOver && !be.flying && !be.swimming && be.upright() && be.supportScale < (double)1.0F) {
                        double extra = 1.7999999999999998 * m * dt * ((double)1.0F - be.supportScale);
                        impulse.add(g.x * extra, g.y * extra, g.z * extra);
                     }

                     if (impulse.y < (double)0.0F && !be.flying && !be.swimming && be.upright()) {
                        impulse.y = (double)0.0F;
                     }

                     double normal = Math.max(impulse.y, -g.y * m * dt * support);
                     double horizontal = Math.hypot(impulse.x, impulse.z);
                     double limit = be.friction * Math.max((double)0.0F, normal);
                     if (!be.flying && !be.swimming && be.upright() && horizontal > limit && horizontal > 1.0E-9) {
                        double k = limit / horizontal;
                        impulse.x *= k;
                        impulse.z *= k;
                     }

                     if(assisted && !be.parked && be.dashCarry<=0){
                        double tiltForDrive=q.transform(new Vector3d(0,1,0)).angle(new Vector3d(0,1,0));
                        boolean reversal=v.x*be.targetVelocity.x+v.z*be.targetVelocity.z<0;
                        if(reversal||tiltForDrive>Math.toRadians(25)){
                           double a=reversal?2.2:Math.max(.65,2.8*(1-tiltForDrive/Math.toRadians(85)));
                           double h=Math.hypot(impulse.x,impulse.z),cap=m*a*dt;
                           if(h>cap&&h>1e-9){impulse.x*=cap/h;impulse.z*=cap/h;}
                        }
                     }
                     if (be.flying || be.swimming) {
                        boolean braking = impulse.x*v.x + impulse.z*v.z < 0;
                        double factor = aerowalker.legs.TravelDynamics.impulseScale(impulse.x,impulse.z,m,dt,be.flying?aerowalker.engine.WalkersConfig.jetAccel():aerowalker.engine.WalkersConfig.swimAccel(),braking);
                        impulse.x *= factor;
                        impulse.z *= factor;
                     }
                     Direction facing = aerowalker.legs.LegSettings.forward(be);
                     Vec3i fwd = facing.getNormal();
                     Vec3i right = facing.getClockWise().getNormal();
                     Quaterniond lean = (new Quaterniond()).rotationAxis(be.leanRoll + be.motionRoll + be.flightRoll, (double)fwd.getX(), (double)fwd.getY(), (double)fwd.getZ()).mul((new Quaterniond()).rotationAxis(be.leanPitch + be.motionPitch + be.flightPitch, (double)right.getX(), (double)right.getY(), (double)right.getZ()));
                     Quaterniond goal = (new Quaterniond(frame)).conjugate().mul((new Quaterniond()).rotationTo((double)0.0F, (double)1.0F, (double)0.0F, be.terrainNormal.x, be.terrainNormal.y, be.terrainNormal.z)).mul((new Quaterniond()).rotationY(be.desiredYaw)).mul(lean);
                     Quaterniond err = goal.mul(q.conjugate(new Quaterniond()));
                     if (err.w < (double)0.0F) {
                        err.set(-err.x, -err.y, -err.z, -err.w);
                     }

                     double sinHalf = Math.sqrt(err.x * err.x + err.y * err.y + err.z * err.z);
                     Vector3d rotErr = sinHalf > 1.0E-9 ? (new Vector3d(err.x, err.y, err.z)).mul((double)2.0F * Math.atan2(sinHalf, err.w) / sinHalf) : new Vector3d();
                     Vector3d dw = new Vector3d(rotErr).mul((double)4.0F).add(frame.transformInverse(new Vector3d((double)0.0F, be.yawRate, (double)0.0F))).sub(w);
                     double tilt = Math.acos(Math.max((double)-1.0F, Math.min((double)1.0F, q.transform(new Vector3d((double)0.0F, (double)1.0F, (double)0.0F)).dot(be.surfaceUp))));
                     if (!assisted && !be.comSupported && !be.selfBalancing() && rotErr.length() < MAX_FREE_TILT && tilt < WalkerBrain.MAX_TILT) {
                        dw.x *= 0.12;
                        dw.z *= 0.12;
                     }

                     boolean losingFooting = !assisted && be.supportScale < (double)1.0F && be.supportPoint != null && tilt < BRACE_TILT;
                     if (losingFooting && !contactDrive) {
                        dw.x = (double)0.0F;
                        dw.z = (double)0.0F;
                     }

                     Vector3d angular = q.transformInverse(dw, new Vector3d());
                     inertia.transform(angular).mul((double)0.25F * support);
                     if(gyroGround(be))angular=walkerAttitude(be,sub,handle,mass,rotErr,frame.transformInverse(new Vector3d(0,be.yawRate,0)),dt,true);
                     if (losingFooting && !contactDrive && !gyroGround(be)) {
                        Vector3d c = frame.transform(new Vector3d(sub.logicalPose().position())).div(scale);
                        Vector3d r = (new Vector3d(be.supportPoint.x - c.x(), (double)0.0F, be.supportPoint.z - c.z())).mul(scale);
                        angular.add(q.transformInverse(frame.transformInverse(r.cross(new Vector3d((double)0.0F, Math.max((double)0.0F, impulse.y) * scale, (double)0.0F), new Vector3d())), new Vector3d()));
                     }

                     if (BuiltLegDriver.finite((Vector3dc)impulse) && BuiltLegDriver.finite((Vector3dc)angular)) {
                        impulse.mul(scale);
                        applied=true; applyStabilizedImpulse(handle,q.transformInverse(frame.transformInverse(impulse,new Vector3d()),new Vector3d()),angular,true,be,sub,dt);
                     }
                  }
               }
            }
         }
      }

      } finally {finishHullStep(be,sub,handle,dt,applied);}
   }

   private static void originalGroundSupport(WalkerCoreBlockEntity be, ServerSubLevel sub, RigidBodyHandle handle, double dt) {
      if (be.dashVelocity != null) {
         handle.addLinearAndAngularVelocity(be.dashVelocity, new Vector3d());
         be.dashVelocity = null;
      } else if (be.jumpVelocity > (double)0.0F) {
         Vector3d vNow = handle.getLinearVelocity(new Vector3d());
         Vector3d dv = new Vector3d((double)0.0F, be.jumpVelocity - vNow.y, (double)0.0F);
         if (be.jumpPush != null) {
            dv.add(be.jumpPush.x - vNow.x, (double)0.0F, be.jumpPush.z - vNow.z);
         }

         handle.addLinearAndAngularVelocity(dv, new Vector3d());
         be.jumpVelocity = (double)0.0F;
         be.jumpPush = null;
      } else {
         holdOn(be, sub, handle);
         int legs = be.walking().size();
         if (legs != 0) {
            MassData mass = sub.getMassTracker();
            if (mass != null && !mass.isInvalid()) {
               Level level = be.getLevel();
               if (level != null) {
                  double currentHullMass=mass.getMass();
                  double currentAssemblyMass=Math.max(currentHullMass,be.totalMass);
                  boolean massChanged=aerowalker.legs.WalkerBalance.massChanged(be.lastSupportHullMass,currentHullMass)
                      ||aerowalker.legs.WalkerBalance.massChanged(be.lastSupportAssemblyMass,currentAssemblyMass);
                  if(massChanged)be.massSettleTime=.30;
                  else be.massSettleTime=Math.max(0,be.massSettleTime-dt);
                  be.lastSupportHullMass=currentHullMass;
                  be.lastSupportAssemblyMass=currentAssemblyMass;
                   
                  boolean loadStalled=PlatformSupport.travelBlocked(be,sub);
                  if(loadStalled){be.targetVelocity.zero();be.turnRate=be.yawRate=0;}
                  var tipped=PlatformSupport.tippedContact(be,sub);
                  int actualStance=tipped==null?be.stanceCount:tipped.feet();
                  if (actualStance == 0) {
                     be.lastSupportVerticalSpeed=Double.NaN;
                     if (!loadStalled && !be.flying && !be.swimming && airSteering(be)) {
                        airSteer(be, sub, handle, mass, dt);
                     } else {
                        be.airYaw = Double.NaN;
                        if (!be.flying && be.targetUp == null) {
                           holdTilt(be, sub, handle, mass, dt);
                        }
                     }


                  } else {
                     double m = mass.getMass();
                     double response = 1-Math.pow(.75,dt/.025);
                     Matrix3dc inertia = mass.getInertiaTensor();
                     Quaterniondc q = sub.logicalPose().orientation();
                     Quaterniondc frame = be.toSurface;
                     double scale = WalkerFrame.scaleOf(sub.logicalPose());
                     Vector3d v = frame.transform(handle.getLinearVelocity(new Vector3d())).div(scale);
                     Vector3d w = handle.getAngularVelocity(new Vector3d());
                     Vector3d g = frame.transform(new Vector3d(DimensionPhysicsData.getGravity(level))).div(scale);
                     if(massChanged&&be.airTicks==0&&!be.jumpCharging&&aerowalker.legs.WalkerBalance.editKick(be.lastSupportVerticalSpeed,v.y)) {
                        double settled=Math.max(0,be.lastSupportVerticalSpeed);
                        handle.addLinearAndAngularVelocity(frame.transformInverse(new Vector3d(0,(settled-v.y)*scale,0)),new Vector3d());
                        v.y=settled;
                     }
                     be.lastSupportVerticalSpeed=v.y;
                     double support = Math.min((double)1.0F, (double)actualStance / Math.max((double)1.0F, Math.ceil((double)legs / (double)2.0F))) * be.supportScale;
                     double slope = Math.min(-(be.terrainNormal.x * be.targetVelocity.x + be.terrainNormal.z * be.targetVelocity.z) / Math.max(0.3, be.terrainNormal.y), be.groundFallRate);
                     double heightError=tipped==null?be.heightError:-tipped.gap();
                     if(tipped==null&&Double.isFinite(be.stanceCoreHeight)) {
                         
                         
                        Vec3 coreWorld=sub.logicalPose().transformPosition(Vec3.atCenterOf(be.getBlockPos()));
                        heightError=be.stanceCoreHeight-WalkerFrame.intoFrame(frame,scale,coreWorld).y;
                     }
                     double vyWanted = Math.max((double)-6.0F, Math.min((double)4.0F, (double)4.0F * heightError + (tipped==null?slope:0)));
                     if(be.massSettleTime>0)vyWanted=Math.min(vyWanted,.20);
                     Vector3d impulse = (new Vector3d(be.targetVelocity.x - v.x, vyWanted - v.y, be.targetVelocity.z - v.z)).mul(m * response * support);
                     if (be.dashCarry > 0) {
                        impulse.x *= 0.1;
                        impulse.z *= 0.1;
                     }

                     impulse.add(-g.x * m * dt * support, -g.y * m * dt * support, -g.z * m * dt * support);
                     if (be.tippingOver && !be.flying && !be.swimming && be.upright() && be.supportScale < (double)1.0F) {
                        double extra = 1.7999999999999998 * m * dt * ((double)1.0F - be.supportScale);
                        impulse.add(g.x * extra, g.y * extra, g.z * extra);
                     }

                     if (impulse.y < (double)0.0F && !be.flying && !be.swimming && be.upright()) {
                        impulse.y = (double)0.0F;
                     }

                     if(be.massSettleTime>0)impulse.y=aerowalker.legs.WalkerBalance.settlingLift(impulse.y,m,Math.max(0,-g.y),dt,v.y);
                     impulse.y=PlatformSupport.limitLift(be,mass,Math.max(0,-g.y),dt,impulse.y,tipped==null?be.groundLoadUnits:tipped.loadUnits());
                     double normal = impulse.y;
                     if(PlatformSupport.overloaded(be)){
                        var contact=tipped==null?PlatformSupport.actualContact(be,sub):tipped;
                        if(contact.feet()>0&&contact.gap()<=.025)normal=Math.max(normal,m*Math.max(0,-g.y)*dt*support);
                     }
                     double horizontal = Math.hypot(impulse.x, impulse.z);
                     double limit = be.friction * Math.max((double)0.0F, normal);
                     if (!be.flying && !be.swimming && be.upright() && horizontal > limit && horizontal > 1.0E-9) {
                        double k = limit / horizontal;
                        impulse.x *= k;
                        impulse.z *= k;
                     }

                     Direction facing = aerowalker.legs.LegSettings.forward(be);
                     Vec3i fwd = facing.getNormal();
                     Vec3i right = facing.getClockWise().getNormal();
                     Quaterniond lean = (new Quaterniond()).rotationAxis(be.leanRoll + be.motionRoll + be.flightRoll, (double)fwd.getX(), (double)fwd.getY(), (double)fwd.getZ()).mul((new Quaterniond()).rotationAxis(be.leanPitch + (FootContactDrive.standaloneGround(be)?be.motionPitch:0) + be.flightPitch, (double)right.getX(), (double)right.getY(), (double)right.getZ()));
                     Quaterniond goal = (new Quaterniond(frame)).conjugate().mul((new Quaterniond()).rotationTo((double)0.0F, (double)1.0F, (double)0.0F, be.terrainNormal.x, be.terrainNormal.y, be.terrainNormal.z)).mul((new Quaterniond()).rotationY(be.desiredYaw)).mul(lean);
                     Quaterniond err = goal.mul(q.conjugate(new Quaterniond()));
                     if (err.w < (double)0.0F) {
                        err.set(-err.x, -err.y, -err.z, -err.w);
                     }

                     double sinHalf = Math.sqrt(err.x * err.x + err.y * err.y + err.z * err.z);
                     Vector3d rotErr = sinHalf > 1.0E-9 ? (new Vector3d(err.x, err.y, err.z)).mul((double)2.0F * Math.atan2(sinHalf, err.w) / sinHalf) : new Vector3d();
                      
                      
                     Vector3d reaction=tipped==null?PlatformSupport.moment(be,sub,mass,impulse.y):PlatformSupport.moment(be,sub,mass,impulse.y,tipped.points(),tipped.feet());
                     Vector3d angular=walkerAttitude(be,sub,handle,mass,rotErr,frame.transformInverse(new Vector3d(0,be.yawRate,0)),dt,true,reaction).add(reaction);

                     if (BuiltLegDriver.finite((Vector3dc)impulse) && BuiltLegDriver.finite((Vector3dc)angular)) {
                        impulse.mul(scale);
                        handle.applyLinearAndAngularImpulse(q.transformInverse(frame.transformInverse(impulse, new Vector3d()), new Vector3d()), angular, true);
                     } else {
                        if (level.getGameTime() % 100L == 0L) {
                           aerowalker.engine.WalkerEngine.LOGGER.warn("Walker at {}: hull impulse {} / {} is not a number - skipped (height error {}, target velocity {}, stance {})", new Object[]{be.getBlockPos(), impulse, angular, be.heightError, be.targetVelocity, be.stanceCount});
                        }

                     }
                  }
               }
            }
         }
      }
   }

   private static void holdOn(WalkerCoreBlockEntity be, ServerSubLevel sub, RigidBodyHandle handle) {
      BlockPos core = be.getBlockPos();

      for(LegRuntime leg : be.legs) {
         if(leg.damaged || leg.arm && NativeArmDrive.active(be,leg.built)) continue;
         WalkerCargo.Grip grip = leg.grip;
         if (grip != null && grip.segment() < leg.built.segmentOffsets.length) {
            Vec3 off = leg.built.segmentOffsets[grip.segment()];
            double reach = 0.97 * WalkerFrame.scaleOf(sub.logicalPose()) * leg.built.chain.reachTo(grip.segment(), new double[]{grip.plot().x + off.x, grip.plot().y + off.y, grip.plot().z + off.z});
            Vec3 hip = sub.logicalPose().transformPosition(leg.hipLocal(core));
            Vec3 toHeld = grip.world().subtract(hip);
            double d = toHeld.length();
            double over = Math.max(d - reach, leg.gripStrain - 0.05);
            if (!(over <= (double)0.0F) && !(d < 1.0E-6)) {
               Vector3d n = new Vector3d(toHeld.x / d, toHeld.y / d, toHeld.z / d);
               Vector3d v = handle.getLinearVelocity(new Vector3d());
               double wanted = Math.min((double)4.0F, (double)3.0F * over);
               double along = v.dot(n);
               if (along < wanted) {
                  handle.addLinearAndAngularVelocity((new Vector3d(n)).mul(wanted - along), new Vector3d());
               }
            }
         }
      }

   }

 private static Vector3d walkerAttitude(WalkerCoreBlockEntity c,ServerSubLevel s,RigidBodyHandle body,MassData mass,Vector3d worldError,Vector3d worldFeed,double dt,boolean supported){
  return walkerAttitude(c,s,body,mass,worldError,worldFeed,dt,supported,new Vector3d());
 }
 private static Vector3d walkerAttitude(WalkerCoreBlockEntity c,ServerSubLevel s,RigidBodyHandle body,MassData mass,Vector3d worldError,Vector3d worldFeed,double dt,boolean supported,Vector3d localReaction){
  var q=s.logicalPose().orientation();
  var budget=aerowalker.legs.GyroAuthority.budget(s,c.totalMass);
  var axis=new Vector3d(c.surfaceUp);
  var spin=body.getAngularVelocity(new Vector3d());
  if(!axis.isFinite()||axis.lengthSquared()<1e-12||!spin.isFinite()||!worldError.isFinite()||!worldFeed.isFinite())return new Vector3d();
  axis.normalize();
   
  double yawError=worldError.dot(axis),yawSpin=spin.dot(axis),yawFeed=worldFeed.dot(axis);
   
   
  var error=q.transformInverse(new Vector3d(worldError).fma(-yawError,axis));
  var localSpin=q.transformInverse(new Vector3d(spin));
  var tensor=mass.getInertiaTensor();
  var tiltImpulse=new Vector3d(
      tensor.m00()*budget.deltaX(error.x,localSpin.x,dt,supported),0,
      tensor.m22()*budget.deltaZ(error.z,localSpin.z,dt,supported));
  if(localReaction.isFinite()) {
   tiltImpulse.x-=budget.authorityX()*localReaction.x;
   tiltImpulse.z-=budget.authorityZ()*localReaction.z;
  }
  if(supported||budget.y()>0){
   double headingAuthority=aerowalker.legs.WalkerBalance.coverage(budget.y()*aerowalker.legs.WalkerBalance.WALKER_GYRO_BOOST,budget.load());
    
   boolean turning=!supported||Math.abs(c.yawRate)>1e-4||aerowalker.linkage.ConvoyFuelBalance.linked(c);
   double rate=yawFeed+(turning?Math.max(-.8,Math.min(.8,yawError*2))*headingAuthority:0);
   double localRate=q.transformInverse(new Vector3d(axis).mul(rate)).y;
   tiltImpulse.y=tensor.m11()*aerowalker.legs.WalkerBalance.steeringDelta(localRate,localSpin.y,dt);
  }
  return tiltImpulse.isFinite()?tiltImpulse:new Vector3d();
 }
 private static void recoverOrientation(WalkerCoreBlockEntity c,ServerSubLevel s,RigidBodyHandle body,MassData mass,double dt){
  var q=s.logicalPose().orientation();
  var up=q.transform(new Vector3d(0,1,0));
  var target=new Vector3d(c.surfaceUp);
  if(!up.isFinite()||!target.isFinite()||target.lengthSquared()<1e-9)return;
  target.normalize();
  double angle=Math.acos(Math.max(-1,Math.min(1,up.dot(target))));
  Vector3d error=up.cross(target,new Vector3d());
  if(error.lengthSquared()>1e-10)error.normalize(Math.min(angle,.65));
  else if(angle>Math.PI/2)error=q.transform(new Vector3d(.65,0,0));
  else error.zero();
  var impulse=walkerAttitude(c,s,body,mass,error,new Vector3d(),dt,false);
  if(impulse.isFinite())body.applyLinearAndAngularImpulse(new Vector3d(),impulse,true);
 }

 private static boolean gyroGround(WalkerCoreBlockEntity c){return c.upright()&&!c.climbing&&!c.flying&&!c.swimming&&!c.folded;}

 private static void applyStabilizedImpulse(RigidBodyHandle body,Vector3dc linear,Vector3dc angular,boolean local,WalkerCoreBlockEntity c,ServerSubLevel s,double dt){
  double x=0,y=0,z=0;
  for(var a:s.getPlot().getBlockEntityActors())if(a instanceof StabilizerEntity e&&!e.isRemoved()){switch(e.axis()){case X->{x+=e.strength()*e.responsiveness()*e.correction();}case Z->{z+=e.strength()*e.responsiveness()*e.correction();}case Y->{y+=e.strength()*e.responsiveness()*e.correction();}}}
  var q=s.logicalPose().orientation();
  var up=q.transform(new Vector3d(0,1,0));
  boolean attached=c.climbing||!aerowalker.engine.walker.WalkerFrame.isWorld(c.toSurface);
  double upright=java.lang.Math.max(0,up.y);
  boolean steering=(c.input&(aerowalker.engine.walker.WalkerBrain.KEY_LEFT|aerowalker.engine.walker.WalkerBrain.KEY_RIGHT))!=0||c.mouseTurnTicks>0||aerowalker.linkage.ConvoyFuelBalance.linked(c);

  double yaw=(steering?1:java.lang.Math.min(1,y))*(attached?1:upright);
  if(attached&&!c.flying){x=java.lang.Math.max(1,x);z=java.lang.Math.max(1,z);yaw=java.lang.Math.max(1,yaw);}

  boolean supported=c.stanceCount>0&&(c.comSupported||c.selfBalancing())&&!c.flying&&!c.swimming&&!c.climbing&&!c.folded;
  double sx=aerowalker.legs.NativeGaitPolicy.gyroScale(x,supported,attached&&!c.flying);
  double sz=aerowalker.legs.NativeGaitPolicy.gyroScale(z,supported,attached&&!c.flying);
  boolean ground=gyroGround(c);
  var torque=new Vector3d(angular.x()*sx,angular.y()*yaw,angular.z()*sz);
  if(!local){var t=q.transformInverse(new Vector3d(angular));t.mul(sx,yaw,sz);torque=q.transform(t);}
  if(ground)torque=new Vector3d(angular);  
  boolean waterFlight=c.flying&&aerowalker.FlightSupport.waterSurface(c);
  if(waterFlight){
   var t=local?new Vector3d(angular):q.transformInverse(new Vector3d(angular));
   t.y*=yaw;
   torque=local?t:q.transform(t);
  }
  var force=new Vector3d(linear);
  if(waterFlight){
   var world=local?q.transform(new Vector3d(force)):new Vector3d(force);
   world.y=java.lang.Math.max(0,world.y);
   force=local?q.transformInverse(world):world;
  } else if(c.flying){

   if(upright<.15){force.zero();torque.y=0;}
   else {var world=local?q.transform(new Vector3d(linear)):new Vector3d(linear);
    double lift=java.lang.Math.max(0,world.y);world.y=0;world.mul(upright);
    world.add(new Vector3d(up).mul(lift*upright));
    force=local?q.transformInverse(world):world;
   }
  }
  if(dt>0)aerowalker.linkage.GroundConvoyDrive.governImpulse(c,s,force,local,dt);
  if(aerowalker.linkage.SolidChain.blocked(c)){
   var world=local?q.transform(new Vector3d(force)):new Vector3d(force);world.x=0;world.z=0;force.set(local?q.transformInverse(world):world);
  }
  boolean ballast=false;
  if(dt>0){double sink=aerowalker.legs.FootModes.descentAcceleration(c,s,body);var mass=s.getMassTracker();if(Double.isFinite(sink)&&mass!=null&&!mass.isInvalid()&&Double.isFinite(mass.getMass())&&mass.getMass()>0){var world=local?q.transform(new Vector3d(force)):new Vector3d(force);ballast=true;world.y=-sink*mass.getMass()*java.lang.Math.min(dt,.05);force.set(local?q.transformInverse(world):world);}}
  if(dt>0&&!ballast&&aerowalker.engine.walker.FootContactDrive.active(c)){
   var drive=aerowalker.engine.walker.FootContactDrive.apply(c,s,body,force,local,dt);
   force=drive.force();

   double step=aerowalker.legs.ContactSuspension.gain(dt,17)/.25;
   var nativeTorque=local?new Vector3d(angular):q.transformInverse(new Vector3d(angular));
   if(ground){if(!drive.supported())nativeTorque.y=0;}
   else nativeTorque.mul(aerowalker.legs.ContactSuspension.gyro(x,drive.supported()),drive.supported()?yaw:0,aerowalker.legs.ContactSuspension.gyro(z,drive.supported())).mul(step);

   var mass=s.getMassTracker();
   double base=drive.supported()&&mass!=null&&!mass.isInvalid()?mass.getMass()*4:0;
   double loadMass=mass!=null&&!mass.isInvalid()?Math.max(mass.getMass(),Double.isFinite(c.totalMass)?c.totalMass:mass.getMass()):0;
   double stepDt=java.lang.Math.min(dt,.05);
   if(!ground){
    nativeTorque.x=aerowalker.legs.GyroAuthority.limit(nativeTorque.x,(base+aerowalker.legs.GyroCapacity.torque(x,loadMass))*stepDt);
    nativeTorque.z=aerowalker.legs.GyroAuthority.limit(nativeTorque.z,(base+aerowalker.legs.GyroCapacity.torque(z,loadMass))*stepDt);
   }
   torque=local?nativeTorque:q.transform(nativeTorque);
   if(!ground)torque.add(drive.moment());
  }
  if(!ground&&!aerowalker.engine.walker.FootContactDrive.active(c)&&!attached&&!c.swimming&&!c.flying){
   var mass=s.getMassTracker();double base=supported&&mass!=null&&!mass.isInvalid()?mass.getMass()*4:0;
   double loadMass=mass!=null&&!mass.isInvalid()?Math.max(mass.getMass(),Double.isFinite(c.totalMass)?c.totalMass:mass.getMass()):0;
   double stepDt=dt>0?java.lang.Math.min(dt,.05):.025;
   var t=local?torque:q.transformInverse(torque);
   t.x=aerowalker.legs.GyroAuthority.limit(t.x,(base+aerowalker.legs.GyroCapacity.torque(x,loadMass))*stepDt);
   t.z=aerowalker.legs.GyroAuthority.limit(t.z,(base+aerowalker.legs.GyroCapacity.torque(z,loadMass))*stepDt);
   torque=local?t:q.transform(t);
  }
  if(dt>0&&c.swimming){
   var orient=local?new Vector3d(angular):q.transformInverse(new Vector3d(angular));
   torque=local?orient:q.transform(orient);
  }
  if(dt>0&&c.flying) {
   var mass=s.getMassTracker();
   if(mass!=null&&!mass.isInvalid()&&mass.getMass()>0) {
    var world=local?q.transform(new Vector3d(force)):new Vector3d(force);
    var v=body.getLinearVelocity();
    double factor=aerowalker.legs.TravelDynamics.impulseScale(world.x,world.z,mass.getMass(),dt,aerowalker.engine.WalkersConfig.jetAccel(),world.x*v.x()+world.z*v.z()<0);
    world.x*=factor;world.z*=factor;force.set(local?q.transformInverse(world):world);
   }
  }
  if(ground&&dt>0){
   var mass=s.getMassTracker();
   if(mass!=null&&!mass.isInvalid()){
    double scale=WalkerFrame.scaleOf(s.logicalPose());
    var surface=c.toSurface.transform(local?q.transform(new Vector3d(force)):new Vector3d(force)).div(scale);
    var g=c.toSurface.transform(new Vector3d(DimensionPhysicsData.getGravity(s.getLevel()))).div(scale);
    surface.y=PlatformSupport.limitLift(c,mass,Math.max(0,-g.y),dt,surface.y);
    double h=Math.hypot(surface.x,surface.z),friction=Math.max(0,c.friction)*surface.y;
    if(h>friction&&h>1e-9){surface.x*=friction/h;surface.z*=friction/h;}
    var reaction=PlatformSupport.moment(c,s,mass,surface.y);
    var world=c.toSurface.transformInverse(surface.mul(scale));
    force.set(local?q.transformInverse(world):world);
    torque.add(local?reaction:q.transform(reaction));
   }
  }
  body.applyLinearAndAngularImpulse(force,torque,local);
 }

 private static void finishHullStep(WalkerCoreBlockEntity c,ServerSubLevel s,RigidBodyHandle body,double dt,boolean applied){
  if(!applied)aerowalker.legs.FootModes.ballast(c,s,body,dt);
  aerowalker.linkage.GroundConvoyDrive.brake(c,s,body,dt);
  if(!gyroGround(c)&&body.isValid()&&dt>0&&!c.climbing&&!c.flying&&!c.folded&&c.upright()&&(!FootContactDrive.standaloneGround(c)||c.stanceCount==0||c.airTicks>0)){
   var up=s.logicalPose().orientation().transform(new Vector3d(0,1,0));
   var axis=up.cross(new Vector3d(0,1,0),new Vector3d());
   double tilt=java.lang.Math.acos(java.lang.Math.max(-1,java.lang.Math.min(1,up.y)));
   boolean airborne=c.airTicks>0;
   double start=java.lang.Math.toRadians(airborne?12:28)+java.lang.Math.hypot(c.leanRoll,c.leanPitch);
   if(tilt>start){
    var w=body.getAngularVelocity(new Vector3d());
    if(axis.lengthSquared()<1e-9)axis.set(1,0,0);else axis.normalize();
    double rate=w.dot(axis),target=java.lang.Math.min(2.2,(tilt-start)*3);
    double correction=java.lang.Math.max(0,target-rate)*(1-java.lang.Math.exp(-9*dt));
    body.addLinearAndAngularVelocity(new Vector3d(),axis.mul(correction));
   }
  }

  if(body.isValid()&&c.isPowered()&&dt>0&&!c.climbing&&(c.flying||c.swimming||c.airTicks==0)){
   double reach=c.walking().stream().mapToDouble(l->l.built.chain.motionReach()).min().orElse(6);
   double cap=c.flying?aerowalker.engine.WalkersConfig.jetSpeed():c.swimming?aerowalker.engine.WalkersConfig.swimSpeed():aerowalker.legs.TravelDynamics.walkCap(reach,aerowalker.engine.WalkersConfig.walkSpeed(),aerowalker.engine.WalkersConfig.largeWalkSpeed());
   var v=body.getLinearVelocity(new Vector3d());double speed=Math.hypot(v.x,v.z);
   if(Double.isFinite(speed)&&speed>cap){double factor=(1-cap/speed)*(1-Math.exp(-12*dt));body.addLinearAndAngularVelocity(new Vector3d(-v.x*factor,0,-v.z*factor),new Vector3d());}
  }
  if(aerowalker.linkage.SolidChain.blocked(c)&&body.isValid()){
   var v=body.getLinearVelocity();double factor=1-java.lang.Math.exp(-12*dt);body.addLinearAndAngularVelocity(new Vector3d(-v.x()*factor,0,-v.z()*factor),new Vector3d());
  }
 }

 private static void applyDash(RigidBodyHandle body,Vector3dc linear,Vector3dc angular,WalkerCoreBlockEntity c){
  var delta=new Vector3d(linear);if(aerowalker.linkage.SolidChain.blocked(c)){delta.x=0;delta.z=0;}aerowalker.linkage.GroundConvoyDrive.governBoost(c,delta);body.addLinearAndAngularVelocity(delta,angular);
 }

 private static void launchAssembly(RigidBodyHandle body,Vector3dc linear,Vector3dc angular,WalkerCoreBlockEntity c){
  body.addLinearAndAngularVelocity(linear,angular);
  if(c.getLevel() instanceof net.minecraft.server.level.ServerLevel level){
   var container=dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level);
   if(container!=null){var velocity=body.getLinearVelocity(new Vector3d());var seen=new java.util.HashSet<java.util.UUID>();
    for(var leg:c.legs)for(var id:leg.built.segments)if(seen.add(id)&&container.getSubLevel(id) instanceof ServerSubLevel limb&&!limb.isRemoved()){
     var handle=RigidBodyHandle.of(limb);if(handle==null||!handle.isValid())continue;var current=handle.getLinearVelocity(new Vector3d());var spin=handle.getAngularVelocity(new Vector3d());
     handle.addLinearAndAngularVelocity(new Vector3d(velocity).sub(current),new Vector3d(-spin.x*.85,0,-spin.z*.85));
    }
   }
  }

 }
}
