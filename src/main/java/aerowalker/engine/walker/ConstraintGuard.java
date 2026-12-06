package aerowalker.engine.walker;

import aerowalker.engine.WalkerEngine;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

public final class ConstraintGuard {
   private static final List<Held> HELD = new ArrayList<>();
   private static long lastLog;

   private ConstraintGuard() {
   }

   public static void noted(Object scene, PhysicsConstraintHandle handle, @Nullable ServerSubLevel a, @Nullable ServerSubLevel b) {
      if (a != null || b != null) {
         synchronized(HELD) {
            HELD.add(new Held(scene, handle, a, b));
         }
      }
   }

   public static void forget(Object scene) {
      synchronized(HELD) {
         HELD.removeIf((h) -> h.scene == scene);
      }
   }

   public static void sweep(Object scene) {
      int removed = 0;
      synchronized(HELD) {
         Iterator<Held> it = HELD.iterator();

         while(it.hasNext()) {
            Held h = (Held)it.next();
            if (h.scene == scene) {
               if (!h.handle.isValid()) {
                  it.remove();
               } else if (empty(h.a) || empty(h.b)) {
                  h.handle.remove();
                  it.remove();
                  ++removed;
               }
            }
         }
      }

      if (removed > 0 && System.currentTimeMillis() - lastLog > 5000L) {
         lastLog = System.currentTimeMillis();
         WalkerEngine.LOGGER.warn("Removed {} constraints attached to empty sublevels", removed);
      }

   }

   public static boolean empty(@Nullable ServerSubLevel s) {
      return s != null && (s.isRemoved() || !WalkerCargo.solid(s));
   }

   private static record Held(Object scene, PhysicsConstraintHandle handle, @Nullable ServerSubLevel a, @Nullable ServerSubLevel b) {
   }
}
