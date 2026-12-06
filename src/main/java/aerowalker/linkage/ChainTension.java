package aerowalker.linkage;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

final class ChainTension {
   private ChainTension() {
   }

   static double horizontalReach(double chainLength, double rise) {
      return Math.sqrt(Math.max(0.16000000000000003, chainLength * chainLength - rise * rise));
   }

   static Vec3 impulse(Vec3 separation, Vec3 relativeVelocity, double length, double reducedMass) {
      double span = Math.hypot(separation.x, separation.z);
      if (!(span <= length) && !(reducedMass <= (double)0.0F) && Double.isFinite(reducedMass)) {
         Vec3 axis = new Vec3(separation.x / span, (double)0.0F, separation.z / span);
         double extension = span - length;
         double damping = (double)5.0F * relativeVelocity.dot(axis) * Math.min((double)1.0F, extension / (double)0.25F);
         double acceleration = Mth.clamp((double)12.0F * extension + damping, (double)0.0F, (double)4.0F);
         return axis.scale(acceleration * reducedMass / (double)20.0F);
      } else {
         return Vec3.ZERO;
      }
   }
}
