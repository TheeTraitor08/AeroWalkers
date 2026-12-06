package aerowalker.engine.walker;

import aerowalker.engine.content.WalkerCoreBlock;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import aerowalker.engine.core.JointChain;
import aerowalker.engine.network.WalkerControlPayload;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public final class WalkerLimbs {
   public static final double LIFT = (double)2.5F;
   private static final double STEP_BLOCKS = 0.06;
   private static final double MAX_STEP = 0.01;
   private static final double MIN_STEP = 0.004;
   private static final int MAX_COUNTS = 30;
   private static final double SIDE_FLIP = 0.3;
   private static final double OUTER = 0.95;
   private static final double INNER = (double)0.25F;
   private static final double FOLLOW = 0.35;
   private static final double MAX_MOVE = 0.1;
   private static final double MAX_CHANGE = 0.025;
   private static final double REACH_TOLERANCE = 0.15;

   private WalkerLimbs() {
   }

   public static List<LegRuntime> order(WalkerCoreBlockEntity be) {
      List<LegRuntime> legs = new ArrayList<>();
      List<LegRuntime> arms = new ArrayList<>();

      for(LegRuntime l : be.legs) {
         (l.configuredArm ? arms : legs).add(l);
      }

      legs.sort(Comparator.comparingInt((LegRuntime lx) -> lx.order).thenComparingInt((lx) -> lx.side));
      arms.sort(Comparator.comparingInt((lx) -> lx.side));
      arms.addAll(legs);
      return arms;
   }

   public static @Nullable LegRuntime limb(WalkerCoreBlockEntity be, int n) {
      List<LegRuntime> all = order(be);
      return n >= 1 && n <= all.size() ? (LegRuntime)all.get(n - 1) : null;
   }

   static void update(WalkerCoreBlockEntity be, Pose3dc pose, BlockPos core) {
      if(aerowalker.legs.SpatialArms.supports(limb(be,be.manualLimb)))return;

      LegRuntime held = be.manualLimb > 0 && !be.flying ? limb(be, be.manualLimb) : null;
      if (held != null && held.configuredArm && !held.arm) held = null;
      Vec3 fwd = Vec3.atLowerCornerOf(((Direction)be.getBlockState().getValue(WalkerCoreBlock.FACING)).getNormal());

      for(LegRuntime leg : be.legs) {
         if (leg != held) {
            leg.manualAim = leg.manualHand = null;
            if (leg.manualFoot != null) {
               leg.manualFoot = null;
               leg.state = LegRuntime.State.STANCE;
               leg.grounded = false;
            }
         } else {
            if (leg.arm && leg.armBase == null) {
               WalkerBrain.findArmJoints(leg, fwd);
            }

            if (leg.arm && leg.armChain == null) {
               leg.armChain = JointChain.forArm(leg.built.chain, leg.armBase, leg.shoulder, leg.armForwardSign, leg.elbow, leg.elbowForwardSign);
            }

            Plane plane = plane(leg, core, fwd);
            JointChain chain = leg.arm && leg.armChain != null ? leg.armChain : leg.built.chain;
            if (leg.manualAim == null || leg.manualHand == null) {
               double[] now = plane.aim(currentEnd(leg, core));
               leg.manualHand = new Track(now, (double[])leg.built.angles.clone());
               leg.manualAim = new Track(now, (double[])leg.built.angles.clone());
               Vec3 start = leg.restFootLocal(core).add((double)0.0F, (double)2.5F, (double)0.0F).add(fwd.scale(leg.arm ? 0.3 * leg.built.chain.reach() : (double)0.0F));
               move(leg.manualAim, chain, plane, core, plane.aim(start));
               be.limbSeenUp = be.manualUp;
               be.limbSeenFwd = be.manualFwd;
               Vec3 alongWorld = pose.transformNormal(plane.along);
               double yaw = Math.toRadians((double)be.pilotYaw);
               double right = alongWorld.x * -Math.cos(yaw) + alongWorld.z * -Math.sin(yaw);
               leg.manualSide = right < -0.3 ? -1 : 1;
            }

            int dUp = clampCounts(WalkerControlPayload.countsMoved(be.manualUp, be.limbSeenUp));
            int dFwd = clampCounts(WalkerControlPayload.countsMoved(be.manualFwd, be.limbSeenFwd)) * leg.manualSide;
            be.limbSeenUp = be.manualUp;
            be.limbSeenFwd = be.manualFwd;
            if (dUp != 0 || dFwd != 0) {
               move(leg.manualAim, chain, plane, core, new double[]{leg.manualAim.aim[0] + (double)dFwd * step(leg), leg.manualAim.aim[1] + (double)dUp * step(leg)});
            }

            Track hand = leg.manualHand;
            double wa = (leg.manualAim.aim[0] - hand.aim[0]) * 0.35;
            double wu = (leg.manualAim.aim[1] - hand.aim[1]) * 0.35;
            double w = Math.hypot(wa, wu);
            if (w > 0.1) {
               wa *= 0.1 / w;
               wu *= 0.1 / w;
            }

            double ca = wa - hand.velocity[0];
            double cu = wu - hand.velocity[1];
            double c = Math.hypot(ca, cu);
            if (c > 0.025) {
               ca *= 0.025 / c;
               cu *= 0.025 / c;
            }

            double[] was = hand.aim;
            move(hand, chain, plane, core, new double[]{was[0] + hand.velocity[0] + ca, was[1] + hand.velocity[1] + cu});
            hand.velocity = new double[]{hand.aim[0] - was[0], hand.aim[1] - was[1]};
            leg.manualFoot = plane.point(hand.aim);
            leg.state = LegRuntime.State.STANCE;
            leg.grounded = false;
            leg.takeoff = null;
            leg.anchor = pose.transformPosition(leg.manualFoot);
         }
      }

   }

   private static void move(Track track, JointChain chain, Plane plane, BlockPos core, double[] wanted) {
      double[] from = track.aim;
      double[] to = WalkerLimbs.Plane.clampDisc(wanted[0], wanted[1]);
      if (!reaches(track, chain, plane, core, to)) {
         double[] along = WalkerLimbs.Plane.clampDisc(to[0], from[1]);
         double[] up = WalkerLimbs.Plane.clampDisc(from[0], to[1]);
         double[] slide = Math.abs(to[0] - from[0]) >= Math.abs(to[1] - from[1]) ? along : up;
         if (!reaches(track, chain, plane, core, slide)) {
            if (!reaches(track, chain, plane, core, slide == along ? up : along)) {
               double lo = (double)0.0F;
               double hi = (double)1.0F;

               for(int i = 0; i < 5; ++i) {
                  double mid = (double)0.5F * (lo + hi);
                  if (reaches(track, chain, plane, core, lerp(from, to, mid))) {
                     lo = mid;
                  } else {
                     hi = mid;
                  }
               }

            }
         }
      }
   }

   private static boolean reaches(Track track, JointChain chain, Plane plane, BlockPos core, double[] aim) {
      Vec3 p = plane.point(aim).subtract(Vec3.atLowerCornerOf(core));
      double[] pose = (double[])track.pose.clone();
      if (chain.solve(new double[]{p.x, p.y, p.z}, pose, 12) > 0.15) {
         return false;
      } else {
         track.aim = aim;
         track.pose = pose;
         return true;
      }
   }

   private static double step(LegRuntime leg) {
      return Math.max(0.004, Math.min(0.01, 0.06 / Math.max((double)0.5F, 0.95 * leg.built.chain.reach())));
   }

   private static int clampCounts(int counts) {
      return Math.max(-30, Math.min(30, counts));
   }

   private static double[] lerp(double[] a, double[] b, double f) {
      return new double[]{a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f};
   }

   private static Vec3 currentEnd(LegRuntime leg, BlockPos core) {
      double[][] pts = leg.built.chain.forward(leg.built.angles, (double[][])null);
      double[] e = pts[pts.length - 1];
      return Vec3.atLowerCornerOf(core).add(e[0], e[1], e[2]);
   }

   private static Plane plane(LegRuntime leg, BlockPos core, Vec3 fwd) {
      Vec3 base = leg.hipLocal(core);
      Vec3 up = new Vec3((double)0.0F, (double)1.0F, (double)0.0F);
      Vec3 normal = fwd.cross(up).normalize();
      if (!leg.built.hasSwivel && leg.built.restAxes.length > 0) {
         double[] a = leg.built.restAxes[0];
         normal = (new Vec3(a[0], a[1], a[2])).normalize();
      }

      Vec3 out = leg.restFootLocal(core).subtract(base);
      Vec3 along = fwd.subtract(normal.scale(normal.dot(fwd)));
      if (along.length() < 0.3) {
         along = normal.cross(up);
         if (along.dot(out) < (double)0.0F) {
            along = along.scale((double)-1.0F);
         }
      }

      along = along.normalize();
      Vec3 upIn = up.subtract(normal.scale(normal.dot(up)));
      upIn = upIn.length() < 0.3 ? normal.cross(along).normalize() : upIn.normalize();
      double side = normal.dot(out);
      double reach = 0.95 * leg.built.chain.reach();
      double radius = Math.sqrt(Math.max((double)0.25F * reach * reach, reach * reach - side * side));
      return new Plane(base.add(normal.scale(side)), along, upIn, radius);
   }

   public static final class Track {
      double[] aim;
      double[] pose;
      double[] velocity = new double[]{(double)0.0F, (double)0.0F};

      Track(double[] aim, double[] pose) {
         this.aim = aim;
         this.pose = pose;
      }
   }

   private static record Plane(Vec3 centre, Vec3 along, Vec3 up, double radius) {
      double[] aim(Vec3 p) {
         Vec3 d = p.subtract(this.centre);
         return clampDisc(d.dot(this.along) / this.radius, d.dot(this.up) / this.radius);
      }

      Vec3 point(double[] aim) {
         return this.centre.add(this.along.scale(aim[0] * this.radius)).add(this.up.scale(aim[1] * this.radius));
      }

      static double[] clampDisc(double a, double u) {
         double r = Math.hypot(a, u);
         if (r > (double)1.0F) {
            return new double[]{a / r, u / r};
         } else {
            double in = 0.2631578947368421;
            if (r < 0.2631578947368421) {
               return r < 1.0E-6 ? new double[]{(double)0.0F, -0.2631578947368421} : new double[]{a / r * 0.2631578947368421, u / r * 0.2631578947368421};
            } else {
               return new double[]{a, u};
            }
         }
      }
   }
}
