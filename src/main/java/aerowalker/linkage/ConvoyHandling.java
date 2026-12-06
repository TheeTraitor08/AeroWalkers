package aerowalker.linkage;

import net.minecraft.world.phys.Vec3;

final class ConvoyHandling {
   private ConvoyHandling() {
   }

   static int maxGear(double length) {
      if (length < (double)5.0F) {
         return 2;
      } else {
         return length < (double)8.0F ? 3 : 4;
      }
   }

   static boolean closeCoupled(double length) {
      return length < (double)3.0F;
   }

   static Vec3 filterHitch(Vec3 previous, Vec3 current) {
      return previous == null ? current : previous.lerp(current, 0.18);
   }

   static double steeringError(Vec3 forward, Vec3 towardHitch) {
      if (towardHitch.horizontalDistanceSqr() < 0.09) {
         return (double)0.0F;
      } else {
         double cross = forward.z * towardHitch.x - forward.x * towardHitch.z;
         double dot = forward.x * towardHitch.x + forward.z * towardHitch.z;
         double angle = Math.atan2(cross, dot);
         return Math.copySign(Math.max((double)0.0F, Math.abs(angle) - Math.toRadians((double)2.5F)), angle);
      }
   }

   static Vec3 pivotAtHitch(Vec3 velocity, Vec3 pivotOffset, double yawRate) {
      Vec3 correction = new Vec3(-pivotOffset.z * yawRate, (double)0.0F, pivotOffset.x * yawRate);
      double speed = correction.horizontalDistance();
      if (speed > (double)3.0F) {
         correction = correction.scale((double)3.0F / speed);
      }

      return velocity.add(correction);
   }
}
