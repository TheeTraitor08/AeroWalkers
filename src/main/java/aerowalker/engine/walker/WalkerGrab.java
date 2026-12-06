package aerowalker.engine.walker;

import aerowalker.engine.content.JetMountBlockEntity;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.joml.Quaterniond;
import org.joml.Vector3d;

public final class WalkerGrab {
   public static final double REACH = (double)1.0F;

   private WalkerGrab() {
   }

   public static void toggle(WalkerCoreBlockEntity be, ServerSubLevel hull) {
      Level var3 = be.getLevel();
      if (var3 instanceof ServerLevel level) {
         List<JetMountBlockEntity> feet = WalkerDash.mounts(be, hull);
         feet.removeIf((mx) -> !mx.hasSpike());
         if (feet.isEmpty()) {
            WalkerFlight.tell(be, hull, "aerowalker.grab.no_feet");
         } else if (!feet.stream().anyMatch((mx) -> mx.grab != null && mx.grab.isValid())) {
            int held = 0;

            for(JetMountBlockEntity m : feet) {
               if (take(level, m)) {
                  ++held;
               }
            }

            WalkerFlight.tell(be, hull, held > 0 ? "aerowalker.grab.holds" : "aerowalker.grab.nothing");
         } else {
            for(JetMountBlockEntity m : feet) {
               m.letGo();
            }

            WalkerFlight.tell(be, hull, "aerowalker.grab.released");
         }
      }
   }

   public static boolean take(ServerLevel level, JetMountBlockEntity mount) {
      SubLevel var4 = Sable.HELPER.getContaining(level, mount.getBlockPos());
      ServerSubLevel var10000;
      if (var4 instanceof ServerSubLevel s) {
         var10000 = s;
      } else {
         var10000 = null;
      }

      ServerSubLevel self = var10000;
      Vec3 claws = mount.nozzlePlot();
      Vec3 out = mount.nozzleAxis();
      BlockHitResult hit = level.clip(new ClipContext(claws.subtract(out.scale(0.1)), claws.add(out.scale((double)1.0F)), Block.COLLIDER, Fluid.NONE, CollisionContext.empty()));
      if (hit.getType() == Type.MISS) {
         return false;
      } else {
         SubLevel found = Sable.HELPER.getContaining(level, hit.getBlockPos());
         if (found instanceof ServerSubLevel) {
            ServerSubLevel s = (ServerSubLevel)found;
            var10000 = s;
         } else {
            var10000 = null;
         }

         ServerSubLevel other = var10000;
         if (other != null && other == self) {
            return false;
         } else if (self == null && other == null) {
            return false;
         } else if (!ConstraintGuard.empty(self) && !ConstraintGuard.empty(other)) {
            Vector3d at = new Vector3d(hit.getLocation().x, hit.getLocation().y, hit.getLocation().z);
            Vector3d world = other != null ? other.logicalPose().transformPosition(new Vector3d(at), new Vector3d()) : new Vector3d(at);
            Vector3d mine = self != null ? self.logicalPose().transformPositionInverse(new Vector3d(world), new Vector3d()) : world;
            Quaterniond first = self != null ? new Quaterniond(self.logicalPose().orientation()) : new Quaterniond();
            Quaterniond second = other != null ? new Quaterniond(other.logicalPose().orientation()) : new Quaterniond();
            ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
            if (container == null) {
               return false;
            } else {
               PhysicsConstraintHandle handle = container.physicsSystem().getPipeline().addConstraint(self, other, new FixedConstraintConfiguration(mine, at, first.conjugate(new Quaterniond()).mul(second)));
               if (handle == null) {
                  return false;
               } else {
                  mount.holdWith(handle);
                  return true;
               }
            }
         } else {
            return false;
         }
      }
   }
}
