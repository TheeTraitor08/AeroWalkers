package aerowalker.engine.walker;

import aerowalker.engine.content.WalkerCoreBlockEntity;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.FreeConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.physics.mass.MassData;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.joml.Vector3dc;

public final class WalkerCargo {
   private static final int MAX_CARRIED = 32;
   private static final double MAX_LOAD = (double)2.0F;
   private static final List<Link> LINKS = new ArrayList<>();
   private static final List<WorldLink> WORLD_LINKS = new ArrayList<>();

   public static void forget(Object scene) {
      synchronized(LINKS) {
         LINKS.removeIf((l) -> l.scene == scene);
      }

      synchronized(WORLD_LINKS) {
         WORLD_LINKS.removeIf((l) -> l.scene == scene);
      }
   }

   public static void clear() {
      synchronized(LINKS) {
         LINKS.clear();
      }

      synchronized(WORLD_LINKS) {
         WORLD_LINKS.clear();
      }
   }

   private WalkerCargo() {
   }

   public static void fixedToWorld(Object scene, PhysicsConstraintHandle handle, SubLevel body, Vector3dc plot, Vector3dc world) {
      synchronized(WORLD_LINKS) {
         WORLD_LINKS.add(new WorldLink(scene, handle, body.getUniqueId(), new Vector3d(plot), new Vector3d(world)));
      }
   }

   public static void updateGrips(WalkerCoreBlockEntity be) {
      List<WorldLink> links;
      synchronized(WORLD_LINKS) {
         WORLD_LINKS.removeIf((lx) -> !lx.handle.isValid());
         links = new ArrayList(WORLD_LINKS);
      }

      for(LegRuntime leg : be.legs) {
         Grip grip = null;

         for(WorldLink l : links) {
            int k = leg.built.segments.indexOf(l.body);
            if (k >= 0 && (grip == null || k < grip.segment())) {
               grip = new Grip(k, new Vec3(l.plot.x, l.plot.y, l.plot.z), new Vec3(l.world.x, l.world.y, l.world.z));
            }
         }

         if (grip == null && leg.grip != null) {
            leg.state = LegRuntime.State.STANCE;
            leg.grounded = false;
         }

         leg.grip = grip;
      }

   }

   public static void fixed(Object scene, PhysicsConstraintHandle handle, SubLevel a, SubLevel b, FixedConstraintConfiguration config) {
      synchronized(LINKS) {
         LINKS.add(new Link(scene, handle, a.getUniqueId(), b.getUniqueId(), config));
      }
   }

   public static void jointed(Object scene, PhysicsConstraintHandle handle, SubLevel a, SubLevel b) {
      synchronized(LINKS) {
         LINKS.add(new Link(scene, handle, a.getUniqueId(), b.getUniqueId(), (FixedConstraintConfiguration)null));
      }
   }

   public static void update(WalkerCoreBlockEntity be, ServerSubLevel hull) {
      Level var3 = be.getLevel();
      if (var3 instanceof ServerLevel level) {
         ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
         if (container != null) {
            List<Link> links;
            synchronized(LINKS) {
               LINKS.removeIf((lx) -> !lx.handle.isValid());
               links = new ArrayList(LINKS);
            }

            Set<UUID> own = new HashSet<>();
            own.add(hull.getUniqueId());

            for(LegRuntime leg : be.legs) {
               own.addAll(leg.built.segments);
            }

            Map<UUID, List<Link>> by = new HashMap<>();

            for(Link l : links) {
               ((List)by.computeIfAbsent(l.a, (k) -> new ArrayList())).add(l);
               ((List)by.computeIfAbsent(l.b, (k) -> new ArrayList())).add(l);
            }

            Map<UUID, Carried> found = new LinkedHashMap<>();
            ArrayDeque<UUID> queue = new ArrayDeque<>(own);
            Set<UUID> seen = new HashSet<>(own);

            label166:
            while(!queue.isEmpty() && found.size() < 32) {
               UUID from = (UUID)queue.poll();
               Iterator var11 = ((List)by.getOrDefault(from, List.of())).iterator();

               while(true) {
                  UUID to;
                  while(true) {
                     if (!var11.hasNext()) {
                        continue label166;
                     }

                     Link l = (Link)var11.next();
                     to = l.a.equals(from) ? l.b : l.a;
                     if (seen.add(to)) {
                        SubLevel sub = container.getSubLevel(to);
                        if (sub instanceof ServerSubLevel) {
                           ServerSubLevel s = (ServerSubLevel)sub;
                           if (!s.isRemoved() && !WalkerTracker.isWalkerBody(level,s.getUniqueId()) && solid(s)) {
                              MassData mass = s.getSelfMassTracker();
                              if (!(be.totalMass > (double)0.0F) || !(mass.getMass() > (double)2.0F * be.totalMass)) {
                                 Carried old = (Carried)be.carried.get(to);
                                 if (old != null && old.holder.equals(from) && old.by == l.handle) {
                                    found.put(to, old);
                                    break;
                                 }

                                 if (old != null) {
                                    release(old);
                                 }

                                 SubLevel holder = container.getSubLevel(from);
                                 if (holder != null) {
                                    Carried via = (Carried)found.get(from);
                                    Carried c;
                                    if (l.fixed != null && (via == null || via.rigid())) {
                                       boolean first = l.a.equals(from);
                                       FixedConstraintConfiguration f = l.fixed;
                                       Quaterniond turn = first ? new Quaterniond(f.orientation()) : (new Quaterniond(f.orientation())).conjugate();
                                       c = new Carried(from, l.handle, new Vector3d(first ? f.pos1() : f.pos2()), new Vector3d(first ? f.pos2() : f.pos1()), turn);
                                    } else {
                                       c = new Carried(from, l.handle, (Vector3d)null, (Vector3d)null, (Quaterniond)null);
                                    }

                                    for(UUID o : own) {
                                       SubLevel body = container.getSubLevel(o);
                                       if (body instanceof ServerSubLevel) {
                                          ServerSubLevel b = (ServerSubLevel)body;
                                          if (!b.isRemoved() && solid(b)) {
                                             PhysicsConstraintHandle f = container.physicsSystem().getPipeline().addConstraint(b, s, new FreeConstraintConfiguration(new Vector3d(b.logicalPose().rotationPoint()), new Vector3d(s.logicalPose().rotationPoint()), new Quaterniond()));
                                             if (f != null) {
                                                f.setContactsEnabled(false);
                                                c.filters.add(f);
                                             }
                                          }
                                       }
                                    }

                                    found.put(to, c);
                                    break;
                                 }
                              }
                           }
                        }
                     }
                  }

                  queue.add(to);
               }
            }

            for(Map.Entry<UUID, Carried> e : be.carried.entrySet()) {
               if (found.get(e.getKey()) != e.getValue()) {
                  release((Carried)e.getValue());
               }
            }

            be.carried.clear();
            be.carried.putAll(found);
         }
      }
   }

   static boolean solid(ServerSubLevel s) {
      MassData self = s.getSelfMassTracker();
      MassData all = s.getMassTracker();
      return self != null && !self.isInvalid() && self.getMass() > (double)0.0F && all != null && !all.isInvalid();
   }

   public static void dropEmptied(ServerSubLevel body) {
      if (!solid(body)) {
         UUID id = body.getUniqueId();
         synchronized(LINKS) {
            for(Link l : LINKS) {
               if ((l.a.equals(id) || l.b.equals(id)) && l.handle.isValid()) {
                  l.handle.remove();
               }
            }

            LINKS.removeIf((lx) -> !lx.handle.isValid());
         }
      }
   }

   public static void releaseAll(WalkerCoreBlockEntity be) {
      for(Carried c : be.carried.values()) {
         release(c);
      }

      be.carried.clear();
   }

   private static void release(Carried c) {
      for(PhysicsConstraintHandle f : c.filters) {
         if (f.isValid()) {
            f.remove();
         }
      }

      c.filters.clear();
   }

   public static boolean carries(WalkerCoreBlockEntity be, UUID sub) {
      return be.carried.containsKey(sub);
   }

   public static void substep(WalkerCoreBlockEntity be, ServerSubLevel hull, Map<UUID, Pose> posed, double dt) {
      if (!be.carried.isEmpty()) {
         Level var6 = be.getLevel();
         if (var6 instanceof ServerLevel) {
            ServerLevel level = (ServerLevel)var6;
            ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
            if (container == null) {
               return;
            }

            Vector3dc g = DimensionPhysicsData.getGravity(level);
            Map<UUID, Pose> poses = new HashMap<>(posed);
            Pose3dc hp = hull.logicalPose();
            RigidBodyHandle hh = RigidBodyHandle.of(hull);
            if (hh == null) {
               return;
            }

            poses.put(hull.getUniqueId(), new Pose(new Vector3d(hp.position()), new Quaterniond(hp.orientation()), new Vector3d(hp.rotationPoint()), hh.getLinearVelocity(new Vector3d()), hh.getAngularVelocity(new Vector3d())));


            Set<UUID> nativeBodies = NativeArmDrive.bodies(be);
            for(int pass=0;pass<be.carried.size();pass++) {
               boolean changed=false;
               for(var entry:be.carried.entrySet())if(nativeBodies.contains(entry.getValue().holder))changed |= nativeBodies.add(entry.getKey());
               if(!changed)break;
            }
            for(Map.Entry<UUID, Carried> e : be.carried.entrySet()) {
               if(nativeBodies.contains(e.getKey()))continue;
               Carried c = (Carried)e.getValue();
               SubLevel sub = container.getSubLevel((UUID)e.getKey());
               if (sub instanceof ServerSubLevel) {
                  ServerSubLevel s = (ServerSubLevel)sub;
                  if (!s.isRemoved() && solid(s)) {
                     RigidBodyHandle h = RigidBodyHandle.of(s);
                     if (h != null && h.isValid()) {
                        if (!c.rigid()) {
                           h.addLinearAndAngularVelocity(new Vector3d(-g.x() * dt, -g.y() * dt, -g.z() * dt), new Vector3d());
                        } else {
                           Pose holder = (Pose)poses.get(c.holder);
                           if (holder != null) {
                              Quaterniond turn = (new Quaterniond(holder.turn)).mul(c.turn);
                              Vector3d pos = holder.world(c.onHolder).sub(turn.transform((new Vector3d(c.onBody)).sub(s.logicalPose().rotationPoint()), new Vector3d()));
                              Vector3d v = holder.spin.cross((new Vector3d(pos)).sub(holder.position), new Vector3d()).add(holder.velocity);
                              Vector3d w = new Vector3d(holder.spin);
                              h.teleport(pos, turn);
                              Vector3d lift = (new Vector3d(v)).sub(g.x() * dt, g.y() * dt, g.z() * dt);
                              h.addLinearAndAngularVelocity(lift.sub(h.getLinearVelocity(new Vector3d())), w.sub(h.getAngularVelocity(new Vector3d()), new Vector3d()));
                              poses.put((UUID)e.getKey(), new Pose(pos, turn, new Vector3d(s.logicalPose().rotationPoint()), v, new Vector3d(holder.spin)));
                           }
                        }
                     }
                  }
               }
            }

            return;
         }
      }

   }

   public static Set<UUID> carried(WalkerCoreBlockEntity be) {
      return be.carried.keySet();
   }

   static @Nullable Carried of(WalkerCoreBlockEntity be, UUID sub) {
      return (Carried)be.carried.get(sub);
   }

   private static record Link(Object scene, PhysicsConstraintHandle handle, UUID a, UUID b, @Nullable FixedConstraintConfiguration fixed) {
   }

   private static record WorldLink(Object scene, PhysicsConstraintHandle handle, UUID body, Vector3d plot, Vector3d world) {
   }

   public static record Grip(int segment, Vec3 plot, Vec3 world) {
   }

   public static final class Carried {
      final UUID holder;
      final PhysicsConstraintHandle by;
      final @Nullable Vector3d onHolder;
      final @Nullable Vector3d onBody;
      final @Nullable Quaterniond turn;
      final List<PhysicsConstraintHandle> filters = new ArrayList<>();

      Carried(UUID holder, PhysicsConstraintHandle by, @Nullable Vector3d onHolder, @Nullable Vector3d onBody, @Nullable Quaterniond turn) {
         this.holder = holder;
         this.by = by;
         this.onHolder = onHolder;
         this.onBody = onBody;
         this.turn = turn;
      }

      boolean rigid() {
         return this.turn != null;
      }
   }

   public static record Pose(Vector3dc position, Quaterniondc turn, Vector3dc rotationPoint, Vector3dc velocity, Vector3dc spin) {
      Vector3d world(Vector3dc plot) {
         return this.turn.transform((new Vector3d(plot)).sub(this.rotationPoint), new Vector3d()).add(this.position);
      }
   }
}
