package aerowalker.engine.walker;

import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.joml.Quaterniond;
import org.joml.Vector3d;

public final class ProjectedLegSnap {
   private static final Map<UUID, Snap> LAST = new LinkedHashMap<>();

   private ProjectedLegSnap() {
   }

   static void posed(ServerSubLevel body, Vector3d position, Quaterniond turn, Vector3d velocity, Vector3d spin, double dt) {
      LAST.put(body.getUniqueId(), new Snap(body, new Vector3d(position), new Quaterniond(turn), new Vector3d(velocity), new Vector3d(spin), dt));
   }

   public static void afterPhysics() {
      if (!LAST.isEmpty()) {
         for(Snap s : LAST.values()) {
            if (!s.body.isRemoved() && !ConstraintGuard.empty(s.body)) {
               RigidBodyHandle h = RigidBodyHandle.of(s.body);
               ServerSubLevelContainer container = SubLevelContainer.getContainer(s.body.getLevel());
               if (h != null && h.isValid() && container != null) {
                  Vector3d position = new Vector3d(s.position);
                  Quaterniond turn = new Quaterniond(s.turn);
                  if (Double.isFinite(position.x + position.y + position.z + turn.w)) {
                     h.teleport(position, turn);
                     container.physicsSystem().updatePose(s.body);
                  }
               }
            }
         }

         LAST.clear();
      }
   }

   private static record Snap(ServerSubLevel body, Vector3d position, Quaterniond turn, Vector3d velocity, Vector3d spin, double dt) {
   }
}
