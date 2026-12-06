package aerowalker.engine.walker;

import aerowalker.engine.ModContent;
import aerowalker.engine.content.JetMountBlockEntity;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

public final class WalkerDash {
   public static final double PER_ENGINE = (double)6.0F;
   public static final double MOST = (double)14.0F;
   public static final int BURN = 40;
   public static final int COOLDOWN = 30;
   public static final int FLAME = 12;
   public static final int GLIDE = 14;
   public static final int CHARGE_TICKS = 20;
   public static final double MIN_STRENGTH = 0.3;

   private WalkerDash() {
   }

   public static List<JetMountBlockEntity> engines(WalkerCoreBlockEntity be, ServerSubLevel hull) {
      List<JetMountBlockEntity> out = mounts(be, hull);
      out.removeIf((m) -> !m.hasEngine());

  var want=aerowalker.DirectionalBoost.requested(be,be.input);if(want.lengthSqr()<1e-8)return out;
  var world=hull.logicalPose().transformNormal(want).normalize();
  out.removeIf(e->{var part=dev.ryanhcode.sable.Sable.HELPER.getContaining(be.getLevel(),e.getBlockPos());var axis=part==null?e.nozzleAxis():part.logicalPose().transformNormal(e.nozzleAxis());return axis.normalize().scale(-1).dot(world)<.55;});return out;

   }

   public static List<JetMountBlockEntity> mounts(WalkerCoreBlockEntity be, ServerSubLevel hull) {
      List<JetMountBlockEntity> out = new ArrayList<>();
      Level var4 = be.getLevel();
      if (!(var4 instanceof ServerLevel level)) {
         return out;
      } else {
         List<SubLevel> bodies = new ArrayList<>();
         bodies.add(hull);
         SubLevelContainer container = SubLevelContainer.getContainer(level);
         if (container != null) {
            for(LegRuntime leg : be.legs) {
               for(UUID id : leg.built.segments) {
                  SubLevel s = container.getSubLevel(id);
                  if (s != null) {
                     bodies.add(s);
                  }
               }
            }
         }

         BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();

         for(SubLevel body : bodies) {
            BoundingBox3ic box = body.getPlot().getBoundingBox();

            for(int x = box.minX(); x <= box.maxX(); ++x) {
               for(int y = box.minY(); y <= box.maxY(); ++y) {
                  for(int z = box.minZ(); z <= box.maxZ(); ++z) {
                     if (level.getBlockState(m.set(x, y, z)).is((Block)ModContent.JET_MOUNT.get())) {
                        BlockEntity var14 = level.getBlockEntity(m);
                        if (var14 instanceof JetMountBlockEntity) {
                           JetMountBlockEntity mount = (JetMountBlockEntity)var14;
                           out.add(mount);
                        }
                     }
                  }
               }
            }
         }

         return out;
      }
   }

   public static boolean fire(WalkerCoreBlockEntity be, ServerSubLevel hull, long time, double strength) {
      if(JetHeat.blocked(be))return false;
      if (time >= be.dashReadyAt) {
         Level var7 = be.getLevel();
         if (var7 instanceof ServerLevel) {
            ServerLevel level = (ServerLevel)var7;
            List<JetMountBlockEntity> engines = engines(be, hull);
            if (engines.isEmpty()) {
               if(aerowalker.DirectionalBoost.hasHullJets(be))return false;
               tell(be, hull, "aerowalker.dash.no_engines");
               return false;
            }

            int ions=0;for(var e:engines)if(aerowalker.ElectricDrive.ion(e))ions++;
            if ((ions>0&&!aerowalker.ElectricDrive.consume(be,40*ions*strength,true))||(ions<engines.size()&&!WalkerFuel.canBurnFluid(be,40*(engines.size()-ions)*strength))) {
               tell(be, hull, "aerowalker.dash.no_lava");
               return false;
            }

            if(!aerowalker.Propulsion.burnSplit(be,(double)(40*engines.size())*strength,ions,engines.size()))return false;
            SubLevelContainer container = SubLevelContainer.getContainer(level);
            Vector3d push = new Vector3d();

            for(JetMountBlockEntity mount : engines) {
               SubLevel body = Sable.HELPER.getContaining(level, mount.getBlockPos());
               Vec3 axis = body != null ? body.logicalPose().transformNormal(mount.nozzleAxis()) : mount.nozzleAxis();
               push.sub(axis.x * (double)6.0F * strength, axis.y * (double)6.0F * strength, axis.z * (double)6.0F * strength);
               mount.fire(time + 12L);
            }

            if (push.length() > (double)14.0F * strength) {
               push.normalize((double)14.0F * strength);
            }

            be.dashVelocity = push;
            be.dashCarry = 14;
            be.dashReadyAt = time + 30L;
            if (push.y > (double)2.5F) {
               for(LegRuntime leg : be.walking()) {
                  leg.state = LegRuntime.State.STANCE;
                  leg.grounded = false;
               }

               be.airTicks = 5;
            }

            return true;
         }
      }

      return false;
   }

   private static void tell(WalkerCoreBlockEntity be, ServerSubLevel hull, String key) {
      Level var4 = be.getLevel();
      if (var4 instanceof ServerLevel level) {
         Vec3 var7 = hull.logicalPose().transformPosition(Vec3.atCenterOf(be.getBlockPos()));

         for(ServerPlayer p : level.players()) {
            if (p.position().distanceToSqr(var7) < (double)576.0F) {
               p.displayClientMessage(Component.translatable(key), true);
            }
         }

      }
   }
}
