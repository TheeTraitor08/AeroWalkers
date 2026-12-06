package aerowalker.engine.walker;

import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;

public final class WalkerFrame {
   private static final ThreadLocal<Held> CURRENT = new ThreadLocal<>();

   private WalkerFrame() {
   }

   public static void with(Quaterniondc toSurface, double scale, Runnable body) {
      CURRENT.set(new Held(toSurface, scale));

      try {
         body.run();
      } finally {
         CURRENT.remove();
      }

   }

   public static boolean held() {
      return CURRENT.get() != null;
   }

   public static double scaleOf(Pose3dc pose) {
      double s = pose.scale().x();
      return Double.isFinite(s) && s > 0.001 ? s : (double)1.0F;
   }

   public static boolean isWorld(Quaterniondc q, double scale) {
      return isWorld(q) && Math.abs(scale - (double)1.0F) < 1.0E-9;
   }

   public static Quaterniond toSurface(Vector3d up) {
      return (new Quaterniond()).rotationTo(up.x, up.y, up.z, (double)0.0F, (double)1.0F, (double)0.0F);
   }

   public static boolean isWorld(Quaterniondc q) {
      return Math.abs(q.w()) > 0.999999999999;
   }

   public static Vec3 turn(Quaterniondc q, Vec3 v) {
      Vector3d r = q.transform(new Vector3d(v.x, v.y, v.z));
      return new Vec3(r.x, r.y, r.z);
   }

   public static Vec3 turnBack(Quaterniondc q, Vec3 v) {
      Vector3d r = q.transformInverse(new Vector3d(v.x, v.y, v.z));
      return new Vec3(r.x, r.y, r.z);
   }

   public static Vec3 toWorld(Vec3 point) {
      Held h = (Held)CURRENT.get();
      return h == null ? point : turnBack(h.turn, point).scale(h.scale);
   }

   public static Vec3 toWorldDirection(Vec3 direction) {
      Held h = (Held)CURRENT.get();
      return h == null ? direction : turnBack(h.turn, direction);
   }

   public static Vec3 fromWorld(Vec3 point) {
      Held h = (Held)CURRENT.get();
      return h == null ? point : turn(h.turn, point).scale((double)1.0F / h.scale);
   }

   public static Vec3 fromWorldDirection(Vec3 direction) {
      Held h = (Held)CURRENT.get();
      return h == null ? direction : turn(h.turn, direction);
   }

   public static Vec3 intoFrame(Quaterniondc toSurface, double scale, Vec3 point) {
      return turn(toSurface, point).scale((double)1.0F / scale);
   }

   public static Vec3 outOfFrame(Quaterniondc toSurface, double scale, Vec3 point) {
      return turnBack(toSurface, point).scale(scale);
   }

   public static Pose3dc pose(Pose3dc world, Quaterniondc toSurface) {
      return pose(world, toSurface, scaleOf(world));
   }

   public static Pose3dc pose(Pose3dc world, Quaterniondc toSurface, double scale) {
      if (isWorld(toSurface, scale)) {
         return world;
      } else {
         Vector3d position = toSurface.transform(new Vector3d(world.position())).div(scale);
         Quaterniond orientation = (new Quaterniond(toSurface)).mul(world.orientation());
         return new Pose3d(position, orientation, new Vector3d(world.rotationPoint()), (new Vector3d(world.scale())).div(scale));
      }
   }

   private static record Held(Quaterniondc turn, double scale) {
   }
}
