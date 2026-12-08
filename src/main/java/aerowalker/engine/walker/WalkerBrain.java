package aerowalker.engine.walker;

import aerowalker.engine.WalkersConfig;
import aerowalker.engine.content.LegJointBlockEntity;
import aerowalker.engine.content.WalkerCoreBlock;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import aerowalker.engine.core.LegGait;
import aerowalker.engine.core.SupportPolygon;
import aerowalker.legs.StridePolicy;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import net.minecraft.server.level.ServerLevel;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;

public final class WalkerBrain {
   public static final int KEY_FORWARD = 1;
   public static final int KEY_BACK = 2;
   public static final int KEY_LEFT = 4;
   public static final int KEY_RIGHT = 8;
   public static final int KEY_UP = 16;
   public static final int KEY_DOWN = 32;
   public static final int KEY_JUMP = 64;
   public static final int KEY_GALLOP = 128;
   public static final int GEAR_SHIFT = 8;
   public static final int GEAR_MASK = 7;
   public static final int KEY_USE = 2048;
   public static final int KEY_ATTACK = 4096;
   public static final int KEY_DROP = 8192;
   public static final int KEY_INVENTORY = 16384;
   public static final int KEY_FLIGHT = 32768;
   public static final int KEY_DASH = 65536;
   public static final int KEY_GRAB = 131072;
   public static final int KEY_CRAB = 262144;
   public static final int KEY_LATCH = 524288;
   public static final int LATCH_KEEP = 264079;
   static final double CRAB_SPEED = 0.7;
   static final double LIFT_SPEED = 0.3;
   static final double LIFT_MARGIN = 0.4;
   static final double TOUCH = 0.15;
   static final double MOUSE_TURN_MAX = (double)1.5F;
   static final double MOUSE_TURN_ACCEL = (double)10.0F;
   static final double MOUSE_TURN_SMOOTH = 0.6;
   public static final int JUMP_CHARGE_TICKS = 30;
   static final double JUMP_ANGLE = Math.toRadians((double)32.0F);
   static final double GALLOP_SPEED = 1.7;
   public static final double[] GEAR_SPEED = new double[]{(double)0.5F, (double)1.0F, 2.2, (double)4.0F, (double)5.5F};
   public static final int[] GEAR_RPM = new int[]{0, 16, 32, 64, 128};
   static final double TILT_FOLLOW = 0.9;
   static final double MAX_TILT = Math.toRadians((double)35.0F);
   private static final double LEAD_TIME = (double)0.5F;
   private static final double STEP_TRIGGER = 0.7;
   private static final int REST_WALKING = 6;
   private static final int REST_STANDING = 40;
   private static final double SETTLE_DISTANCE = 0.6;
   private static final double TURN_RATE = 0.8;
   private static final double TURN_ACCEL = (double)1.5F;
   private static final double FOOT_CLEARANCE = 0.6;
   private static final double JET_JUMP = (double)3.0F;
   public static final int MOVE_KEYS = 255;
   public static final double MAX_LEAN = Math.toRadians((double)25.0F);
   private static final double LEAN_RATE = 0.03;
   static final double HULL_CLEARANCE = 0.6;
   private static final double PARK_CLEARANCE = 0.3;
   private static final double PARK_RATE = 0.04;
   static final double MAX_SAG = Math.toRadians((double)20.0F);
   private static final ThreadLocal<Vec3> TRAVEL = new ThreadLocal<>();
   private static final double BACK_SHUFFLE = 0.6;
   private static final double BIPED_FOOT = 0.6;
   private static final double MOTION_TILT = Math.toRadians((double)3.5F);
   private static final double MOTION_DIP = 0.05;

   private WalkerBrain() {
   }

   public static int gearOf(int keys) {
      return Math.min(GEAR_SPEED.length - 1, keys >> 8 & 7);
   }

   public static int maxGear(float rpm) {
      int gear;
      for(gear = 0; gear + 1 < GEAR_RPM.length && Math.abs(rpm) >= (float)GEAR_RPM[gear + 1]; ++gear) {
      }

      return gear;
   }

   public static void tick(WalkerCoreBlockEntity be, ServerSubLevel sub) {
      updatePark(be,sub);
      aerowalker.ControlState.update(be,sub);
      if(be.walking().isEmpty()&&!be.legs.isEmpty()&&be.getLevel()!=null)aerowalker.legs.SpatialArms.update(be,WalkerFrame.pose(sub.logicalPose(),be.toSurface,WalkerFrame.scaleOf(sub.logicalPose())),be.getBlockPos());

      Level level = be.getLevel();
      if (level != null && !be.walking().isEmpty()) {
         be.unpoweredTicks = be.isPowered() ? 0 : be.unpoweredTicks + 1;
         aerowalker.legs.FootModes.update(be,sub);
         WalkerClimb.update(be, sub, be.walking(), level.getGameTime());
         be.hullOrientation = new Quaterniond(sub.logicalPose().orientation());
         double scale = WalkerFrame.scaleOf(sub.logicalPose());
         be.frameScale = scale;
         if (!be.groundPoseValid(sub) && !be.climbing) {
            be.releaseUnsupportedPose();
         } else if (be.upright() && Math.abs(scale - (double)1.0F) < 1.0E-9) {
            plan(be, sub, sub.logicalPose());
         } else {
            WalkerFrame.with(be.toSurface, scale, () -> plan(be, sub, WalkerFrame.pose(sub.logicalPose(), be.toSurface, scale)));
         }

      }

      var heatBody=RigidBodyHandle.of(sub);
      double heatSpeed=0;
      if(heatBody!=null&&heatBody.isValid()){var v=heatBody.getLinearVelocity(new Vector3d());heatSpeed=Math.hypot(v.x,v.z);}
      JetHeat.tick(be,heatSpeed);
      aerowalker.DirectionalBoost.tick(be,sub); aerowalker.Propulsion.sync(be);
   }

   private static void plan(WalkerCoreBlockEntity be, ServerSubLevel sub, Pose3dc pose) {
      aerowalker.linkage.Convoys.steer(be,sub);
      if(!be.flying&&!be.swimming)aerowalker.legs.LegSettings.enter(be);else aerowalker.legs.LegSettings.leave();
      try { aerowalker.legs.AdaptiveGait.preparePlanner(be,sub,pose);
      Level level = be.getLevel();
      List<LegRuntime> legs = be.walking();
      if (level != null && !legs.isEmpty()) {
         long time = level.getGameTime();
         BlockPos core = be.getBlockPos();
         int n = legs.size();
         boolean biped = ((LegRuntime)legs.get(0)).biped();
         boolean changed = false;
         if (time - be.lastInputTime > 10L) {
            be.input = be.latchedInput;
            be.leanRollTarget = be.leanPitchTarget = (double)0.0F;
         }

         boolean powered = be.isPowered();
         int keys = be.parked ? 0 : (powered ? be.input : be.input & -256);
         boolean leanAllowed = powered && !be.parked;
         int topGear = aerowalker.linkage.Convoys.limitGear(be,maxGear(be.walkerRpm()));
         updateStabilizerTilt(be,sub);
         be.setLoad(WalkerEnergy.load(be, legs, be.parked ? 0 : be.input, topGear));
         be.leanRoll += clamp((leanAllowed ? be.leanRollTarget : (double)0.0F) - be.leanRoll, -0.03, 0.03);
         be.leanPitch += clamp((leanAllowed ? be.leanPitchTarget : (double)0.0F) - be.leanPitch, -0.03, 0.03);
         if ((keys & 255) != 0) {
            be.gear = gearOf(keys);
         }

         be.gear = Math.min(be.gear, topGear);
         double minStand = Double.MAX_VALUE;
         double minSpeed = Double.MAX_VALUE;

         for(LegRuntime leg : legs) {
            minStand = Math.min(minStand, leg.gait().standHeight());
            minSpeed = Math.min(minSpeed, leg.gait().speed());
         }

         if ((keys & 16) != 0) {
            be.heightOffset += 0.05;
         }

         if ((keys & 32) != 0) {
            be.heightOffset -= 0.05;
         }

         be.heightOffset = Math.max(-0.6 * minStand, Math.min(0.15 * minStand, be.heightOffset));
         boolean gyroGround=be.upright()&&!be.climbing&&!be.flying&&!be.swimming&&!be.folded;
         if(gyroGround)for(var leg:legs)leg.loadUnits=HingeLoad.units(sub,leg);
         boolean loadStalled=gyroGround&&PlatformSupport.travelBlocked(be,sub);
          
         if(loadStalled){be.jumpCharging=false;be.jumpCharge=0;}
         boolean jumpKey = !loadStalled && (keys & 64) != 0;
         boolean footed = be.airTicks == 0 && be.stanceCount >= Math.max(1, n / 2);
         if (be.airTicks > 0) {
            --be.airTicks;
         }

         boolean launch = false;
         if (jumpKey && (footed || be.jumpCharging && be.airTicks==0) && !be.parked && !be.flying && !be.swimming && !be.climbing && be.jumpVelocity == (double)0.0F && be.upright() && (be.jumpCharging||legsReach(be,pose,core,Math.max(.12,.08*minStand)))) {
            if (!be.jumpCharging) {
               be.jumpCharge = (double)0.0F;
            }

            be.jumpCharging = true;
            be.jumpCharge = Math.min((double)1.0F, be.jumpCharge + 0.03333333333333333);
            be.jumpAim = keys & 15;
         } else if (be.jumpCharging) {
            be.jumpCharging = false;
            launch = !jumpKey && footed && be.jumpCharge>=.12 && legsReach(be,pose,core,Math.max(.12,.08*minStand));
            if(!launch)be.jumpCharge=0;
         }

         be.crouch = be.jumpCharging ? (0.04 + 0.16 * be.jumpCharge) * minStand * (Math.abs(be.throttle)+Math.abs(be.strafe)>.1?.45:1) : 0;
         if(be.jumpCharging&&!legsReach(be,pose,core,Math.min(.15,be.crouch)))be.crouch=Math.min(be.crouch,.04*minStand);
         boolean jetJump = !JetHeat.blocked(be) && aerowalker.Propulsion.canFly(be) && !be.flying && WalkerFuel.hasLava(be) && !WalkerFlight.flooded(be, legs);
         if (jetJump && be.jumpCharging && !be.jetJump) {
            WalkerFlight.light(be, true);
            be.jetJump = true;
            be.jetJumpTicks = -1;
         }

         if (be.jetJump) {
            if (launch) {
               be.jetJumpTicks = 0;
            } else if (be.jetJumpTicks >= 0) {
               ++be.jetJumpTicks;
            }

            boolean down = be.jetJumpTicks > 10 && footed;
            boolean dropped = be.jetJumpTicks < 0 && !be.jumpCharging;
            if (down || dropped || be.flying || WalkerFlight.flooded(be, legs)) {
               if (!be.flying) {
                  WalkerFlight.light(be, false);
               }

               be.jetJump = false;
            }
         }

         int drive = keys;
         String selectedGait = aerowalker.legs.LegSettings.get(be).style();
         boolean gallop = !loadStalled && !be.isCalcifer() && ((drive & 128) != 0 || selectedGait.equals("gallop") && !be.flying && !be.swimming && !be.climbing) && (drive & 3) != 0;
         var gyroBudget=gyroGround?aerowalker.legs.GyroAuthority.budget(sub,be.totalMass):null;
         double gyroWalk=gyroBudget!=null?gyroBudget.walk():1;
         double gearMul = GEAR_SPEED[be.gear] * (gallop ? 1.7 : (double)1.0F);
         double wantThrottle = (double)(((drive & 1) != 0 ? 1 : 0) - ((drive & 2) != 0 ? 1 : 0));
         var command = aerowalker.ControlState.get(be);
         boolean analog = command != null && !aerowalker.linkage.GroundConvoyDrive.follower(be) && !be.parked && powered;
         if (analog) wantThrottle = command.throttle();
         double tilt=pose.orientation().transform(new Vector3d(0,1,0)).angle(new Vector3d(0,1,0));
         if(!be.climbing&&!be.flying&&!be.swimming){

            if(be.throttle*wantThrottle<0)wantThrottle=0;
            wantThrottle*=clamp((Math.toRadians(65)-tilt)/Math.toRadians(35),0,1);
         }
         if(loadStalled)wantThrottle=0;
         double throttleRate=tilt>Math.toRadians(30)?.045:.065;
         be.throttle += clamp(wantThrottle-be.throttle,-throttleRate,throttleRate);
         double side = (double)(((drive & 4) != 0 ? 1 : 0) - ((drive & 8) != 0 ? 1 : 0));
         boolean crab = (drive & 262144) != 0;
         boolean keySteer = analog ? Math.abs(command.steer())>1e-6 : side != (double)0.0F && !crab;
         double mouseRate = leanAllowed && !keySteer ? be.mouseTurn / 0.05 : (double)0.0F;
         be.mouseTurn = (double)0.0F;
         be.mouseTurnRate += (mouseRate - be.mouseTurnRate) * 0.6;
         if (Math.abs(mouseRate) > 1.0E-6) {
            be.mouseTurnTicks = 4;
         } else if (be.mouseTurnTicks > 0) {
            --be.mouseTurnTicks;
         }

         boolean mouseSteering = be.mouseTurnTicks > 0 && !keySteer;
         double steer = keySteer ? side : 0.0;
         if (analog) steer = command.steer();
         double wantStrafe=analog?command.strafe():(crab?-side:0);
         if(loadStalled)wantStrafe=0;
         be.strafe += Math.max(-0.08, Math.min(0.08, wantStrafe - be.strafe));
         if (gallop) {
            be.gallopPhase += 0.6981317007977318;
         }

         double gaitScale = Math.max(be.upright() && !be.climbing ? .65 : .1, Math.min(1.0, 2.2 - be.gaitLag));
         Direction facing = aerowalker.legs.LegSettings.forward(be);
         Vec3 fwd = pose.transformNormal(Vec3.atLowerCornerOf(facing.getNormal()));
         fwd = new Vec3(fwd.x, (double)0.0F, fwd.z);
         fwd = fwd.lengthSqr() < 1.0E-6 ? new Vec3((double)0.0F, (double)0.0F, (double)-1.0F) : fwd.normalize();
         var route=GroundLimbSafety.latchedRoute(be,sub,pose,legs,fwd,(keys&15)==1 && !crab && !analog && !mouseSteering && powered && !be.parked);
         if(route!=null)steer=route.steer();
         Vector3d xAxis = pose.orientation().transform(new Vector3d((double)1.0F, (double)0.0F, (double)0.0F));
         double yaw = Math.atan2(-xAxis.z, xAxis.x);
         if (!be.yawInitialised) {
            be.desiredYaw = yaw;
            be.yawInitialised = true;
         }

         if (launch) {
            launchJump(be, level, keys | be.jumpAim, fwd, minStand, jetJump && WalkerFuel.burn(be, (double)100.0F));
            changed = true;
         }

         double swivelUse = (double)0.0F;

         for(LegRuntime leg : legs) {
            if (leg.state == LegRuntime.State.STANCE && leg.grounded) {
               swivelUse = Math.max(swivelUse, leg.built.chain.swivelUse(leg.built.angles));
            }
         }

         double turnScale = clamp((double)1.0F - (double)3.5F * (swivelUse - 0.8), 0.3, (double)1.0F);
         double walking = (double)1.0F / ((double)1.0F + 0.15 * Math.abs(be.throttle) * gearMul);
         double turnGait = Math.max(0.65, Math.min((double)1.0F, (2.6 - be.gaitLag) / 1.2));
         be.turnLimit += (turnGait * turnScale - be.turnLimit) * 0.1;
         double maxTurn = 0.8 * (0.6 + 0.4 * Math.min(gearMul, (double)2.0F)) * be.turnLimit * walking * (gyroBudget!=null?gyroBudget.turn():aerowalker.legs.GyroAuthority.turnScale(sub));
         double weightRatio=1;
         if(BuiltLegDriver.projectedMode(be)){
            double reference=Math.max(32,64.0*legs.size());
            if(Double.isFinite(be.totalMass))weightRatio=Math.max(1,be.totalMass/reference);
            if(gyroBudget==null)maxTurn*=Math.max(.45,Math.pow(weightRatio,-.25));
         }
         double wantTurn = mouseSteering ? clamp(be.mouseTurnRate, (double)-1.5F * maxTurn, (double)1.5F * maxTurn) : steer * maxTurn;
         double accel = (mouseSteering ? (double)10.0F : (double)1.5F) * (gyroBudget!=null?gyroBudget.turn():1);
         be.turnRate += clamp(wantTurn - be.turnRate, -accel * 0.05, accel * 0.05);
         be.yawRate = be.turnRate;
          
          
         if(loadStalled || gyroGround && !mouseSteering && Math.abs(steer)<1e-4 && !aerowalker.linkage.ConvoyFuelBalance.linked(be)) {
            be.turnRate=be.yawRate=0;
            be.desiredYaw=yaw;
         } else be.desiredYaw += be.yawRate * 0.05;
         double yawErr = wrap(be.desiredYaw - yaw);
         if (Math.abs(yawErr) > 0.3) {
            be.desiredYaw = yaw + Math.copySign(0.3, yawErr);
         }

         Vector3dc comLocal = sub.getMassTracker().getCenterOfMass();
         Vec3 com = comLocal != null ? pose.transformPosition(new Vec3(comLocal.x(), comLocal.y(), comLocal.z())) : pose.transformPosition(Vec3.atCenterOf(core));
         be.assemblyComOffset=assemblyComOffset(be,sub);
         com=com.add(be.assemblyComOffset);
         Vec3 right = new Vec3(-fwd.z, (double)0.0F, fwd.x);
         Vec3 drive2d = fwd.scale(be.throttle).add(right.scale(be.strafe * 0.7));
         Vec3 commandVel = aerowalker.linkage.Convoys.hitchVelocity(be, sub, pose, (drive2d.lengthSqr() > 1.0 ? drive2d.normalize() : drive2d).scale(minSpeed * gearMul));
         if(gyroBudget!=null)commandVel=commandVel.scale(gyroWalk);
         double weightPace=1;
         if(gyroGround){
            double installed=legs.stream().mapToDouble(l->l.loadUnits).sum();
            weightPace=aerowalker.legs.WalkerBalance.weightPace(weightRatio,be.totalMass/Math.max(1,installed*aerowalker.engine.core.PlatformLoad.RATED_MASS_PER_LEG));
            commandVel=commandVel.scale(weightPace);
         }
         if(loadStalled||route!=null&&route.speed()==0)commandVel=Vec3.ZERO;
         if(!be.flying&&!be.swimming){
            double reach=legs.stream().mapToDouble(l->l.built.chain.motionReach()).min().orElse(6);
            double cap=aerowalker.legs.TravelDynamics.walkCap(reach,aerowalker.engine.WalkersConfig.walkSpeed(),aerowalker.engine.WalkersConfig.largeWalkSpeed());
            commandVel=commandVel.scale(aerowalker.legs.TravelDynamics.velocityScale(commandVel.x,commandVel.z,cap));
         }
         boolean idle = loadStalled || (Math.abs(be.throttle) < 0.05 && Math.abs(be.strafe) < 0.05 || route!=null&&route.speed()==0) && steer == 0 && !mouseSteering && commandVel.horizontalDistance() < .05;
         be.idleTicks = idle ? be.idleTicks + 1 : 0;
         if (!idle) {
            for(LegRuntime leg : legs) {
               leg.settled = false;
            }
         }

         boolean flightKey = (be.input & '耀') != 0 && time - be.lastInputTime <= 10L;
         if (flightKey && !be.flightKeyHeld) {
            if (!aerowalker.Propulsion.canFly(be) && WalkerClimb.canClimb(legs)) {
               be.suctionOff = !be.suctionOff;
               WalkerFlight.tell(be, sub, be.suctionOff ? "aerowalker.suction.off" : "aerowalker.suction.on");
               changed = true;
            } else {
               changed |= WalkerFlight.toggle(be, sub, legs, powered);
            }
         }

         be.flightKeyHeld = flightKey;
         boolean dashKey = (be.input & 65536) != 0 && time - be.lastInputTime <= 10L;
         if (dashKey && powered) {
            if (!be.dashKeyHeld) {
               be.dashCharge = (double)0.0F;
            }

            be.dashCharge = Math.min((double)1.0F, be.dashCharge + 0.05);
         } else if (be.dashKeyHeld && powered) {
            changed |= WalkerDash.fire(be, sub, time, 0.3 + 0.7 * be.dashCharge);
            be.dashCharge = (double)0.0F;
         }

         be.dashKeyHeld = dashKey;
         boolean grabKey = (be.input & 131072) != 0 && time - be.lastInputTime <= 10L;
         if (grabKey && !be.grabKeyHeld) {
            WalkerGrab.toggle(be, sub);
         }

         be.grabKeyHeld = grabKey;
         if (be.dashCarry > 0) {
            --be.dashCarry;
         }

         if (!be.flying || aerowalker.Propulsion.canFly(be) && WalkersConfig.jetFlight()) {
            if (be.flying && (!powered || be.parked) && !be.jetsStopping) {
               be.jetsStopping = true;
               WalkerFlight.light(be, false);
               changed = true;
            }
         } else {
            WalkerFlight.stop(be, legs);
            changed = true;
         }

         if (!be.flying && !be.swimming) {
            be.flightPitch *= 0.9;
            be.flightRoll *= 0.9;
         }

         if (be.flying) {
            RigidBodyHandle flyHandle = RigidBodyHandle.of(sub);
            WalkerFlight.tick(be, sub, legs, commandVel, flyHandle != null ? be.toSurface.transform(flyHandle.getLinearVelocity(new Vector3d())).div(be.frameScale) : new Vector3d(), keys, time);

            if (changed || time % 10L == 0L) {
               be.syncToClients();
            }

         } else {
            RigidBodyHandle swimHandle = RigidBodyHandle.of(sub);
            if (WalkerSwim.tick(be, sub, legs, pose, com, commandVel, swimHandle != null ? be.toSurface.transform(swimHandle.getLinearVelocity(new Vector3d())).div(be.frameScale) : new Vector3d(), time)) {

               if (changed || time % 10L == 0L) {
                  be.syncToClients();
               }

            } else {
               WalkerLimbs.update(be, pose, core);
               boolean groundWalking = be.upright() && !be.climbing;
               if(FootContactDrive.standaloneGround(be))for(var leg:legs)GroundLimbSafety.configure(be,leg);
               boolean originalGround=FootContactDrive.standaloneGround(be);
                
               if(originalGround && commandVel.horizontalDistance()>.05 && !be.jumpCharging && be.airTicks==0){
                  double run=commandVel.horizontalDistance();
                  double rise=Math.max(0,-(be.terrainNormal.x*commandVel.x+be.terrainNormal.z*commandVel.z)/Math.max(.4,be.terrainNormal.y));
                  double pace=ProjectedBodyMotion.terrainPace(rise,run,minStand);
                  for(var leg:legs)if(leg.state==LegRuntime.State.SWING&&leg.swingFrom!=null&&leg.swingTo!=null){
                     Vec3 delta=leg.swingTo.subtract(leg.swingFrom);
                     pace=Math.min(pace,ProjectedBodyMotion.terrainPace(delta.y,delta.horizontalDistance(),minStand));
                  }
                  be.terrainWalkPace=ProjectedBodyMotion.follow(be.terrainWalkPace,pace,pace<be.terrainWalkPace?.32:.12,.13);
                  commandVel=commandVel.scale(be.terrainWalkPace);
               }else be.terrainWalkPace=1;

               for(LegRuntime leg : legs) {
                  if (leg.state == LegRuntime.State.SWING && time >= leg.swingStart + (long)leg.swingTicks) {
                     LegGait gait = leg.gait();
                     if(originalGround){
                        Vec3 target=leg.swingTo;
                        var hit=aerowalker.legs.GroundProbe.plannedContact(be,sub,leg,target,.45,.55);
                        leg.anchor=hit!=null && TerrainProbe.standable(hit) && acceptableGround(be,leg,hit,target.y) ? hit.point():target;
                        leg.grounded=hit!=null && TerrainProbe.standable(hit) && acceptableGround(be,leg,hit,target.y);
                        if(leg.grounded){leg.friction=hit.friction();footfall(be,level,hit,1.0F,leg);leg.failedFoothold=null;}
                        leg.state=LegRuntime.State.STANCE;leg.landedAt=time;leg.groundSeek=false;changed=true;
                        continue;
                     }
                     Vec3 landAt = leg.actualFoot != null ? new Vec3(leg.actualFoot.x, leg.swingTo.y, leg.actualFoot.z) : leg.swingTo;
                     boolean normalGround = be.upright() && !be.climbing;
                     TerrainProbe.Ground g = normalGround && leg.actualFoot != null
                        ? aerowalker.legs.GroundProbe.contact(be, sub, leg, leg.actualFoot, .68, .30)
                        : TerrainProbe.down(level, landAt.add(0, gait.stepHeight() + .6, 0), gait.stepHeight() * 2 + 1.5, sub);
                     double landingError = leg.actualFoot == null ? Double.POSITIVE_INFINITY : Math.hypot(leg.actualFoot.x-leg.swingTo.x,leg.actualFoot.z-leg.swingTo.z);

                     boolean recoveryLanding = normalGround && time >= leg.swingStart + leg.swingTicks + 4L && g != null && leg.actualFoot != null
                        && aerowalker.legs.MotionProfile.soleContact(leg.actualFoot.y-g.point().y,0)
                        && reachable(leg,pose,core,g.point());
                     if (g != null && TerrainProbe.standable(g) && leg.actualFoot != null && (recoveryLanding || (normalGround ? aerowalker.legs.MotionProfile.soleContact(leg.actualFoot.y-g.point().y,landingError) : aerowalker.legs.MotionProfile.landingContact(leg.actualFoot.y-g.point().y,landingError)))) {
                        if (normalGround && !idle && !StridePolicy.walkingProgress(g.point().x-leg.swingFrom.x,g.point().y-leg.swingFrom.y,g.point().z-leg.swingFrom.z,
                              StridePolicy.minimumTravel(gait.stride(),leg.maxHalfStride())*.7,0,0)) {
                           leg.failedFoothold = leg.swingTo;
                           leg.retryFootholdAt = time + 14;
                           leg.blockedTicks = Math.max(4,leg.blockedTicks);
                        } else {
                           leg.failedFoothold = null;
                        }
                        if(normalGround && !recoveryLanding && landingError<=.12) {
                           TerrainProbe.Ground planned=aerowalker.legs.GroundProbe.plannedContact(be,sub,leg,leg.swingTo,.22,.22);
                           leg.anchor=planned!=null && Math.abs(planned.point().y-g.point().y)<.15 ? planned.point() : g.point();
                        } else leg.anchor = g.point();
                        leg.friction = g.friction();
                        leg.grounded = true;
                        footfall(be, level, g, 1.0F, leg);
                     } else {
                        if (time < leg.swingStart + leg.swingTicks + (be.upright() && !be.climbing ? 6L : 3L)) continue;
                        if (normalGround) {
                           leg.failedFoothold = leg.swingTo;
                           leg.retryFootholdAt = time + 14;
                           leg.blockedTicks = Math.max(4,leg.blockedTicks);
                           leg.footingCooldown = 0;
                        }
                        leg.anchor = leg.actualFoot != null ? leg.actualFoot : leg.swingTo;
                        leg.grounded = false;
                     }

                     leg.state = LegRuntime.State.STANCE;
                     leg.landedAt = time;
                     changed = true;
                  }
               }

               for(LegRuntime leg : legs) {
                  if ((!be.upright() || be.climbing) && leg.state == LegRuntime.State.STANCE && leg.actualFoot != null && leg.grounded && Math.hypot(leg.actualFoot.x - leg.anchor.x, leg.actualFoot.z - leg.anchor.z) > 0.45 && pose.transformPosition(leg.hipLocal(core)).distanceTo(leg.anchor) > leg.comfortReach(core)) {
                     TerrainProbe.Ground g = TerrainProbe.down(level, new Vec3(leg.actualFoot.x, leg.anchor.y + (double)1.0F, leg.actualFoot.z), (double)3.0F, sub);
                     if (g != null && TerrainProbe.standable(g)) {
                        be.skated += Math.hypot(g.point().x - leg.anchor.x, g.point().z - leg.anchor.z);

                        leg.anchor = g.point();
                        changed = true;
                     }
                  }
               }

               RigidBodyHandle handle = RigidBodyHandle.of(sub);
               Vector3d velocity = handle != null ? handle.getLinearVelocity(new Vector3d()) : new Vector3d();
               be.toSurface.transform(velocity).div(be.frameScale);
               double vy = velocity.y;
               double fallSpeed = Math.max(0,-vy);

               if(originalGround&&be.airTicks>0&&be.jumpVelocity<=0&&vy<-.10){
                  for(LegRuntime l:legs){
                     if(l.actualFoot==null||l.heldElsewhere()||l.damaged||time-l.takeoffTime<3)continue;
                     var hit=aerowalker.legs.GroundProbe.contact(be,sub,l,l.actualFoot,.38,.12);
                     if(hit!=null&&l.actualFoot.y-hit.point().y<=.025&&l.actualFoot.y-hit.point().y>=-.12){be.airTicks=0;break;}
                  }
               }
               if(be.airTicks==0 && vy<=.1 && be.jumpVelocity<=0) for(LegRuntime leg:legs) leg.jumpReleased=false;
               if(be.airTicks>0 || be.jumpVelocity>0){
                  for(LegRuntime leg:legs){leg.grounded=false;leg.groundSeek=false;leg.state=LegRuntime.State.STANCE;leg.jumpReleased=true;}
                  be.stanceCount=0;be.stanceCoreHeight=Double.NaN;
               }
               Vec3 shove = updateUrgency(be, pose, velocity, fallSpeed, fwd, be.idleTicks < 20);
               double urgency = be.urgency;

               boolean bracing = originalGround && be.groundPoseValid(sub) && be.airTicks==0
                  && be.jumpVelocity<=0 && !be.jumpCharging && (fallSpeed>.20 && be.stanceCount==0 || fallSpeed>1.4 || urgency>.65);
               if(bracing) for(LegRuntime leg:legs) {
                  if(leg.damaged || leg.heldElsewhere() || leg.jumpReleased || leg.actualFoot==null
                        || leg.state==LegRuntime.State.STANCE && leg.grounded) continue;
                  TerrainProbe.Ground contact=aerowalker.legs.GroundProbe.contact(be,sub,leg,leg.actualFoot,.38,.12);
                  if(contact==null || leg.actualFoot.y-contact.point().y>.025 || leg.actualFoot.y-contact.point().y<-.12
                     || !reachable(leg,pose,core,contact.point()) || tooCloseToOtherFeet(legs,leg,contact.point())) continue;
                  leg.anchor=contact.point();leg.friction=contact.friction();leg.grounded=true;
                  leg.state=LegRuntime.State.STANCE;leg.groundSeek=false;leg.landedAt=time;
                  leg.takeoff=null;leg.hangLift=0;changed=true;
               }
               int downFeet = 0;
               int stretched = 0;

               for(LegRuntime leg : legs) {
                  if (leg.state == LegRuntime.State.STANCE && !leg.heldElsewhere() && leg.grounded) {
                     ++downFeet;
                     if (pose.transformPosition(leg.hipLocal(core)).distanceTo(leg.anchor) > leg.comfortReach(core)) {
                        ++stretched;
                     }
                  }
               }

               boolean lifted = be.upright() && vy > 0.3 && be.heightError < -0.4 && downFeet > 0 && stretched * 2 >= downFeet;
               boolean descending = be.upright() && commandVel.lengthSqr() > 1.0E-4 && be.terrainNormal.x * commandVel.x + be.terrainNormal.z * commandVel.z > 0.05 * commandVel.length();
               int holdingFeet = downFeet;

               for(LegRuntime leg : legs) {
                  if (leg.state == LegRuntime.State.STANCE && !leg.heldElsewhere()) {
                     Vec3 hipW = pose.transformPosition(leg.hipLocal(core));
                     boolean overstretched = leg.grounded && hipW.distanceTo(leg.anchor) > (groundWalking ? leg.built.chain.motionReach() : leg.comfortReach(core));
                     if(originalGround){
                        if (overstretched && (lifted || !reachable(leg,pose,core,leg.anchor)
                              || !idle && trailing(leg,hipW,commandVel))) {
                           ++be.lostFooting;
                           leg.grounded = false;
                           leg.outOfReachTicks = 0;
                           --holdingFeet;
                           leg.groundSeek=false;leg.footingCooldown=3;
                           leg.anchor=leg.actualFoot!=null?leg.actualFoot:pose.transformPosition(leg.neutralLocal(core));
                           changed = true;
                        }

                     } else {
                        Vec3 anchorOffset=hipW.subtract(leg.anchor);
                        double travelBudget=StridePolicy.travelBudget(anchorOffset.x,anchorOffset.y,anchorOffset.z,commandVel.x,commandVel.z,leg.built.chain.motionReach()*.985);
                        boolean exhausted=groundWalking&&!idle&&leg.grounded&&commandVel.horizontalDistance()>.12
                           && trailing(leg,hipW,commandVel)&&travelBudget<Math.max(.12,commandVel.horizontalDistance()*.10);
                        if (overstretched && (groundWalking || lifted || descending && trailing(leg, hipW, commandVel)) || exhausted) {
                           ++be.lostFooting;
                           leg.grounded = false;
                           leg.outOfReachTicks = 0;
                           --holdingFeet;
                           leg.groundSeek=false;leg.footingCooldown=3;
                           leg.anchor=leg.actualFoot!=null?leg.actualFoot:pose.transformPosition(leg.neutralLocal(core));
                           changed = true;
                           continue;
                        }

                     }

                     boolean steppedDown = leg.anchor.y < hipW.y - (double)0.5F * leg.gait().standHeight();
                     if (leg.grounded && hipW.distanceTo(leg.anchor) > leg.built.chain.reach() + 0.35) {
                        if (groundWalking || vy < (double)-3.0F || !steppedDown || ++leg.outOfReachTicks > 12) {
                           ++be.lostFooting;
                           leg.grounded = false;
                           leg.outOfReachTicks = 0;
                           changed = true;
                        }
                     } else {
                        leg.outOfReachTicks = 0;
                     }

                     if (leg.grounded) {
                        TerrainProbe.Ground ground = groundWalking ? aerowalker.legs.GroundProbe.plannedContact(be,sub,leg,leg.anchor,.5,.45) : TerrainProbe.down(level,leg.anchor.add(0,.5,0),1,sub);
                        TerrainProbe.Ground physical=groundWalking&&leg.actualFoot!=null
                           ? aerowalker.legs.GroundProbe.contact(be,sub,leg,leg.actualFoot,.35,.30) : ground;
                        boolean inContact=originalGround || !groundWalking || physical!=null && leg.actualFoot!=null
                           && Math.abs(leg.actualFoot.y-physical.point().y)<.23
                           && Math.hypot(leg.actualFoot.x-leg.anchor.x,leg.actualFoot.z-leg.anchor.z)<.65;
                        if (ground != null && TerrainProbe.standable(ground) && Math.abs(ground.point().y-leg.anchor.y) < .38 && inContact) {
                           leg.missedGround = 0;
                        } else if (++leg.missedGround >= 2) {
                           leg.grounded = false;
                           leg.missedGround = 0;
                           changed = true;
                        }
                     }

                     if (leg.grounded) {
                        leg.groundSeek = false;
                        leg.hangLift = (double)0.0F;
                        if(!leg.jumpReleased)leg.takeoff = null;
                     } else {
                        if (groundWalking && leg.footingCooldown==0 && !leg.jumpReleased && be.airTicks <= 0 && vy <= .1 && leg.actualFoot != null) {
                           TerrainProbe.Ground contact = aerowalker.legs.GroundProbe.contact(be,sub,leg,leg.actualFoot,.30,.23);
                           if (contact != null && (!originalGround || downFeet>0 || leg.actualFoot.y-contact.point().y<=.025) && aerowalker.legs.MotionProfile.soleContact(leg.actualFoot.y-contact.point().y,0)
                                 && reachable(leg,pose,core,contact.point())) {
                              leg.groundSeek = false;
                              leg.anchor = contact.point();
                              leg.friction = contact.friction();
                              leg.grounded = true;
                              leg.landedAt = time;
                              leg.hangLift = 0;
                              if(!leg.jumpReleased)leg.takeoff = null;
                              changed = true;
                              continue;
                           }
                        }
                        if (leg.jumpReleased) { leg.groundSeek=false; leg.reachForGround=false; leg.hangLift=0; continue; }
                        if(originalGround){
                            
                            
                           leg.reachForGround=false;
                           Vec3 rest=pose.transformPosition(leg.hangFootLocal(core));
                           double depth=Math.max(.5,hipW.y-rest.y)+Math.max(.3,fallSpeed*.1);
                           var hit=aerowalker.legs.GroundProbe.plannedContact(be,sub,leg,rest,Math.max(.5,hipW.y-rest.y),depth);
                           double lift=hit==null?0:Math.max(0,hit.point().y+.05-rest.y);
                           leg.hangLift+=(lift-leg.hangLift)*(lift>leg.hangLift?.5:.25);
                           if(leg.footingCooldown>0)--leg.footingCooldown;
                           boolean usable=hit!=null && TerrainProbe.standable(hit) && acceptableGround(be,leg,hit,rest.y)
                               && hipW.distanceTo(hit.point())<=leg.comfortReach(core)+Math.min(.5,fallSpeed*.05);
                           if(usable && be.airTicks<=0 && vy<=1 && (leg.footingCooldown==0 || fallSpeed>2)
                                 && hit.point().y>=rest.y+leg.hangLift-.15-fallSpeed*.05){
                              leg.anchor=hit.point();leg.friction=hit.friction();leg.grounded=true;
                              leg.groundSeek=false;leg.landedAt=time;leg.hangLift=0;leg.takeoff=null;changed=true;
                              footfall(be,level,hit,1.0F+(float)Math.min(1,fallSpeed/8),leg);
                           } else {leg.anchor=usable?hit.point():rest;leg.groundSeek=usable && vy<=1;}
                           continue;
                        }
                        leg.reachForGround = !be.upright() || be.climbing || groundWalking;
                        Vec3 rest = pose.transformPosition(groundWalking ? leg.neutralLocal(core) : leg.hangFootLocal(core));
                        TerrainProbe.Ground under = originalGround
                           ? aerowalker.legs.GroundProbe.down(be,sub,rest,Math.min(Math.max(.5,hipW.y-rest.y),groundStepLimit(leg)),1+fallSpeed*.05)
                           : TerrainProbe.down(level, new Vec3(rest.x, hipW.y, rest.z), Math.max((double)0.5F, hipW.y - rest.y) + (double)1.0F + fallSpeed * 0.05, sub);
                        double liftTo = under == null ? (double)0.0F : Math.max((double)0.0F, under.point().y + 0.05 - rest.y);
                        leg.hangLift += (liftTo - leg.hangLift) * (liftTo > leg.hangLift ? (double)0.5F : (double)0.25F);
                        if (be.airTicks <= 0 && !(vy > (double)1.0F)) {
                           TerrainProbe.Ground g = groundWalking
                              ? aerowalker.legs.GroundProbe.plannedContact(be,sub,leg,rest,originalGround?Math.min(Math.max(.5,hipW.y-rest.y),groundStepLimit(leg)):Math.max(.5,hipW.y-rest.y),Math.max(.5,fallSpeed*.10))
                              : TerrainProbe.down(level,new Vec3(rest.x,hipW.y,rest.z),Math.max(.5,hipW.y-rest.y)+Math.max(.3,fallSpeed*.1),sub);
                           if (leg.footingCooldown > 0) {
                              --leg.footingCooldown;
                           }

                           if (groundWalking && g != null && TerrainProbe.standable(g)
                                 && reachable(leg,pose,core,g.point()) && !tooCloseToOtherFeet(legs,leg,g.point())
                                 && (!originalGround || acceptableGround(be,leg,g,rest.y))) {
                              if(leg.groundSeek && leg.anchor.distanceToSqr(g.point())<.09 && leg.actualFoot!=null && leg.actualFoot.distanceToSqr(leg.anchor)<1) continue;
                              leg.anchor = g.point();
                              leg.groundSeek = true;
                              continue;
                           }
                           leg.groundSeek = false;
                           if(originalGround){leg.anchor=rest;continue;}
                           label1177: {
                              boolean mayPlant = leg.footingCooldown == 0 || fallSpeed > (double)2.0F;
                              if (mayPlant && g != null && TerrainProbe.standable(g) && (!groundWalking || leg.actualFoot == null || fallSpeed > 2 && Math.hypot(leg.actualFoot.x-g.point().x,leg.actualFoot.z-g.point().z) < .35)) {
                                 if (leg.reachForGround && !groundWalking) {
                                    break label1177;
                                 }

                                 double var241 = rest.y + leg.hangLift - 0.15;
                                 if (g.point().y >= var241 - fallSpeed * 0.05 && hipW.distanceTo(g.point()) <= leg.comfortReach(core) + Math.min((double)0.5F, fallSpeed * 0.05)) {
                                    break label1177;
                                 }
                              }

                              leg.anchor = rest;
                              continue;
                           }

                           leg.anchor = g.point();
                           leg.friction = g.friction();
                           leg.grounded = true;
                           changed = true;
                           footfall(be, level, g, 1.0F + (float)Math.min((double)1.0F, fallSpeed / (double)8.0F), leg);
                        } else {
                           double var10004 = (double)time;
                           Objects.requireNonNull(pose);
                           leg.anchor = pose.transformPosition(leg.airFootLocal(core, var10004, pose::transformPositionInverse));
                        }
                     }
                  }
               }

               if (be.parked != be.spreadForParked) {
                  be.spreadForParked = be.parked;

                  for(LegRuntime leg : legs) {
                     leg.spread = be.parked && legs.size()>=3 && be.terrainNormal.y>.985 ? parkSpread(legs, leg, core) : Vec3.ZERO;
                     leg.settled = false;
                  }

                  changed = true;
               }

               Vec3 capture = shove.scale(0.45 * Math.min((double)1.0F, urgency * (double)2.0F));

               record Need(LegRuntime leg, double need, Vec3 target, Vec3 hip) {
               }

               List<Need> needs = new ArrayList<>();
               double lag = (double)0.0F;

               for(LegRuntime leg : legs) {
                  if (leg.state == LegRuntime.State.STANCE && !leg.heldElsewhere()) {
                     LegGait gait = leg.gait();
                     Vec3 hip = pose.transformPosition(leg.hipLocal(core));
                     Vec3 neutral = pose.transformPosition(leg.neutralLocal(core));
                     if(groundWalking) {

                        Vec3 localNeutral=leg.neutralLocal(core).subtract(Vec3.atCenterOf(core));
                        Vector3d flat=new Quaterniond().rotationY(be.desiredYaw).transform(new Vector3d(localNeutral.x,localNeutral.y,localNeutral.z));
                        Vec3 centre=pose.transformPosition(Vec3.atCenterOf(core));
                        neutral=new Vec3(centre.x+flat.x,neutral.y,centre.z+flat.z);
                     }
                     Vec3 r = neutral.subtract(com);
                     Vec3 travel = commandVel.add(be.yawRate * r.z, (double)0.0F, -be.yawRate * r.x);
                     double half = Math.min(travel.length() * (double)0.5F, leg.maxHalfStride());
                     Vec3 lead = travel.lengthSqr() > 1.0E-9 ? travel.normalize().scale(half) : Vec3.ZERO;
                     Vec3 target = neutral.add(lead.x + capture.x, (double)0.0F, lead.z + capture.z);
                     double dist = Math.hypot(leg.anchor.x - target.x, leg.anchor.z - target.z);
                     double trigger = originalGround ? Math.max(gait.stride()*.7,1.5*half) : Math.max(.20, Math.min(gait.stride() * .70, Math.max(leg.maxHalfStride()*.85,1.5*half)));
                     double need = dist / Math.max(0.2, trigger) * ((double)1.0F + 1.2 * urgency);
                     if (leg.jumpReleased || StridePolicy.retainPlanted(groundWalking,idle,leg.grounded,be.parked) ) {
                        leg.blockedTicks = 0;
                        continue;
                     }
                     double[] local = legFrame(leg, pose, core, leg.anchor);
                     if (gait.planar() && !groundWalking) {
                        need = Math.max(need, Math.abs(local[2] - leg.planeOffset()) / 0.54);
                     }

                     if (!leg.grounded) {
                        need = Math.max(need, (double)3.0F);
                     } else {
                        double var242;
                        label1146: {
                           label1145: {
                              if (be.upright()) {
                                 if (leg.blockedTicks <= 1) {
                                    break label1145;
                                 }
                              } else if (!be.climbing || leg.blockedTicks <= 4) {
                                 break label1145;
                              }

                              if (trailing(leg, hip, commandVel)) {
                                 var242 = Math.min(need, (double)1.0F);
                                 break label1146;
                              }
                           }

                           var242 = need;
                        }

                        lag = Math.max(lag, var242);
                     }

                     boolean reachable = leg.built.dynamicFoot() ? reachable(leg,pose,core,leg.anchor) : leg.reachableLocal(local, core, .6);
                     double drift = leg.actualFoot == null ? 0 : Math.hypot(leg.actualFoot.x-leg.anchor.x,leg.actualFoot.z-leg.anchor.z);
                     if (!reachable || be.upright() && !be.climbing && !idle && StridePolicy.recoveryDue(leg.blockedTicks,drift,reachable)) {
                        need = Math.max(need, 2.5);
                     }

                     if (!originalGround && be.upright() && !be.climbing && leg.grounded && !idle && travel.horizontalDistance() > .05) {
                        Vec3 offset = hip.subtract(leg.anchor);
                        double budget = StridePolicy.travelBudget(offset.x, offset.y, offset.z, travel.x, travel.z, leg.built.chain.motionReach() * .97);
                        if (budget < Math.max(.3, travel.horizontalDistance() * .48)) need = Math.max(need, 2.6);
                     }

                     double swivel = leg.built.chain.swivelUse(leg.built.angles);
                     if (swivel > (double)0.75F && (!groundWalking || Math.abs(be.yawRate)>.05)) {
                        need = Math.max(need, (double)1.0F + (double)2.0F * (swivel - (double)0.75F));
                     }

                     if (idle && be.idleTicks > 15 && !leg.settled && dist > 0.6) {
                        need = Math.max(need, 1.05);
                     }

                     if (!groundWalking && (time + (long)leg.order * 3L + (long)(leg.side > 0 ? 1 : 0)) % 8L == 0L && LegCollision.hitsBlocks(level, LegCollision.joints(leg, pose, core, leg.anchor))) {
                        need = Math.max(need, 1.6);
                     }

                     int rest = urgency > 0.3 ? 2 : (idle ? 40 : (int)Math.max(2L, Math.round((double)6.0F / Math.max((double)1.0F, gearMul) / ((double)1.0F + (double)2.0F * Math.min((double)1.0F, Math.abs(be.yawRate))))));
                     if (need < (double)2.5F && time - leg.landedAt < (long)rest) {
                        need = Math.min(need, 0.99);
                     }

                     if (need >= (double)1.0F) {
                        needs.add(new Need(leg, need, target, hip));
                     }
                  }
               }

               double aheadY = (double)0.0F;
               int aheadCount = 0;
               List<Double> fallRates = new ArrayList<>();

               for(LegRuntime leg : legs) {
                  if (leg.state == LegRuntime.State.SWING) {
                     lag = Math.max(lag,1.0);
                     aheadY += leg.swingTo.y; ++aheadCount;
                     fallRates.add((leg.swingTo.y-leg.swingFrom.y)/Math.max(.05,leg.swingTicks*.05));
                  }
               }

               double fall = (double)0.0F;
               if (be.upright() && fallRates.size() >= Math.max(2, legs.size() / 2)) {
                  fallRates.sort((Comparator)null);
                  fall = Math.max(-1.2 * commandVel.length(), Math.min((double)0.0F, (Double)fallRates.get((fallRates.size() - 1) / 2)));
               }

               be.groundFallRate += ((idle && groundWalking ? 0 : fall) - be.groundFallRate) * .25;
               be.gaitLag = lag;

               needs.sort(Comparator.comparingDouble((xx) -> -(xx.need + (be.upright() && !be.climbing && !idle ? Math.min(.35, Math.max(0,time-xx.leg.landedAt)*.008) : 0))));
               if(n==2&&groundWalking)needs.sort(Comparator.comparingLong((Need x)->x.leg.landedAt));
               boolean bound = gallop && n == 4 && !selectedGait.equals("crawl") && !selectedGait.equals("wave") && !selectedGait.equals("trot");
               int maxSwing = bound ? 2 : (n <= 3 ? 1 : (n == 4 ? (originalGround || be.gear >= 2 ? 2 : 1) : n / 2));
               double minMargin = !be.selfBalancing() && !gallop && !(gearMul >= (double)2.0F) ? (n >= 6 ? 0.05 : -0.35) : (double)-1.0F;
               if (urgency > (double)0.5F) {
                  if (n >= 4) {
                     maxSwing = Math.max(maxSwing, n / 2);
                  }

                  minMargin = (double)-1.0F;
               }

               maxSwing = aerowalker.legs.GaitPattern.maxSwing(selectedGait, n, maxSwing);
               if(gyroGround&&PlatformSupport.overloaded(be))maxSwing=Math.max(1,Math.min(maxSwing,Math.max(1,n/3)));
               int swinging = 0;

               for(LegRuntime leg : legs) {
                  if (leg.state == LegRuntime.State.SWING) {
                     ++swinging;
                  }
               }

               Vec3 straight = commandVel.horizontalDistance() > 0.05 && Math.abs(be.yawRate) < 0.15 ? (new Vec3(commandVel.x, (double)0.0F, commandVel.z)).normalize() : null;
               TRAVEL.set(straight);
               boolean unsupportedFall=!originalGround && groundWalking && vy<(originalGround?-.20:-1.25) && legs.stream().noneMatch(l->l.grounded)
                  && legs.stream().noneMatch(l->{
                     if(l.actualFoot==null)return false;
                     var contact=aerowalker.legs.GroundProbe.contact(be,sub,l,l.actualFoot,.20,.45);
                     return contact!=null && (!originalGround || l.actualFoot.y-contact.point().y<=.025 && l.actualFoot.y-contact.point().y>=-.12);
                  });
               if(unsupportedFall){
                  for(LegRuntime l:legs){l.grounded=false;l.groundSeek=false;l.reachForGround=false;l.state=LegRuntime.State.STANCE;l.takeoff=null;l.hangLift=0;}
               }
               boolean airborne = be.airTicks > 0 || unsupportedFall || legs.stream().noneMatch((l) -> l.grounded) && vy > (double)0.5F;

               for(Need cand : needs) {
                  if (swinging >= maxSwing || airborne) {
                     break;
                  }

                  LegRuntime leg = cand.leg;
                   
                   
                  if(loadStalled&&leg.grounded)continue;
                  if (!neighbourSwinging(legs, leg, bound, selectedGait)) {
                     if (groundWalking && leg.grounded && n>1 && legs.stream().noneMatch(o->o!=leg&&o.grounded&&o.state==LegRuntime.State.STANCE)) {
                        if(swinging==0 && !idle && commandVel.horizontalDistance()>.12 && legs.stream().anyMatch(o->o!=leg&&o.blockedTicks>=3)) {
                           Vec3 dir=new Vec3(commandVel.x,0,commandVel.z).normalize();
                           Vec3 next=leg.anchor.add(dir.scale(Math.max(.75,leg.maxHalfStride())));
                           if(level.isLoaded(BlockPos.containing(WalkerFrame.toWorld(next)))) {
                              var bed=aerowalker.legs.GroundProbe.down(be,sub,next,.65,leg.built.chain.reach()+1);
                              double drop=bed==null?Double.POSITIVE_INFINITY:leg.anchor.y-bed.point().y;
                              if(drop>Math.max(1,StridePolicy.downhillAllowance(leg.gait().standHeight(),drop)) &&
                                    (!originalGround || edgeClear(be,sub,leg.anchor,next)) &&
                                    !aerowalker.legs.GroundProbe.crossesSolid(be,sub,cand.hip,cand.hip.add(dir),aerowalker.legs.GroundProbe.ownIds(be,sub))) {
                                 releaseEdge(be,level,dir,velocity,minStand);
                                 be.syncToClients();return;
                              }
                           }
                        }
                        continue;
                     }
                     if (!originalGround && groundWalking && leg.grounded && time-leg.landedAt<(bracing?4:2)) continue;
                     if (n >= 2 && urgency <= (double)0.5F && leg.grounded && heldByHand(legs, leg)) {
                        boolean other = false;

                        for(LegRuntime o : legs) {
                           if (o != leg && o.state == LegRuntime.State.STANCE && o.grounded && o.manualFoot == null) {
                              other = true;
                           }
                        }

                        if (!other) {
                           continue;
                        }
                     }

                     if (n >= 3 && cand.need < (double)2.0F) {
                        List<double[]> rest = new ArrayList<>();

                        for(LegRuntime o : legs) {
                           if (o != leg && o.state == LegRuntime.State.STANCE && o.grounded) {
                              rest.add(new double[]{o.anchor.x, o.anchor.z});
                           }
                        }

                        if ((!groundWalking || rest.size()>=3) && SupportPolygon.margin(rest, com.x, com.z) < minMargin) {
                           continue;
                        }
                     }

                     LegGait gait = leg.gait();
                     double footSpeed = Math.max((double)3.0F, gait.speed() * (double)2.5F) * Math.pow(gearMul, 0.85) * (gallop ? 1.3 : (double)1.0F) * ((double)1.0F + (double)1.5F * urgency) * ((double)1.0F + clamp(Math.abs(be.yawRate) * leg.hipLocal(core).subtract(Vec3.atCenterOf(core)).horizontalDistance() / (double)2.5F, (double)0.0F, (double)2.0F));
                     if(gyroBudget!=null)footSpeed*=Math.max(.55,gyroWalk)*weightPace;
                     if(originalGround&&!idle&&urgency<.75)footSpeed*=be.terrainWalkPace;
                     Vec3 from = groundWalking && leg.grounded ? leg.anchor : be.upright() && !be.climbing && leg.actualFoot != null ? leg.actualFoot : leg.grounded ? leg.anchor : leg.footWorld((double)time);
                     double bodySpeed = Math.max(Math.hypot(velocity.x, velocity.z), commandVel.length() * gaitScale);
                     double stride = from.distanceTo(cand.target);
                     double paced = !idle && !(bodySpeed < 0.3) && !(urgency > (double)0.5F) ? clamp(0.35 * stride / bodySpeed, 0.15, 0.4 * LegRuntime.sizeScale(leg.built.chain.reach())) : (double)0.0F;
                     double swingTime = Math.max(Math.max(0.15, stride / footSpeed), paced);
                     Vec3 bodyShift = (new Vec3(velocity.x, 0, velocity.z)).scale(swingTime);
                     if (groundWalking && bodyShift.horizontalDistance()>leg.maxHalfStride()) bodyShift=bodyShift.normalize().scale(leg.maxHalfStride());
                     Vec3 aim = cand.target.add(bodyShift);
                     TerrainProbe.Ground hold = findFoothold(be, level, sub, pose, core, legs, leg, cand.hip, aim, bodyShift, groundWalking, groundWalking && !idle);
                     Vec3 neutral = pose.transformPosition(leg.neutralLocal(core));

                     if(hold==null){
                        for(double fraction:originalGround?new double[]{.75,.5,.25,0}:new double[]{.5}){
                           Vec3 shorter=neutral.lerp(aim,fraction);
                           hold=findFoothold(be,level,sub,pose,core,legs,leg,cand.hip,shorter,bodyShift.scale(fraction),groundWalking,groundWalking&&!idle);
                           if(hold!=null)break;
                        }
                     }

                     if (hold==null && groundWalking && !idle && leg.grounded && leg.blockedTicks>=2 && swinging==0) {
                        if(level.isLoaded(BlockPos.containing(WalkerFrame.toWorld(aim)))) {
                           TerrainProbe.Ground below=aerowalker.legs.GroundProbe.down(be,sub,new Vec3(aim.x,from.y,aim.z),.5,leg.built.chain.reach()+1);
                           double drop=below==null?Double.POSITIVE_INFINITY:from.y-below.point().y;
                           if(drop>Math.max(1,StridePolicy.downhillAllowance(gait.standHeight(),drop))
                                 && (!originalGround || edgeClear(be,sub,from,aim))
                                 && !aerowalker.legs.GroundProbe.crossesSolid(be,sub,cand.hip,cand.hip.add(commandVel.normalize().scale(Math.min(1,leg.maxHalfStride()))),aerowalker.legs.GroundProbe.ownIds(be,sub))) {
                              releaseEdge(be,level,commandVel.normalize(),velocity,minStand);
                              be.syncToClients();return;
                           }
                        }
                     }

                     if (hold != null && groundWalking && !be.parked) {
                        double dx = hold.point().x-from.x, dy = hold.point().y-from.y, dz = hold.point().z-from.z;
                        double minimum = StridePolicy.minimumTravel(gait.stride(),leg.maxHalfStride());
                        if(originalGround)minimum=Math.min(minimum,Math.max(.08,leg.maxHalfStride()*.25));
                        if (leg.grounded && !StridePolicy.walkingProgress(dx,dy,dz,minimum,straight == null ? 0 : straight.x,straight == null ? 0 : straight.z)) hold = null;
                        if (hold != null && leg.failedFoothold != null && !StridePolicy.retryTarget(time,leg.retryFootholdAt,
                              Math.hypot(hold.point().x-leg.failedFoothold.x,hold.point().z-leg.failedFoothold.z),hold.point().y-leg.failedFoothold.y)) hold = null;
                     }
                     if (hold != null && originalGround && clearance(be,level,sub,from,hold.point(),gait)>groundStepLimit(leg)) hold=null;
                     if (hold != null) {
                        double dist = from.distanceTo(hold.point());
                        if (straight != null && leg.grounded && (hold.point().x - from.x) * straight.x + (hold.point().z - from.z) * straight.z < -0.6) {
                           ++be.backSteps;
                        }

                        leg.swingFrom = from;
                        leg.swingTo = hold.point();
                        if(originalGround&&!idle){
                           double rise=hold.point().y-from.y;
                           double stepPace=ProjectedBodyMotion.terrainPace(rise,hold.point().subtract(from).horizontalDistance(),gait.standHeight());
                           if(stepPace<be.terrainWalkPace)footSpeed*=stepPace/Math.max(.52,be.terrainWalkPace);
                           if(stepPace<.98){
                              paced=Math.max(paced,.22+(1-stepPace)*.45);
                               
                              be.terrainWalkPace=Math.min(be.terrainWalkPace,stepPace+.12);
                           }
                        }
                        double swingSecs = Math.max(dist / footSpeed, paced);
                        leg.swingTicks = be.upright() && !be.climbing ? StridePolicy.duration(dist, footSpeed, paced, LegRuntime.sizeScale(leg.built.chain.reach())) : (int)Math.max(urgency > 0.5 ? 2L : 3L, Math.min(Math.round(14 * LegRuntime.sizeScale(leg.built.chain.reach())), Math.round(swingSecs * 20)));
                        double lift = Math.min(0.1 * dist, 0.3 * gait.standHeight());
                        double obstruction=clearance(be, level, sub, from, hold.point(), gait);
                        leg.swingHeight = groundWalking && Math.abs(hold.point().y-from.y)>.25
                           ? Math.max(.20,Math.max(obstruction+.18,Math.min(.45,gait.stepHeight()*.35)))
                           : Math.max(Math.max(gait.stepHeight(), lift) * (1.0 - (be.upright() && !be.climbing ? .15 : .4) * urgency), obstruction + 0.3);
                        if (groundWalking && !leg.grounded && Math.hypot(hold.point().x-from.x,hold.point().z-from.z) < .35 && (!originalGround || Math.abs(hold.point().y-from.y)<.06 && obstruction<.04)) leg.swingHeight = 0;
                        leg.swingStart = time;
                        leg.state = LegRuntime.State.SWING;
                        be.swingTicksTotal += (long)leg.swingTicks;
                        be.swingHeightTotal += leg.swingHeight;
                        if (idle) {
                           leg.settled = true;
                        }

                        leg.blockedTicks = 0;
                        ++be.stepCount;
                        ++swinging;
                        changed = true;
                     } else {
                        ++leg.blockedTicks;
                        ++be.blockedTotal;
                        if (leg.grounded && leg.blockedTicks > 4 && (groundWalking&&!idle&&(!reachable(leg,pose,core,leg.anchor)||trailing(leg,cand.hip,commandVel)) || (!be.upright() || be.climbing) && trailing(leg, cand.hip, commandVel))) {
                           int holding = 0;

                           for(LegRuntime o : legs) {
                              if (o != leg && o.state == LegRuntime.State.STANCE && o.grounded) {
                                 ++holding;
                              }
                           }

                           if (holding >= (groundWalking ? Math.max(1,(n-1)/2) : be.upright() ? 2 : Math.max(2, (n + 1) / 2))) {
                              leg.grounded = false;
                              leg.anchor=leg.actualFoot!=null?leg.actualFoot:pose.transformPosition(leg.neutralLocal(core));
                              leg.groundSeek=false;leg.reachForGround=true;
                              leg.blockedTicks = 0;
                              leg.footingCooldown = 3;
                              ++be.letGo;
                              changed = true;
                           }
                        }
                     }
                  }
               }

               TRAVEL.remove();
               double anchorY = (double)0.0F;
               double hipY = (double)0.0F;
               double stand = (double)0.0F;
               double mu = (double)0.0F;
               int stance = 0;
               List<double[]> feet = new ArrayList<>();
               List<Vec3> planted = new ArrayList<>();
               List<double[]> footprint=new ArrayList<>();
               int supportingFeet=0;double supportingUnits=0;
               boolean platformGround=groundWalking&&!be.flying&&!be.swimming&&!be.folded;
               var ownFootprint=platformGround?aerowalker.legs.GroundProbe.ownIds(be,sub):null;
               int blocked = 0;

               for(LegRuntime leg : legs) {
                  if (leg.blockedTicks > 10) {
                     ++blocked;
                  }

                  if (leg.state == LegRuntime.State.STANCE && leg.grounded) {
                     ++stance;
                     planted.add(leg.anchor);
                     Vec3 hipW = pose.transformPosition(leg.hipLocal(core));
                     anchorY += leg.anchor.y;
                     hipY += hipW.y;
                     stand += leg.gait().standHeight();
                     mu += leg.friction;
                     feet.add(new double[]{leg.anchor.x, leg.anchor.z});
                     if(platformGround){
                        var sole=PlatformSupport.footprint(be,sub,leg,ownFootprint);
                        if(!sole.isEmpty()){footprint.addAll(sole);supportingFeet++;supportingUnits+=leg.loadUnits;}
                        else if(originalGround){
                            
                            
                           supportingFeet++;supportingUnits+=leg.loadUnits;
                           footprint.add(new double[]{leg.anchor.x,leg.anchor.z});
                        }
                     }
                  }
               }

               be.stanceCount = stance;
               be.groundFootprint=List.copyOf(footprint);
               be.groundFootCount=supportingFeet;be.groundLoadUnits=supportingUnits;
               be.unsupportedTicks = stance > 0 ? 0 : be.unsupportedTicks + 1;
               updateParkDrop(be, level, sub, pose, core, minStand, time);
               updateBodyMotion(be, legs, velocity, fwd, minStand, stance > 0 && be.airTicks == 0 && !be.parked, idle, commandVel, weightRatio);
               if (stance == 0) be.stanceCoreHeight=Double.NaN;
               if (stance > 0) {
                  double groundY = anchorY / (double)stance;
                  if (aheadCount > 0) {
                     double ahead = aheadY / (double)aheadCount;
                     double lead = biped && ahead > groundY ? (double)0.75F : (double)0.5F;
                     groundY = be.upright() && !be.climbing && !be.parked
                        ? StridePolicy.predictedGround(groundY,ahead,minStand,true)
                        : Math.max(groundY - .35 * minStand, (1-lead)*groundY+lead*ahead);
                  }

                  double bounce = gallop ? (originalGround?.018:.06) * minStand * Math.sin(be.gallopPhase) : (double)0.0F;
                  be.heightError = groundY + stand / (double)stance + be.heightOffset - be.parkDrop - be.crouch + bounce + be.motionBob - (originalGround?be.motionLanding:0) - hipY / (double)stance;
                  double reachCap = Double.MAX_VALUE;
                  double compressionFloor = Double.NEGATIVE_INFINITY;

                  for(LegRuntime leg : legs) {
                     if (leg.state == LegRuntime.State.STANCE && leg.grounded) {
                        Vec3 hipW = pose.transformPosition(leg.hipLocal(core));
                        double horizontal = Math.hypot(hipW.x - leg.anchor.x, hipW.z - leg.anchor.z);
                        double r = originalGround ? (biped?.99:.95)*leg.built.chain.reach() : leg.built.chain.motionReach();
                        double reserve = !originalGround && groundWalking && !be.parked && !be.jumpCharging
                           ? Math.min(.30*r, Math.max(.12, .55*leg.gait().stride())) : 0;
                        if (be.upright() && !be.climbing && !be.parked) {
                           double desired = groundWalking ? StridePolicy.walkingHeight(r,horizontal,leg.gait().standHeight()+be.heightOffset,leg.gait().stride()) : leg.gait().standHeight()+be.heightOffset;
                           double floor = leg.anchor.y + desired - be.crouch - StridePolicy.compressionAllowance(leg.gait().standHeight()) - Math.max(0,-be.motionBob) - (originalGround?be.motionLanding:0) - hipW.y;
                           compressionFloor = Math.max(compressionFloor,floor);
                        }
                        double highest = leg.anchor.y + (groundWalking && !originalGround
                           ? StridePolicy.extensionHeight(r,horizontal,reserve)
                           : Math.sqrt(Math.max(0,r*r-horizontal*horizontal)));

                        if (groundWalking && leg.hasFixedOffsets() && !reachable(leg,pose,core,leg.anchor)) {
                           double room = Math.min(.5*r, Math.max(.25,leg.gait().standHeight()*.35));
                           for (double fraction : new double[]{.125,.25,.5,.75,1}) {
                              double lower=room*fraction;
                              if (reachable(leg,pose,core,leg.anchor.add(0,lower,0))) {
                                 highest=Math.min(highest,hipW.y-lower);
                                 break;
                              }
                           }
                        }
                        double cap=highest-hipW.y;
                        reachCap = Math.min(reachCap, cap);
                     }
                  }

                  boolean steppingDown = false;
                  if (groundWalking && !idle && !be.parked && !be.jumpCharging) {
                     double descent = 0, descentRoom = 0;
                     for (LegRuntime leg : legs) {
                        if (leg.state != LegRuntime.State.SWING || leg.heldElsewhere()) continue;
                        double drop = leg.swingFrom.y-leg.swingTo.y;
                        if (drop < .25) continue;
                        double allowance = StridePolicy.downhillAllowance(leg.gait().standHeight(),drop);
                        steppingDown = true;
                        descentRoom = Math.max(descentRoom,allowance);
                        if (reachable(leg,pose,core,leg.swingTo)) continue;
                        for (double fraction : new double[]{.25,.5,.75,1}) {
                           double shift = allowance*fraction;
                           if (shift > 0 && reachable(leg,pose,core,leg.swingTo.add(0,shift,0))) {
                              descent = Math.max(descent,shift);
                              break;
                           }
                        }
                     }
                     if (steppingDown) {
                        compressionFloor -= descentRoom;
                        if(originalGround) descent=Math.max(descent,Math.min(.45,descentRoom*.25));
                        be.heightError = Math.min(be.heightError,-descent);
                     }
                  }
                  be.heightError = originalGround ? Math.min(be.heightError,reachCap) : groundWalking && !be.parked && !be.jumpCharging
                     ? StridePolicy.reachableHeight(be.heightError,reachCap,compressionFloor)
                     : StridePolicy.supportedHeight(be.heightError, reachCap, compressionFloor);
                  Vec3 way = commandVel.lengthSqr() > 1.0E-4 ? commandVel.normalize().scale((double)1.5F + (double)0.5F * commandVel.length()) : Vec3.ZERO;
                  boolean adjustingHeight=(keys & (KEY_UP|KEY_DOWN))!=0;
                  double[] raise = hullClearanceRaise(be, level, sub, pose, steppingDown||adjustingHeight?Vec3.ZERO:way);
                  boolean downhill = way != Vec3.ZERO && be.terrainNormal.x * way.x + be.terrainNormal.z * way.z > 0.05 * way.length();
                  double behind = downhill || steppingDown || adjustingHeight ? Double.NEGATIVE_INFINITY : Math.min(raise[1], reachCap);
                  if (!be.parked) {
                     be.heightError = Math.max(be.heightError, Math.max(Math.min(raise[0], reachCap + (groundWalking ? 0 : .5)), behind));
                  }

                  if (groundWalking && !be.parked && !be.jumpCharging && be.airTicks==0) {
                     double coreY=pose.transformPosition(Vec3.atCenterOf(core)).y;
                     double target=coreY+be.heightError;

                     if (Double.isFinite(be.stanceCoreHeight) && be.stanceHeightTick==time-1 && !adjustingHeight && (!originalGround||be.motionLanding<.02)) {
                        double downRate=Math.max(.8,Math.min(3.0,.35*minStand));
                        target=Math.max(target,be.stanceCoreHeight-downRate*.05);
                     }
                     be.stanceCoreHeight=target;
                     be.stanceHeightTick=time;
                     be.heightError=target-coreY;
                  } else be.stanceCoreHeight=Double.NaN;
                  be.friction = mu / (double)stance;
               }

               double margin = SupportPolygon.margin(feet, com.x, com.z);
               be.comSupported = platformGround ? SupportPolygon.margin(footprint,com.x,com.z)>=-0.025 : n < 3 || margin > -0.05;
               int hanging = 0;

               for(LegRuntime leg : legs) {
                  leg.hangTicks = leg.state == LegRuntime.State.STANCE && !leg.grounded ? leg.hangTicks + 1 : 0;
                  if (leg.hangTicks > 15) {
                     ++hanging;
                  }
               }

               be.supportScale = !be.selfBalancing() && (stance < Math.max(2, (n + 1) / 2) || hanging != 0) ? Math.max(0.15, Math.min((double)1.0F, (double)1.0F + (margin + 0.8) / 0.8)) : (double)1.0F;
               be.supportPoint = feet.isEmpty() ? null : centroid(planted);
               if(groundWalking&&stance>0&&n<=2)be.supportScale=1;
               be.tippingOver = false;
               if (!groundWalking && biped && stance == 1 && hanging >= 1 && !planted.isEmpty() && be.airTicks == 0 && !heldByHand(legs, (LegRuntime)null)) {
                  Vec3 f = (Vec3)planted.get(0);
                  double out = Math.hypot(com.x - f.x, com.z - f.z);
                  if (out > 0.6) {
                     be.supportScale = Math.max(0.15, (double)1.0F - (out - 0.6) / 1.2);
                     be.comSupported = false;
                     be.tippingOver = true;
                  }
               }

               Vec3 sag = sagTowardsHangingLegs(legs, pose, core);
               if (be.upright() && !be.climbing && aerowalker.legs.LegSettings.suspension(be).contactDrive()) sag = sag.scale(.25);
               updateTerrainNormal(be, planted, sag, fwd);
               double speedScale = gaitScale;
               if(!originalGround&&groundWalking&&!idle&&stance>0){
                  double phaseWeight=0;int movingLegs=0;
                  for(LegRuntime leg:legs)if(leg.state==LegRuntime.State.SWING){
                     double phase=clamp((time-leg.swingStart)/(double)Math.max(1,leg.swingTicks),0,1);
                     phaseWeight+=Math.sin(Math.PI*phase);movingLegs++;
                  }
                  if(movingLegs>0)speedScale*=.90+.18*phaseWeight/movingLegs;
               }
               if (blocked > 0 && !groundWalking) {
                  speedScale = gaitScale * 0.3;
               }

               if (stance < Math.max(1, n / 2)) {
                  speedScale *= (double)0.5F;
               }

               if (!originalGround && groundWalking && !be.parked && commandVel.horizontalDistance() > .05) {
                  double requested = commandVel.horizontalDistance();
                  double limitScale = 1;
                  for (LegRuntime leg : legs) {
                     if (!leg.grounded || leg.state != LegRuntime.State.STANCE || leg.heldElsewhere()) continue;
                     Vec3 hip = pose.transformPosition(leg.hipLocal(core));
                     Vec3 r = hip.subtract(leg.anchor);
                     double budget = StridePolicy.travelBudget(r.x,r.y,r.z,commandVel.x,commandVel.z,leg.built.chain.motionReach()*.99);
                     limitScale = Math.min(limitScale, Math.max(0,budget/.10)/requested);
                  }
                  double prior = Math.max(0,(be.targetVelocity.x*commandVel.x+be.targetVelocity.z*commandVel.z)/(requested*requested));
                  speedScale = StridePolicy.resumeSpeed(prior,speedScale,limitScale);
               }
               if(FootContactDrive.standaloneGround(be)&&commandVel.horizontalDistance()>.05){
                  if(WalkersConfig.ignoreNaturalLeaves()&&legs.stream().anyMatch(l->l.blockedTicks>=3)&&legs.stream().noneMatch(l->l.state==LegRuntime.State.SWING))speedScale=0;
               }
               be.targetVelocity.set(commandVel.x * speedScale, (double)0.0F, commandVel.z * speedScale);

               if (changed || time % (long)(!(Math.abs(be.throttle) > 0.01) && !(Math.abs(be.strafe) > 0.01) && be.yawRate == (double)0.0F ? 40 : 10) == 0L) {
                  be.syncToClients();
               }

            }
         }
      }

      } finally {aerowalker.linkage.GroundConvoyDrive.limitTarget(be);aerowalker.legs.LegSettings.leave();}
   }

   static void updateTerrainNormal(WalkerCoreBlockEntity be, List<Vec3> planted, Vec3 sag, Vec3 fwd) {
      Vector3d target = new Vector3d((double)0.0F, (double)1.0F, (double)0.0F);
      if (planted.size() >= 3) {
         double cx = (double)0.0F;
         double cy = (double)0.0F;
         double cz = (double)0.0F;

         for(Vec3 p : planted) {
            cx += p.x;
            cy += p.y;
            cz += p.z;
         }

         cx /= (double)planted.size();
         cy /= (double)planted.size();
         cz /= (double)planted.size();
         double ridge = (double)0.5F;
         double sxx = (double)0.5F;
         double szz = (double)0.5F;
         double sxz = (double)0.0F;
         double sxy = (double)0.0F;
         double szy = (double)0.0F;

         for(Vec3 p : planted) {
            double x = p.x - cx;
            double y = p.y - cy;
            double z = p.z - cz;
            sxx += x * x;
            szz += z * z;
            sxz += x * z;
            sxy += x * y;
            szy += z * y;
         }

         double det = sxx * szz - sxz * sxz;
         if (det > 1.0E-9) {
            double a = (sxy * szz - szy * sxz) / det;
            double b = (szy * sxx - sxy * sxz) / det;
            target.set(-a * 0.9, (double)1.0F, -b * 0.9).normalize();
            double maxSin = Math.sin(MAX_TILT);
            double horizontal = Math.hypot(target.x, target.z);
            if (horizontal > maxSin) {
               double k = maxSin / horizontal;
               target.set(target.x * k, Math.cos(MAX_TILT), target.z * k);
            }
         }
      } else if (planted.size() > 0) {
         if (!be.upright() || be.climbing || be.swimming || be.flying) return;
         if (planted.size() == 2) {
            Vec3 delta = planted.get(1).subtract(planted.get(0));
            double horizontal2 = delta.x*delta.x + delta.z*delta.z;
            if (horizontal2 > .25) {
               double slope = clamp(.9 * delta.y / horizontal2, -1, 1);
               target.set(-delta.x*slope, 1, -delta.z*slope).normalize();
               double tilt = Math.hypot(target.x,target.z);
               if (tilt > Math.sin(MAX_TILT)) target.set(target.x*Math.sin(MAX_TILT)/tilt,Math.cos(MAX_TILT),target.z*Math.sin(MAX_TILT)/tilt);
            }
         } else {

            target.set(be.terrainNormal);
         }
      }

      if (sag != Vec3.ZERO && (!be.upright() || be.climbing)) {
         target.add(sag.x, (double)0.0F, sag.z).normalize();
      }

      if(be.upright()&&!be.climbing && be.walking().stream().anyMatch(l->l.grounded&&l.gait().planar())){
         double along=target.x*fwd.x+target.z*fwd.z;
         target.set(along*fwd.x,target.y,along*fwd.z).normalize();
      }
      if(be.upright()&&!be.climbing&&!be.flying&&!be.swimming){target.lerp(new Vector3d(0,1,0),be.parked?.85:.55).normalize();}
      be.terrainNormal.lerp(target, 0.12).normalize();

   }

   static Vec3 sagTowardsHangingLegs(List<LegRuntime> legs, Pose3dc pose, BlockPos core) {
      double ax = (double)0.0F;
      double az = (double)0.0F;
      double sx = (double)0.0F;
      double sz = (double)0.0F;
      int all = 0;
      int standing = 0;
      int hanging = 0;

      for(LegRuntime leg : legs) {
         if (leg.state == LegRuntime.State.STANCE && !leg.heldElsewhere()) {
            Vec3 hip = pose.transformPosition(leg.hipLocal(core));
            ax += hip.x;
            az += hip.z;
            ++all;
            if (leg.grounded) {
               sx += hip.x;
               sz += hip.z;
               ++standing;
            } else {
               ++hanging;
            }
         }
      }

      if (hanging != 0 && standing != 0) {
         double dx = ax / (double)all - sx / (double)standing;
         double dz = az / (double)all - sz / (double)standing;
         double len = Math.hypot(dx, dz);
         if (len < 0.001) {
            return Vec3.ZERO;
         } else {
            double lean = MAX_SAG * Math.min((double)1.0F, (double)2.0F * (double)hanging / (double)legs.size());
            double k = Math.tan(lean) / len;
            return new Vec3(dx * k, (double)0.0F, dz * k);
         }
      } else {
         return Vec3.ZERO;
      }
   }

   private static Vec3 assemblyComOffset(WalkerCoreBlockEntity be,ServerSubLevel hull){
      var m=hull.getMassTracker(); if(m==null||m.isInvalid()||m.getCenterOfMass()==null||m.getMass()<=0)return Vec3.ZERO;
      var hc=m.getCenterOfMass(); Vec3 base=hull.logicalPose().transformPosition(new Vec3(hc.x(),hc.y(),hc.z()));
      var container=dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(hull.getLevel());if(container==null)return Vec3.ZERO;
      double total=m.getMass();Vec3 sum=Vec3.ZERO;var seen=new java.util.HashSet<java.util.UUID>();seen.add(hull.getUniqueId());
      for(var leg:be.legs)if(!leg.damaged)for(var id:leg.built.segments)if(seen.add(id)&&container.getSubLevel(id) instanceof ServerSubLevel part&&!part.isRemoved()){
         var pm=part.getMassTracker();if(pm==null||pm.isInvalid()||pm.getCenterOfMass()==null||!Double.isFinite(pm.getMass())||pm.getMass()<=0)continue;
         var pc=pm.getCenterOfMass();sum=sum.add(part.logicalPose().transformPosition(new Vec3(pc.x(),pc.y(),pc.z())).subtract(base).scale(pm.getMass()));total+=pm.getMass();
      }
      return total>0?WalkerFrame.intoFrame(be.toSurface,be.frameScale,sum.scale(1/total)):Vec3.ZERO;
   }
   private static @Nullable Vec3 centroid(List<Vec3> points) {
      if (points.isEmpty()) {
         return null;
      } else {
         double x = (double)0.0F;
         double y = (double)0.0F;
         double z = (double)0.0F;

         for(Vec3 p : points) {
            x += p.x;
            y += p.y;
            z += p.z;
         }

         return new Vec3(x / (double)points.size(), y / (double)points.size(), z / (double)points.size());
      }
   }

   static void footfall(WalkerCoreBlockEntity be, Level level, TerrainProbe.Ground g0, float weight, LegRuntime leg) {
      if(g0==null || level.getGameTime()-leg.lastFootSound<4 && leg.lastFootSound>=0)return;
      leg.lastFootSound=level.getGameTime();
      TerrainProbe.Ground g = new TerrainProbe.Ground(WalkerFrame.toWorld(g0.point()), WalkerFrame.toWorldDirection(g0.normal()), g0.state(), g0.friction());
      Vec3 p = g.point();
      double mass=Double.isFinite(be.totalMass)?Math.max(1,be.totalMass):64;
      double load=mass/Math.max(1,be.walking().size());
      double heavy=clamp(Math.log1p(load/24)/Math.log(8),0,1);
      double span=leg.built.dynamicFoot()?leg.built.soleSamples.stream().mapToDouble(v->Math.hypot(v.x,v.z)).max().orElse(0):0;
      float volume=(float)Math.min(3.5,(.55+1.35*heavy+.12*Math.min(5,span))*weight);
      float pitch=(float)(1-.43*heavy-.03*Math.min(5,span)+.07*level.random.nextFloat());
      level.playSound((Player)null,p.x,p.y,p.z,g.state().getSoundType().getStepSound(),SoundSource.BLOCKS,volume,pitch);
      if(heavy>.45){
         float impact=(float)(volume*heavy*.55);
         float tone=Math.max(.5f,pitch-.12f);
         level.playSound((Player)null,p.x,p.y,p.z,net.minecraft.sounds.SoundEvents.NETHERITE_BLOCK_STEP,SoundSource.BLOCKS,impact,tone);
         if(span>=1.5&&level instanceof ServerLevel server&&!leg.built.segments.isEmpty()){
            var container=SubLevelContainer.getContainer(server);
            if(container!=null&&container.getSubLevel(leg.built.segments.getLast()) instanceof ServerSubLevel foot){
               var samples=leg.built.soleSamples;
               for(int sign:new int[]{-1,1}){
                  var edge=samples.stream().max(java.util.Comparator.comparingDouble(v->sign*v.x)).orElse(Vec3.ZERO);
                  var point=foot.logicalPose().transformPosition(leg.built.footPlot.add(edge));
                  if(point.distanceTo(p)>1)level.playSound((Player)null,point.x,point.y,point.z,net.minecraft.sounds.SoundEvents.NETHERITE_BLOCK_STEP,SoundSource.BLOCKS,impact*.45f,tone);
               }
            }
         }
      }
   }

   private static boolean neighbourSwinging(List<LegRuntime> legs, LegRuntime leg, boolean gallop, String style) {
      for(LegRuntime o : legs) {
         if (o != leg && o.state == LegRuntime.State.SWING) {
            if (style.equals("crawl") || style.equals("wave") || style.equals("trot") || style.equals("gallop")) {
               if (!aerowalker.legs.GaitPattern.compatible(style, o.order, o.side, leg.order, leg.side, legs.size())) return true;
               continue;
            }
            boolean sameSideAdjacent = o.side == leg.side && Math.abs(o.order - leg.order) == 1;
            boolean opposite = !gallop && o.side != leg.side && o.order == leg.order;
            if (sameSideAdjacent || opposite || legs.size() <= 3) {
               return true;
            }
         }
      }

      return false;
   }

   static double[] legFrame(LegRuntime leg, Pose3dc pose, BlockPos core, Vec3 footWorld) {
      Vec3 d = pose.transformPositionInverse(footWorld).subtract(leg.hipLocal(core));
      double c = Math.cos(leg.baseYaw);
      double s = Math.sin(leg.baseYaw);
      return new double[]{d.x * c - d.z * s, d.y, d.x * s + d.z * c};
   }

   static boolean reachable(LegRuntime leg, Pose3dc pose, BlockPos core, Vec3 footWorld) {
      return leg.built.dynamicFoot()&&!leg.arm ? aerowalker.legs.DynamicFeet.reachable(leg,pose,core,footWorld) : leg.reachableLocal(legFrame(leg, pose, core, footWorld), core);
   }

   private static TerrainProbe.@Nullable Ground findFoothold(WalkerCoreBlockEntity be, Level level, ServerSubLevel sub, Pose3dc pose, BlockPos core, List<LegRuntime> legs, LegRuntime leg, Vec3 hip, Vec3 target, Vec3 bodyShift, boolean groundWalking, boolean fullStep) {
      LegGait gait = leg.gait();
      if (gait.planar()) {
         double[] t = legFrame(leg, pose, core, target.subtract(bodyShift));
         Vec3 side = pose.transformNormal(new Vec3(Math.sin(leg.baseYaw), (double)0.0F, Math.cos(leg.baseYaw)));
         target = target.subtract(side.scale(t[2] - leg.planeOffset()));
      }

      List<double[]> offsets = new ArrayList<>();
      offsets.add(new double[]{(double)0.0F, (double)0.0F});
      if (gait.planar()) {
         Vec3 dir = pose.transformNormal(new Vec3(Math.cos(leg.baseYaw), (double)0.0F, -Math.sin(leg.baseYaw)));
         Vec3 flat = (new Vec3(dir.x, (double)0.0F, dir.z)).normalize();

         for(double k : (FootContactDrive.standaloneGround(be)?new double[]{.15,.3,.55,-.25,.8,-.8,1.4,-1.4,2,-2}:new double[]{.4,-.4,.8,-.8,1.4,-1.4,2,-2})) {
            offsets.add(new double[]{flat.x * k, flat.z * k});
         }
      } else {
         for(double r : (fullStep ? new double[]{0.35, 0.7, 1.05, Math.max(1.4,Math.min(3,leg.maxHalfStride()))} : new double[]{0.35,0.7,1.05})) {
            for(int i = 0; i < 8; ++i) {
               double a = (double)i * Math.PI / 4.0 + r;
               offsets.add(new double[]{Math.cos(a) * r, Math.sin(a) * r});
            }
         }
      }

      Vec3 heading=TRAVEL.get();
      if(FootContactDrive.standaloneGround(be)&&WalkersConfig.ignoreNaturalLeaves()&&fullStep&&!gait.planar()&&heading!=null&&heading.horizontalDistance()>.05){
         Vec3 dir=new Vec3(heading.x,0,heading.z).normalize(),side=new Vec3(-dir.z,0,dir.x);
         for(double d:new double[]{.6,1.2,1.8})for(int sign:new int[]{-1,1}){
            Vec3 offset=side.scale(d*sign).add(dir.scale(.35));offsets.add(new double[]{offset.x,offset.z});
         }
      }
      if(FootContactDrive.standaloneGround(be)&&groundWalking&&fullStep&&heading!=null&&heading.horizontalDistance()>.05&&!gait.planar()){
         Vec3 forward=new Vec3(heading.x,0,heading.z).normalize();
         for(double d:new double[]{.18,.36,.6,1.0})offsets.add(new double[]{forward.x*d,forward.z*d});
      }
      if(!FootContactDrive.standaloneGround(be)&&groundWalking&&fullStep&&heading!=null&&heading.horizontalDistance()>.05){
         Vec3 forward=new Vec3(heading.x,0,heading.z).normalize();
         for(double d:new double[]{.5,1,1.5,2,3}){
            if(d<=leg.maxHalfStride()+.5) offsets.add(new double[]{forward.x*d,forward.z*d});
         }
      }
      double neutralY = hip.y - gait.standHeight();
      double depth = Math.max(gait.standHeight() + gait.stepHeight() * (double)2.0F + (double)1.5F, leg.built.chain.reach() + (double)0.5F);
      double maxHorizontal = leg.built.chain.motionReach() * 1.05;
      boolean standalone=FootContactDrive.standaloneGround(be);
      double climb = climbHeight(leg);
      double supportY=leg.grounded?leg.anchor.y:neutralY;
      if(standalone && leg.actualFoot!=null&&!leg.grounded) supportY=Math.min(leg.actualFoot.y,neutralY);
      double stepLimit=groundStepLimit(leg);
      if(standalone&&leg.actualFoot!=null){
         double water=WalkerSwim.surface(level,leg.actualFoot.add(0,.15,0));
         if(Double.isFinite(water))supportY=Math.max(supportY,Math.min(neutralY,water-.35));
      }
      TerrainProbe.Ground best = null;
      double bestScore = Double.NEGATIVE_INFINITY;

      for(double[] o : offsets) {
         double cx = target.x + o[0];
         double cz = target.z + o[1];
         if (Math.hypot(cx - hip.x, cz - hip.z) > maxHorizontal) {

         } else if (tooCloseToOtherFeet(legs, leg, new Vec3(cx, (double)0.0F, cz))) {

         } else {
            Vec3 travel = (Vec3)TRAVEL.get();
            if (travel != null && leg.grounded && (cx - leg.anchor.x) * travel.x + (cz - leg.anchor.z) * travel.z < -0.6) {

            } else {
               Vec3 from = new Vec3(cx, hip.y + climb, cz);
               TerrainProbe.Ground g = groundWalking
                  ? aerowalker.legs.GroundProbe.plannedContact(be,sub,leg,new Vec3(cx,standalone?supportY:neutralY,cz),standalone?stepLimit+.36:Math.max(1,hip.y+climb-neutralY),depth)
                  : TerrainProbe.downFromAbove(level, from, depth + climb - 0.3, sub);
               if (g != null && TerrainProbe.standable(g)) {
                  if(standalone && !acceptableGround(be,leg,g,supportY)) continue;
                  if(!standalone&&groundWalking && fullStep && leg.grounded && leg.anchor.y-g.point().y>Math.max(1, .28*gait.standHeight())) continue;
                  if(standalone && leg.actualFoot!=null && clearance(be,level,sub,leg.grounded?leg.anchor:leg.actualFoot,g.point(),gait)>stepLimit) continue;
                  if (fullStep && leg.grounded && !StridePolicy.walkingProgress(g.point().x-leg.anchor.x, g.point().y-leg.anchor.y, g.point().z-leg.anchor.z,
                        standalone?Math.min(StridePolicy.minimumTravel(gait.stride(),leg.maxHalfStride()),Math.max(.08,leg.maxHalfStride()*.25)):StridePolicy.minimumTravel(gait.stride(),leg.maxHalfStride()),travel == null ? 0 : travel.x,travel == null ? 0 : travel.z)) continue;
                  if (groundWalking && leg.failedFoothold != null && !StridePolicy.retryTarget(level.getGameTime(),leg.retryFootholdAt,
                        Math.hypot(g.point().x-leg.failedFoothold.x,g.point().z-leg.failedFoothold.z),g.point().y-leg.failedFoothold.y)) continue;
                  Vec3 atLanding = g.point().subtract(bodyShift);
                  double[] local = legFrame(leg, pose, core, atLanding);
                  double penalty = (double)0.0F;
                  double landingLower=0;
                  Vec3 candidateShift=bodyShift;
                  if(standalone && g.point().y>supportY+.06 && !reachable(leg,pose,core,atLanding)){

                     for(double fraction:new double[]{.5,.25,0}){
                        Vec3 shorterShift=bodyShift.scale(fraction);
                        Vec3 closer=g.point().subtract(shorterShift);
                        if(reachable(leg,pose,core,closer)){atLanding=closer;candidateShift=shorterShift;break;}
                     }
                  }
                  if (!reachable(leg,pose,core,atLanding)) {
                     double sink = groundWalking ? (fullStep && leg.grounded ? Math.max(StridePolicy.downhillAllowance(gait.standHeight(),leg.anchor.y-g.point().y), Math.min(1,.18*gait.standHeight())) : 0) : .35*gait.standHeight();
                     boolean canLower = false;
                     for (double fraction : new double[]{.25,.5,.75,1}) {
                        if (sink > 0 && reachable(leg,pose,core,atLanding.add(0,sink*fraction,0))) { canLower=true; landingLower=sink*fraction; break; }
                     }
                     if ((!groundWalking && g.point().y >= neutralY) || !canLower) {

                        continue;
                     }

                     penalty += (double)0.5F;
                  }

                  if (groundWalking || leg.configuredArm || leg.hasFixedOffsets() || gait.planar() || !(local[0] < 0.3 * gait.reach()) && !(Math.abs(Math.atan2(local[2], local[0])) > Math.toRadians((double)70.0F))) {

                     Vec3 shift=candidateShift.add(0,-landingLower,0);
                     List<Vec3> joints = LegCollision.joints(leg, pose, core, g.point().subtract(shift));
                     joints.replaceAll(point->point.add(shift));
                     if (LegCollision.hitsBlocks(level,joints,FootContactDrive.standaloneGround(be))) {
                        if(!standalone)continue;
                        penalty+=2.5;
                     }

                     double score = -Math.hypot(o[0], o[1]) - 0.6 * Math.abs(g.point().y - neutralY) - (double)1.5F * ((double)1.0F - g.normal().y) - penalty;
                     if (score > bestScore) {
                        bestScore = score;
                        best = g;
                     }

                     if (penalty == (double)0.0F && Math.hypot(o[0], o[1]) <= 0.4 && Math.abs(g.point().y - neutralY) < (double)0.5F && g.normal().y > 0.95) {
                        break;
                     }
                  } else {

                  }
               } else {

               }
            }
         }
      }

      leg.lastFoothold = best != null ? best.point() : null;

      return best;
   }

   private static boolean edgeClear(WalkerCoreBlockEntity be,ServerSubLevel sub,Vec3 from,Vec3 to){
      Vec3 end=new Vec3(to.x,from.y+.5,to.z);
      return !aerowalker.legs.GroundProbe.crossesSolid(be,sub,from.add(0,.5,0),end,aerowalker.legs.GroundProbe.ownIds(be,sub));
   }
   private static double groundStepLimit(LegRuntime leg) {
      return Math.max(1.02,Math.min(2.05,Math.max(leg.gait().stepHeight(),leg.gait().standHeight()*.22)));
   }
   private static boolean acceptableGround(WalkerCoreBlockEntity be,LegRuntime leg,TerrainProbe.Ground g,double baseY){
      return g.point().y-baseY<=groundStepLimit(leg)+.01
          && (!WalkersConfig.ignoreNaturalLeaves() || !g.state().is(net.minecraft.tags.BlockTags.LOGS));
   }
   private static double climbHeight(LegRuntime leg) {
      return Math.max(0.3, Math.max(0.6 * leg.gait().standHeight(), Math.min(2.25, .65*leg.built.chain.motionReach())));
   }

   private static boolean trailing(LegRuntime leg, Vec3 hip, Vec3 heading) {
      return heading.lengthSqr() > 1.0E-4 && (leg.anchor.x - hip.x) * heading.x + (leg.anchor.z - hip.z) * heading.z < (double)0.0F;
   }

   private static boolean tooCloseToOtherFeet(List<LegRuntime> legs, LegRuntime leg, Vec3 p) {
      for(LegRuntime o : legs) {
         if (o != leg) {
            Vec3 other = o.state == LegRuntime.State.SWING ? o.swingTo : o.grounded ? o.anchor : o.actualFoot;
            if(other==null)continue;
            if (Math.hypot(other.x - p.x, other.z - p.z) < Math.min(.6,.24*Math.min(leg.built.chain.reach(),o.built.chain.reach()))) {
               return true;
            }
         }
      }

      return false;
   }

   private static boolean heldByHand(List<LegRuntime> legs, LegRuntime leg) {
      for(LegRuntime o : legs) {
         if (o != leg && o.manualFoot != null) {
            return true;
         }
      }

      return false;
   }

   private static double clearance(WalkerCoreBlockEntity be, Level level, ServerSubLevel sub, Vec3 a, Vec3 b, LegGait gait) {
      double top = Math.max(a.y, b.y);
      double probe = gait.stepHeight() * (double)3.0F + (double)1.0F;
      double max = (double)0.0F;

      int samples = Math.max(4, Math.min(32, (int)Math.ceil(Math.hypot(a.x-b.x,a.z-b.z) * 4)));
      for(int i = 1; i < samples; ++i) {
         Vec3 p = a.lerp(b, (double)i / samples);
         TerrainProbe.Ground g = FootContactDrive.standaloneGround(be)
            ? aerowalker.legs.GroundProbe.down(be,sub,new Vec3(p.x,top,p.z),probe,Math.abs(a.y-b.y)+1)
            : TerrainProbe.down(level, new Vec3(p.x, top + probe, p.z), probe + Math.abs(a.y-b.y) + 1.0, sub);
         if(FootContactDrive.standaloneGround(be) && WalkersConfig.ignoreNaturalLeaves() && g!=null && g.state().is(net.minecraft.tags.BlockTags.LOGS)) return Double.POSITIVE_INFINITY;
         if (g != null) {
            max = Math.max(max, g.point().y - top);
         }
      }

      return max;
   }

   private static Vec3 updateUrgency(WalkerCoreBlockEntity be, Pose3dc pose, Vector3d velocity, double fallSpeed, Vec3 fwd, boolean driving) {
      Vec3 shove = new Vec3(velocity.x - be.targetVelocity.x, (double)0.0F, velocity.z - be.targetVelocity.z);
      if (driving) {
         shove = shove.subtract(fwd.scale(shove.dot(fwd)));
      }

      Vector3d up = pose.orientation().transform(new Vector3d((double)0.0F, (double)1.0F, (double)0.0F));
      double cos = up.dot(be.terrainNormal) / Math.max(1.0E-9, be.terrainNormal.length());
      double tilt = Math.acos(clamp(cos, (double)-1.0F, (double)1.0F)) - Math.hypot(be.leanRoll + be.motionRoll, be.leanPitch + (FootContactDrive.standaloneGround(be)?be.motionPitch:0));
      if (fallSpeed > (double)4.0F && be.stanceCount == 0) {
         be.recoverTicks = 20;
      } else if (be.recoverTicks > 0) {
         --be.recoverTicks;
      }

      double fromShove = clamp((shove.length() - 0.7) / (double)1.5F, (double)0.0F, (double)1.0F);
      double fromTilt = clamp((tilt - 0.14) / (double)0.25F, (double)0.0F, (double)1.0F);
      double fromFall = be.recoverTicks > 0 && fallSpeed < (double)2.0F ? 0.7 : (double)0.0F;
      double raw = Math.max(Math.max(fromShove, fromTilt), fromFall);
      if (raw > 0.3) {
         be.urgencyCause = raw == fromShove ? 1 : (raw == fromTilt ? 2 : 3);
      }

      be.urgency = raw >= be.urgency ? raw : Math.max(raw, be.urgency - 0.05);
      be.lastFallSpeed = fallSpeed;
      return shove;
   }

   static void findArmJoints(LegRuntime arm, Vec3 fwdPlot) {
      double[] base = arm.built.restOffsets.length == arm.built.angles.length ? (double[])arm.built.restOffsets.clone() : (double[])arm.built.angles.clone();
      arm.armBase = base;
      int n = base.length;
      double[][] axes = new double[n][];
      double[][] pts = arm.built.chain.forward(base, axes);
      double[] tip = pts[n];
      arm.shoulder = 0;
      arm.armForwardSign = (double)0.0F;
      arm.elbow = -1;

      for(int i = 0; i < n; ++i) {
         Vec3 along = new Vec3(tip[0] - pts[i][0], tip[1] - pts[i][1], tip[2] - pts[i][2]);
         Vec3 turn = (new Vec3(axes[i][0], axes[i][1], axes[i][2])).cross(along);
         if (!(turn.lengthSqr() < (double)0.25F)) {
            double forward = turn.normalize().dot(fwdPlot);
            if (!(Math.abs(forward) < 0.3)) {
               if (arm.armForwardSign == (double)0.0F) {
                  arm.shoulder = i;
                  arm.armForwardSign = Math.signum(forward);
               } else if (Vector3d.distance(pts[i][0], pts[i][1], pts[i][2], pts[arm.shoulder][0], pts[arm.shoulder][1], pts[arm.shoulder][2]) > (double)1.5F) {
                  arm.elbow = i;
                  arm.elbowForwardSign = Math.signum(forward);
                  break;
               }
            }
         }
      }

   }

   private static void releaseEdge(WalkerCoreBlockEntity be,Level level,Vec3 heading,Vector3d velocity,double stand) {
      double gravity=WalkerPhysics.fallGravity(level);
      double lift=Math.min(.45,Math.max(.18,stand*.055));
      be.jumpVelocity=Math.sqrt(2*gravity*lift*be.frameScale);
      double speed=Math.max(.65,FootContactDrive.standaloneGround(be)?Math.min(2.5,Math.hypot(velocity.x,velocity.z)):Math.hypot(velocity.x,velocity.z))*be.frameScale;
      be.jumpPush=heading.scale(speed);
      be.airTicks=Math.max(3,(int)Math.ceil(20*be.jumpVelocity/Math.max(.001,gravity)));
      be.stanceCount=0;be.stanceCoreHeight=Double.NaN;be.supportPoint=null;be.groundFootprint=List.of();be.groundFootCount=0;be.groundLoadUnits=0;
      be.motionPitch=be.motionRoll=0;
      be.terrainWalkPace=1;
      for(LegRuntime leg:be.walking()){
         leg.grounded=false;leg.state=LegRuntime.State.STANCE;leg.groundSeek=false;leg.jumpReleased=true;leg.takeoff=null;leg.reachForGround=false;
         leg.takeoffTime=level.getGameTime();leg.flightTicks=2*be.airTicks;
      }
   }

   private static void launchJump(WalkerCoreBlockEntity be, Level level, int keys, Vec3 fwd, double minStand, boolean jets) {
      List<LegRuntime> legs = be.walking();
      double g = WalkerPhysics.fallGravity(level);

      double legLength = legs.stream().mapToDouble(leg -> leg.built.chain.motionReach())
            .filter(length -> Double.isFinite(length) && length > 0.0)
            .min().orElse(minStand);
      double height = aerowalker.legs.MotionProfile.jumpHeight(legLength,be.jumpCharge,jets)*aerowalker.engine.WalkersConfig.jumpHeight()*(be.isCalcifer()?.5:1);
      be.jumpVelocity = Math.sqrt((double)2.0F * g * height * be.frameScale);
      double ahead = (double)(((keys & 1) != 0 ? 1 : 0) - ((keys & 2) != 0 ? 1 : 0));
      double side = (double)(((keys & 8) != 0 ? 1 : 0) - ((keys & 4) != 0 ? 1 : 0));
      Vec3 dir = fwd.scale(ahead).add((new Vec3(-fwd.z, (double)0.0F, fwd.x)).scale(side));
      be.jumpPush = null;
      be.jumpCharge = (double)0.0F;
      be.airTicks = Math.max(5,(int)Math.ceil(20*be.jumpVelocity/Math.max(.001,g)));
      be.stanceCoreHeight=Double.NaN;
      be.supportPoint=null;be.groundFootprint=List.of();be.groundFootCount=0;be.groundLoadUnits=0;
      be.heightError=0;
      be.stanceCount = 0;
      be.crouch = (double)0.0F;
      int flight = (int)Math.ceil((double)40.0F * be.jumpVelocity / Math.max(0.001, g));
      long now = level.getGameTime();

      for(LegRuntime leg : legs) {
         leg.groundSeek = false;
         leg.takeoff = leg.actualFoot!=null?leg.actualFoot:leg.anchor;
         leg.jumpReleased = true;
         leg.reachForGround = false;
         leg.hangLift = 0;
         leg.footingCooldown = 0;
         leg.takeoffTime = now;
         leg.flightTicks = flight;
         leg.state = LegRuntime.State.STANCE;
         leg.grounded = false;
      }

   }

   private static void updateBodyMotion(WalkerCoreBlockEntity be, List<LegRuntime> legs, Vector3d velocity, Vec3 fwd, double minStand, boolean footed, boolean idle, Vec3 commandVel,double weightRatio) {
      double forward = velocity.x * fwd.x + velocity.z * fwd.z;
      int swingLeft = 0;
      int swingRight = 0;

      for(LegRuntime leg : legs) {
         if (leg.state == LegRuntime.State.SWING) {
            if (leg.side < 0) {
               ++swingLeft;
            } else {
               ++swingRight;
            }
         }
      }

      double n = (double)Math.max(1, legs.size());
      double moving = clamp(Math.abs(forward) / (double)2.0F + Math.abs(be.yawRate), (double)0.0F, (double)1.0F);
      var suspension = aerowalker.legs.LegSettings.suspension(be);
      if (!footed) be.motionFallSpeed = Math.max(be.motionFallSpeed*.90,Math.max(0,-velocity.y));
      double impact = footed&&!be.motionWasSupported?Math.max(be.motionFallSpeed,-velocity.y):0;
      if (footed) be.motionFallSpeed=0;
      be.motionLanding=aerowalker.legs.ContactSuspension.landing(be.motionLanding,impact,minStand,suspension.landing(),.05);
      be.motionWasSupported=footed;
      double roll=0,bob=0,pitch=0;
      if(footed){
         double weight=0,rock=0,fore=0;
         for(LegRuntime leg:legs){
            if(leg.state!=LegRuntime.State.SWING)continue;
            double phase=clamp((be.getLevel().getGameTime()-leg.swingStart)/(double)Math.max(1,leg.swingTicks),0,1);
            double wave=Math.sin(Math.PI*phase);
            weight+=wave;rock+=wave*leg.side;fore+=Math.sin(2*Math.PI*phase);
         }
         double transfer=suspension.transfer()/100.0;
         boolean projected=FootContactDrive.standaloneGround(be);
         double rollLimit=.13,pitchLimit=.055;
         var facing=aerowalker.legs.LegSettings.forward(be).getNormal();
         if(projected){
             
             
            Vec3 all=Vec3.ZERO, loaded=Vec3.ZERO;double load=0;int count=0;
            double unloaded=0;
            long tick=be.getLevel().getGameTime();
            for(var leg:legs){
               if(leg.heldElsewhere())continue;
               Vec3 point;double contact;
               if(leg.state==LegRuntime.State.SWING&&leg.swingFrom!=null&&leg.swingTo!=null){
                  double phase=clamp((tick-leg.swingStart)/(double)Math.max(1,leg.swingTicks),0,1);
                  point=leg.swingFrom.lerp(leg.swingTo,ProjectedBodyMotion.smooth(phase));
                  contact=ProjectedBodyMotion.swingLoad(phase);
               }else if(leg.grounded&&leg.anchor!=null){point=leg.anchor;contact=1;}
               else continue;
               all=all.add(point);loaded=loaded.add(point.scale(contact));load+=contact;unloaded+=1-contact;count++;
            }
            rollLimit=.105;pitchLimit=.085;
            var right=aerowalker.legs.LegSettings.forward(be).getClockWise().getNormal();
            for(LegRuntime leg:legs)if(leg.grounded&&leg.state==LegRuntime.State.STANCE&&leg.gait().planar()){
               double height=Math.max(1,leg.gait().standHeight());
               double sx=Math.sin(leg.baseYaw),sz=Math.cos(leg.baseYaw);
               rollLimit=ProjectedBodyMotion.planarLimit(rollLimit,height,right.getX()*sx+right.getZ()*sz);
               pitchLimit=ProjectedBodyMotion.planarLimit(pitchLimit,height,facing.getX()*sx+facing.getZ()*sz);
            }
            if(count>0&&load>.1&&!idle&&!be.jumpCharging){
               Vec3 shift=loaded.scale(1/load).subtract(all.scale(1.0/count));
               Vec3 lateral=new Vec3(-fwd.z,0,fwd.x);
                
               double along=commandVel.dot(fwd),actual=velocity.x*fwd.x+velocity.z*fwd.z;
               double inertial=clamp((along-actual)*.06,-.12,.12);
               double recovery=(be.urgencyCause==2||be.urgencyCause==3)?be.urgency:0;
               double activity=1-clamp((recovery-.35)/.55,0,1);
               double normalizer=Math.max(.55,.22*minStand);
               var target=ProjectedBodyMotion.target(shift.dot(lateral)/normalizer,shift.dot(fwd)/normalizer+inertial,
                  unloaded/Math.max(1,count/2.0),minStand,transfer,activity,rollLimit,pitchLimit);
               roll=target.roll();pitch=target.pitch();bob=target.bob();
            }
         }else{
             
            for(LegRuntime leg:legs) if(leg.grounded&&leg.state==LegRuntime.State.STANCE&&leg.gait().planar()) {
               double height=Math.max(1,leg.gait().standHeight());
               rollLimit=Math.min(rollLimit,.018/height);
            }
            roll=clamp(.12*transfer*rock/Math.max(1,n/2)*moving-be.yawRate*forward*.008,-rollLimit,rollLimit);
            bob=-Math.min(.48,.045*minStand)*weight/Math.max(1,n/2)*moving-be.motionLanding;
            pitch=clamp(.048*fore/Math.max(1,n/2)*moving*Math.signum(forward),-pitchLimit,pitchLimit);
         }
      }
      boolean projected=FootContactDrive.standaloneGround(be);
      if(projected){
          
         double inertia=1/Math.sqrt(Math.max(1,weightRatio));
         double blend=.12+.10*inertia;
         be.motionRoll=ProjectedBodyMotion.follow(be.motionRoll,roll,blend,.012);
         be.motionPitch=ProjectedBodyMotion.follow(be.motionPitch,pitch,blend,.010);
         be.motionBob=ProjectedBodyMotion.follow(be.motionBob,bob,blend,.028);
      }else{
         be.motionRoll+=(roll-be.motionRoll)*.35;
         be.motionPitch+=(pitch-be.motionPitch)*.35;
         be.motionBob+=(bob-be.motionBob)*.35;
      }
   }

   private static Vec3 parkSpread(List<LegRuntime> legs, LegRuntime leg, BlockPos core) {
      double cx = (double)0.0F;
      double cz = (double)0.0F;

      for(LegRuntime l : legs) {
         Vec3 h = l.hipLocal(core);
         cx += h.x / (double)legs.size();
         cz += h.z / (double)legs.size();
      }

      Vec3 hip = leg.hipLocal(core);
      Vec3 out = new Vec3(hip.x - cx, (double)0.0F, hip.z - cz);
      Vec3 reachDir = new Vec3(Math.cos(leg.baseYaw), (double)0.0F, -Math.sin(leg.baseYaw));
      if (out.lengthSqr() < 0.01) {
         out = reachDir;
      }

      out = out.normalize();
      if (leg.gait().planar()) {
         double s = out.dot(reachDir);
         if (Math.abs(s) < 0.3) {
            return Vec3.ZERO;
         }

         out = reachDir.scale(Math.signum(s));
      }

      return out.scale(Math.max(0.7, 0.2 * leg.gait().reach()));
   }

   private static void updateParkDrop(WalkerCoreBlockEntity be, Level level, ServerSubLevel sub, Pose3dc pose, BlockPos core, double minStand, long time) {
      if (!be.parked || be.walking().size()<3 || be.terrainNormal.y<.985) {
         be.parkGoal = 0;
      } else if (time % 5L == 0L) {
         BoundingBox3ic box = sub.getPlot().getBoundingBox();
         double clearance = Double.MAX_VALUE;
         double[][] columns = new double[][]{{(double)box.minX(), (double)box.minZ()}, {(double)box.maxX(), (double)box.minZ()}, {(double)box.minX(), (double)box.maxZ()}, {(double)box.maxX(), (double)box.maxZ()}, {(double)(box.minX() + box.maxX()) / (double)2.0F, (double)(box.minZ() + box.maxZ()) / (double)2.0F}};

         for(double[] c : columns) {
            Vec3 bottom = pose.transformPosition(new Vec3(c[0] + (double)0.5F, (double)box.minY(), c[1] + (double)0.5F));
            TerrainProbe.Ground g = FootContactDrive.standaloneGround(be)?aerowalker.legs.GroundProbe.down(be,sub,bottom,0,8):TerrainProbe.down(level, bottom, (double)8.0F, sub);
            if (g != null) {
               clearance = Math.min(clearance, bottom.y - g.point().y);
            }
         }

         double extra = clearance == Double.MAX_VALUE ? 0.6 * minStand : clearance - 0.3;
         if (extra > (double)0.0F && !legsReach(be, pose, core, extra)) {
            double lo = (double)0.0F;
            double hi = extra;

            for(int i = 0; i < 5; ++i) {
               double mid = (lo + hi) / (double)2.0F;
               if (legsReach(be, pose, core, mid)) {
                  lo = mid;
               } else {
                  hi = mid;
               }
            }

            extra = lo;
         }

         be.parkGoal = clamp(be.parkDrop + be.heightError + extra, (double)0.0F, 0.25 * minStand);
      }

      be.parkDrop += clamp(be.parkGoal - be.parkDrop, -0.04, 0.04);
   }

   private static double[] hullClearanceRaise(WalkerCoreBlockEntity be, Level level, ServerSubLevel sub, Pose3dc pose, Vec3 ahead) {
      if (be.undersides == null || be.undersideSignature != be.structureSignature) {
         be.undersides = undersides(level, sub);
         be.undersideSignature = be.structureSignature;
      }

      double front = Double.NEGATIVE_INFINITY;
      double rear = Double.NEGATIVE_INFINITY;
      double least = Double.MAX_VALUE;
      Vec3 centre = pose.transformPosition(Vec3.atCenterOf(be.getBlockPos()));

      for(Vec3 local : be.undersides) {
         Vec3 p = pose.transformPosition(local);
         boolean leading = ahead != Vec3.ZERO && (p.x - centre.x) * ahead.x + (p.z - centre.z) * ahead.z > (double)0.0F;
         TerrainProbe.Ground g = FootContactDrive.standaloneGround(be)?aerowalker.legs.GroundProbe.down(be,sub,p,1,5):TerrainProbe.down(level, p.add((double)0.0F, (double)1.0F, (double)0.0F), (double)6.0F, sub);
         if (g != null) {
            double need = g.point().y + 0.6 - p.y;
            if (leading) {
               front = Math.max(front, need);
            } else {
               rear = Math.max(rear, need);
            }

            least = Math.min(least, p.y - g.point().y);
         }

         if (ahead != Vec3.ZERO) {
            TerrainProbe.Ground next = FootContactDrive.standaloneGround(be)?aerowalker.legs.GroundProbe.down(be,sub,p.add(ahead.x,0,ahead.z),1.5,5):TerrainProbe.down(level, p.add(ahead.x, (double)1.5F, ahead.z), (double)6.5F, sub);
            if (next != null && (!FootContactDrive.standaloneGround(be)||!WalkersConfig.ignoreNaturalLeaves()||!next.state().is(net.minecraft.tags.BlockTags.LOGS))) {
               front = Math.max(front, next.point().y + 0.6 - p.y);
            }
         }
      }

      be.hullClearance = least;
      return new double[]{front, rear};
   }

   private static List<Vec3> undersides(Level level, ServerSubLevel sub) {
      BoundingBox3ic box = sub.getPlot().getBoundingBox();
      List<Vec3> all = new ArrayList<>();
      BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();

      for(int x = box.minX(); x <= box.maxX(); ++x) {
         for(int z = box.minZ(); z <= box.maxZ(); ++z) {
            for(int y = box.minY(); y <= box.maxY(); ++y) {
               if (!level.getBlockState(m.set(x, y, z)).getCollisionShape(level, m).isEmpty()) {
                  all.add(new Vec3((double)x + (double)0.5F, (double)y, (double)z + (double)0.5F));
                  break;
               }
            }
         }
      }

      if (all.size() <= 24) {
         return all;
      } else {
         all.sort(Comparator.comparingDouble((v) -> v.y));
         List<Vec3> out = new ArrayList<>(all.subList(0, 8));
         int step = Math.max(1, (all.size() - 8) / 16);

         for(int i = 8; i < all.size(); i += step) {
            out.add((Vec3)all.get(i));
         }

         return out;
      }
   }

   private static boolean legsReach(WalkerCoreBlockEntity be, Pose3dc pose, BlockPos core, double drop) {
      for(LegRuntime leg : be.walking()) {
         if (leg.state == LegRuntime.State.STANCE && leg.grounded) {

            Vec3 target = leg.anchor.add(0.0, drop, 0.0);
            if (!reachable(leg, pose, core, target)) {
               return false;
            }
         }
      }

      return true;
   }

   static double clamp(double v, double lo, double hi) {
      return Math.max(lo, Math.min(hi, v));
   }

   static double wrap(double a) {
      while(a > Math.PI) {
         a -= (Math.PI * 2D);
      }

      while(a < -Math.PI) {
         a += (Math.PI * 2D);
      }

      return a;
   }

 private static void updatePark(WalkerCoreBlockEntity c,ServerSubLevel sub){
  var level=c.getLevel();if(level==null||level.isClientSide||!c.isAssembled())return;
  boolean powered=level.hasNeighborSignal(c.getBlockPos());
  if(c.parked!=powered){c.parked=powered;c.setChanged();c.syncToClients();}
  if(powered){aerowalker.ControlState.parked(c);if(c.flying&&!c.jetsStopping)WalkerFlight.toggle(c,sub,c.walking(),true);}
 }

 private static void updateStabilizerTilt(WalkerCoreBlockEntity c,ServerSubLevel sub){
  var front=aerowalker.legs.LegSettings.forward(c);var side=front.getClockWise();double roll=0,pitch=0;boolean r=false,p=false;
  for(var a:sub.getPlot().getBlockEntityActors())if(a instanceof aerowalker.StabilizerEntity e&&!e.isRemoved()&&e.axis()!=net.minecraft.core.Direction.Axis.Y&&e.redstoneEnabled()&&e.strength()>0&&e.tiltSignal()!=0){
   if(e.axis()==front.getAxis()){roll+=Math.toRadians(e.tiltSignal()*3*front.getAxisDirection().getStep());r=true;}
   else if(e.axis()==side.getAxis()){pitch+=Math.toRadians(e.tiltSignal()*3*side.getAxisDirection().getStep());p=true;}}
  if(r)c.leanRollTarget=Math.max(-Math.PI/4,Math.min(Math.PI/4,roll));if(p)c.leanPitchTarget=Math.max(-Math.PI/4,Math.min(Math.PI/4,pitch));
 }
}
