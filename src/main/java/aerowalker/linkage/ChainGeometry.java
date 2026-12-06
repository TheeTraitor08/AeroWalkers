package aerowalker.linkage;

import java.util.List;
import net.minecraft.world.phys.Vec3;

public final class ChainGeometry {
   public static final double PITCH = 0.3;
   private static final double CONNECTOR_INSET = 0.025;

   private ChainGeometry() {
   }

   public static double distanceFromWinch(double span, int link) {
      return span + 0.025 - (double)link * 0.3;
   }

   public static Vec3 offsetAt(List<Vec3> offsets, double fraction) {
      double index = fraction * (double)(offsets.size() + 1);
      int left = (int)index;
      Vec3 a = left > 0 && left <= offsets.size() ? (Vec3)offsets.get(left - 1) : Vec3.ZERO;
      Vec3 b = left < offsets.size() ? (Vec3)offsets.get(left) : Vec3.ZERO;
      return a.lerp(b, index - (double)left);
   }
}
