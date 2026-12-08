package aerowalker.engine.walker;

import aerowalker.engine.core.JointChain;
import aerowalker.engine.core.LegGait;
import java.util.List;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public final class LegRuntime implements aerowalker.legs.LiveOffsetLeg {
   public final BuiltLeg built;
   public final double baseYaw;
   public int order;
   public final int side;
   public final boolean configuredArm;
   public boolean arm;
   public int roleSignalTicks;
   public long soleNormalTick = Long.MIN_VALUE;
   public Vec3 soleNormal = new Vec3(0,1,0);
   public double armSwing;
   public double armSwingVel;
   public double elbowBend;
   public double elbowBendVel;
   public @Nullable double[] armBase;
   public int shoulder;
   public int elbow = -1;
   public double armForwardSign;
   public double elbowForwardSign;
   public double armSwingCentre;
   public State state;
   public boolean grounded;
   public boolean damaged;
   public double loadUnits=1;
   public Vec3 anchor;
   public double plantedSoleYaw=Double.NaN;
   public long plantedSoleLanding=Long.MIN_VALUE;
   private double[] stanceSwivels;
   private long stanceSwivelLanding=Long.MIN_VALUE;
   private Vec3 stanceSwivelAnchor;
   public double[] stanceReference() {
      if(!grounded || state!=State.STANCE){stanceSwivels=null;return null;}
      if(stanceSwivels==null || stanceSwivelLanding!=landedAt) {
         stanceSwivels=built.angles.clone();stanceSwivelLanding=landedAt;stanceSwivelAnchor=anchor;
      }
      return stanceSwivels;
   }
   public @Nullable Vec3 plantedSoleAnchor;
   public Vec3 swingFrom;
   public Vec3 swingTo;
   public long swingStart;
   public int swingTicks;
   public double swingHeight;
   public int blockedTicks;
   public long poseRecoveryTick=Long.MIN_VALUE;
   public @Nullable Vec3 shoreTarget;
   public int shoreStage;
   public long treeContactTick = Long.MIN_VALUE;
   public int treeContactTicks;
   public long treeEscapeUntil = Long.MIN_VALUE;
   public net.minecraft.core.BlockPos treeEscapeBlock;
   public boolean escapingTree(long tick) { return treeEscapeBlock != null && tick <= treeEscapeUntil; }

   public int outOfReachTicks;
   public int hangTicks;
   public long landedAt;
   public long lastFootSound=-1;
   public int missedGround;
   public @Nullable Vec3 failedFoothold;
   public long retryFootholdAt;
   public boolean settled;
   public @Nullable Vec3 actualFoot;
   public @Nullable Vec3 lastFoothold;
   public double friction;
   public Vec3 spread;
   public double hangLift;
   public @Nullable Vec3 takeoff;
   public @Nullable Vec3 flightFoot;
   public @Nullable Vec3 manualFoot;
   public WalkerCargo.@Nullable Grip grip;
   public double gripStrain;
   public WalkerLimbs.@Nullable Track manualAim;
   public WalkerLimbs.@Nullable Track manualHand;
   public int manualSide;
   public @Nullable JointChain armChain;
   public Vec3 flightSway;
   public long takeoffTime;
   public int flightTicks;
   private @Nullable LegGait gait;
   private double halfStride;
   public int footingCooldown;
   public static final int FOOTING_COOLDOWN = 10;
   private int walkingLegs;
   public static final double BIPED_DIP = 0.12;
   public boolean reachForGround;
   public boolean groundSeek;
   public boolean jumpReleased;
   public static final double HANG_DROOP = 0.2;
   public static final double COMFORT_SLACK = 0.35;
   public static final double SPEED_LENGTH = (double)6.0F;

   public boolean heldElsewhere() {
      return this.manualFoot != null || this.grip != null;
   }

   public LegRuntime(BuiltLeg built, double baseYaw, int order, int side, boolean arm) {
      this.state = LegRuntime.State.STANCE;
      this.anchor = Vec3.ZERO;
      this.swingFrom = Vec3.ZERO;
      this.swingTo = Vec3.ZERO;
      this.swingTicks = 1;
      this.friction = (double)1.0F;
      this.spread = Vec3.ZERO;
      this.manualSide = 1;
      this.flightSway = Vec3.ZERO;
      this.flightTicks = 1;
      this.halfStride = (double)-1.0F;
      this.built = built;
      this.damaged=built.passive;
      this.baseYaw = baseYaw;
      this.order = order;
      this.side = side;
      this.configuredArm = arm;
      this.arm = arm;
   }

   public LegGait gait() {
      if (this.gait == null) {
         this.gait = gaitOf(this.built, this.biped());
      }

      return aerowalker.legs.LegSettings.tune(this.gait,this);
   }

   public boolean biped() {
      return !this.arm && this.walkingLegs > 0 && this.walkingLegs <= 2;
   }

   public static void countLegs(List<LegRuntime> legs) {
      int walking = 0;

      for(LegRuntime leg : legs) {
         if (!leg.arm && !leg.damaged) {
            ++walking;
         }
      }

      for(LegRuntime leg : legs) {
         if (leg.walkingLegs != walking) {
            leg.walkingLegs = walking;
            leg.gait = null;
            leg.halfStride = (double)-1.0F;
         }
      }

   }

   public boolean hasFixedOffsets() { return !aerowalker.legs.OffsetterSettings.mask(this.built).isEmpty(); }

   public double maxHalfStride() {
      if (this.halfStride < (double)0.0F) {
         if (this.gait == null) this.gait = gaitOf(this.built, this.biped());
         LegGait gait = this.gait;
         double side = gait.planar() ? this.planeOffset() : 0.0;
         double reach = this.built.chain.motionReach();
         double r = Math.sqrt(Math.max(0, reach * reach - side * side));
         double h = Math.min(gait.standHeight(), aerowalker.legs.StridePolicy.walkingHeight(reach,Math.hypot(side,gait.planar()?this.restAlong():gait.reach()),gait.standHeight(),gait.stride()));
         double out = gait.planar() ? this.restAlong() : gait.reach();
         double around = Math.sqrt(Math.max((double)0.0F, r * r - h * h));
         double half = gait.planar() ? around - Math.abs(out) : Math.sqrt(Math.max((double)0.0F, around * around - out * out));
         this.halfStride = Math.max(0.12, 0.52 * half);
      }

      var settings=aerowalker.legs.LegSettings.current();
      return settings!=null&&(settings.stride()!=1||!settings.style().equals("auto"))?aerowalker.legs.NativeGaitPolicy.halfStride(this.halfStride,settings.stride(),settings.style(),built.chain.reach()):this.halfStride;
   }

   public double restAlong() {
      double[] hip = this.built.restPivots[0];
      double[] foot = this.built.standFoot;
      double dx = foot[0] - hip[0];
      double dz = foot[2] - hip[2];
      return dx * Math.cos(this.baseYaw) - dz * Math.sin(this.baseYaw);
   }

   public double planeOffset() {
      if (!this.gait().planar()) {
         return (double)0.0F;
      } else {
         double[] hip = this.built.restPivots[0];
         double[] foot = this.built.standFoot;
         double dx = foot[0] - hip[0];
         double dz = foot[2] - hip[2];
         return dx * Math.sin(this.baseYaw) + dz * Math.cos(this.baseYaw);
      }
   }

   public Vec3 hipLocal(BlockPos corePos) {
      double[] p = this.built.restPivots[0];
      return Vec3.atLowerCornerOf(corePos).add(p[0], p[1], p[2]);
   }

   public Vec3 restFootLocal(BlockPos corePos) {
      double[] p = this.built.standFoot;
      return Vec3.atLowerCornerOf(corePos).add(p[0], p[1], p[2]);
   }

   public Vec3 hangFootLocal(BlockPos corePos) {
      double[] hip = this.built.restPivots[0];
      double[] foot = this.built.standFoot;
      double dx = foot[0] - hip[0];
      double dy = foot[1] - hip[1];
      double dz = foot[2] - hip[2];
      double r = 0.98 * this.built.chain.motionReach();
      double room = r * r - dx * dx - dz * dz;
      double down = room > (double)0.0F ? Math.max((double)0.0F, dy + Math.sqrt(room)) : (double)0.0F;
      return this.restFootLocal(corePos).add((double)0.0F, -(this.reachForGround ? (double)1.0F : 0.2) * down, (double)0.0F);
   }

   public double comfortReach(BlockPos corePos) {
      double stand = this.hipLocal(corePos).distanceTo(this.restFootLocal(corePos));
      double reach = this.built.chain.motionReach();
      return Math.min(reach, stand + 0.35 * Math.max((double)0.0F, reach - stand));
   }

   public double takeoffBlend(double time) {
      double p = Math.max((double)0.0F, Math.min((double)1.0F, (time - (double)this.takeoffTime) / Math.max((double)4.0F, (double)0.5F * (double)this.flightTicks)));
      return p * p * ((double)3.0F - (double)2.0F * p);
   }

   public Vec3 airFootLocal(BlockPos corePos, double time, UnaryOperator<Vec3> toPlot) {
      if (this.manualFoot != null) {
         return this.manualFoot;
      } else if (this.flightFoot != null) {
         return this.flightFoot;
      } else {
         if (jumpReleased) {
            double phase=Math.max(0,Math.min(1,(time-takeoffTime)/Math.max(1,flightTicks)));

            double tuck=aerowalker.legs.MotionProfile.swingLift(phase)*Math.min(1.2,.22*gait().standHeight());
            return neutralLocal(corePos).add(0,tuck,0);
         }
         Vec3 hang = this.hangFootLocal(corePos).add((double)0.0F, this.hangLift, (double)0.0F);
         if (this.takeoff == null) {
            return hang;
         } else {
            double e = this.takeoffBlend(time);
            return e >= (double)1.0F ? hang : ((Vec3)toPlot.apply(this.takeoff)).lerp(hang, e);
         }
      }
   }

   public boolean reachableLocal(double[] local, BlockPos corePos) {
      return this.reachableLocal(local, corePos, (double)0.25F);
   }

   public boolean reachableLocal(double[] local, BlockPos corePos, double planarTolerance) {
      if (!hasFixedOffsets() && !this.built.hasSwivel && Math.abs(local[2] - this.planeOffset()) > planarTolerance) {
         return false;
      } else {
         double side = this.built.hasSwivel || hasFixedOffsets() ? local[2] : this.planeOffset();
         double c = Math.cos(this.baseYaw);
         double s = Math.sin(this.baseYaw);
         Vec3 hip = this.hipLocal(corePos).subtract(Vec3.atLowerCornerOf(corePos));
         double[] target = new double[]{hip.x + local[0] * c + side * s, hip.y + local[1], hip.z - local[0] * s + side * c};
         return this.built.chain.reachable(target, this.built.angles, 0.12);
      }
   }

   private static LegGait gaitOf(BuiltLeg leg, boolean biped) {
      double[] hip = leg.restPivots[0];
      double dx = leg.standFoot[0] - hip[0];
      double dz = leg.standFoot[2] - hip[2];
      double vertical = hip[1] - leg.standFoot[1];
      long hinges = leg.joints.stream().filter((j) -> !j.swivel).count() - (leg.dynamicFoot()?1:0);
      boolean offset = !aerowalker.legs.OffsetterSettings.mask(leg).isEmpty();
      double crouch = biped ? .025 : .07;
      double stand = Math.max((double)0.5F, hinges >= 2L ? vertical - crouch * vertical : vertical);
      double length = leg.chain.motionReach();
      double soleSpan=0; for(Vec3 a:leg.soleSamples) soleSpan=Math.max(soleSpan,Math.hypot(a.x,a.z));
      double soleSpeed=1+Math.min(.15,Math.max(0,soleSpan-.5)*.05);
      return new LegGait(!leg.hasSwivel && !offset, Math.hypot(dx, dz), stand, Math.max(0.8, (biped ? (double)0.5F : 0.35) * length), Math.max(0.4, Math.min(Math.max((double)1.5F, 0.12 * length), 0.2 * stand)), 2.2 * sizeScale(length) * soleSpeed);
   }

   public static double sizeScale(double length) {
      return Math.sqrt(Math.max((double)1.0F, length / (double)6.0F));
   }

   public Vec3 neutralLocal(BlockPos corePos) {
      LegGait gait = this.gait();
      if (hasFixedOffsets() || configuredArm && !arm && built.hasSwivel) {
         Vec3 rest = restFootLocal(corePos);
         return new Vec3(rest.x + spread.x, hipLocal(corePos).y - gait.standHeight(), rest.z + spread.z);
      }
      double c = Math.cos(this.baseYaw);
      double s = Math.sin(this.baseYaw);
      if (gait.planar()) {
         double along = this.restAlong();
         double side = this.planeOffset();
         return this.hipLocal(corePos).add(c * along + s * side + this.spread.x, -gait.standHeight(), -s * along + c * side + this.spread.z);
      } else {
         return this.hipLocal(corePos).add(c * gait.reach() + this.spread.x, -gait.standHeight(), -s * gait.reach() + this.spread.z);
      }
   }

   public Vec3 footWorld(double time) {
      if (this.state != LegRuntime.State.SWING) {
         return this.anchor;
      } else {
         double t = Math.max((double)0.0F, Math.min((double)1.0F, (time - (double)this.swingStart) / (double)this.swingTicks));
         if (Math.abs(swingTo.y-swingFrom.y)>.25) {
            double travel=aerowalker.legs.MotionProfile.stairTravel(t);
            Vec3 p=swingFrom.lerp(swingTo,travel);
            return new Vec3(p.x,aerowalker.legs.MotionProfile.stairY(t,swingFrom.y,swingTo.y,swingHeight),p.z);
         }
         double s = aerowalker.legs.MotionProfile.swingTravel(t);
         double lift = aerowalker.legs.MotionProfile.swingLift(t);
         return this.swingFrom.lerp(this.swingTo, s).add(0,this.swingHeight * lift,0);
      }
   }

   public CompoundTag save() {

  LegRuntime l=this;
  boolean missingAnchor=l.anchor==null;
  boolean brokenSwing=l.state==LegRuntime.State.SWING&&(l.swingFrom==null||l.swingTo==null||l.swingTicks<1);
  if(missingAnchor||brokenSwing){
   if(missingAnchor)l.anchor=l.actualFoot!=null?l.actualFoot:l.swingFrom!=null?l.swingFrom:l.swingTo!=null?l.swingTo:Vec3.ZERO;
   l.grounded=false;l.state=LegRuntime.State.STANCE;
   l.swingFrom=l.anchor;l.swingTo=l.anchor;l.swingTicks=1;l.swingHeight=0;
  }else{
   if(l.swingFrom==null)l.swingFrom=l.anchor;
   if(l.swingTo==null)l.swingTo=l.anchor;
   if(l.swingTicks<1)l.swingTicks=1;
  }

      CompoundTag tag = new CompoundTag();
      tag.putDouble("yaw", this.baseYaw);
      tag.putInt("order", this.order);
      tag.putInt("side", this.side);
      tag.putBoolean("arm", this.configuredArm);
      tag.putBoolean("activeArm", this.arm);
      tag.putBoolean("swing", this.state == LegRuntime.State.SWING);
      tag.putBoolean("grounded", this.grounded);
      putVec(tag, "a", this.anchor);
      putVec(tag, "f", this.swingFrom);
      putVec(tag, "t", this.swingTo);
      tag.putLong("ss", this.swingStart);
      tag.putInt("st", this.swingTicks);
      tag.putDouble("sh", this.swingHeight);
      tag.put("built", this.built.save());
      return tag;
   }

   public static @Nullable LegRuntime load(CompoundTag tag) {
      if (!tag.contains("built")) {
         return null;
      } else {
         LegRuntime leg = new LegRuntime(BuiltLeg.load(tag.getCompound("built")), tag.getDouble("yaw"), tag.getInt("order"), tag.getInt("side"), tag.getBoolean("arm"));
         leg.arm = tag.contains("activeArm") ? tag.getBoolean("activeArm") : leg.configuredArm;
         leg.state = tag.getBoolean("swing") ? LegRuntime.State.SWING : LegRuntime.State.STANCE;
         leg.grounded = tag.getBoolean("grounded");
         leg.anchor = getVec(tag, "a");
         leg.swingFrom = getVec(tag, "f");
         leg.swingTo = getVec(tag, "t");
         leg.swingStart = tag.getLong("ss");
         leg.swingTicks = Math.max(1, tag.getInt("st"));
         leg.swingHeight = tag.getDouble("sh");
         return leg;
      }
   }

   private static void putVec(CompoundTag tag, String key, Vec3 v) {
      tag.putDouble(key + "x", v.x);
      tag.putDouble(key + "y", v.y);
      tag.putDouble(key + "z", v.z);
   }

   private static Vec3 getVec(CompoundTag tag, String key) {
      return new Vec3(tag.getDouble(key + "x"), tag.getDouble(key + "y"), tag.getDouble(key + "z"));
   }

   public static enum State {
      STANCE,
      SWING;
   }

 public void aw$refreshGeometry(){gait=null;halfStride=-1;}
}
