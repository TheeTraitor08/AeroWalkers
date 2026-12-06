package aerowalker.engine.walker;

import aerowalker.engine.content.LegFootBlock;
import aerowalker.engine.content.SpikedFootBlock;
import aerowalker.engine.content.WalkerCoreBlock;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.mixinterface.clip_overwrite.ClipContextExtension;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;

public final class WalkerClimb {
   private static final double TURN_STEP = Math.toRadians((double)4.5F);
   private static final double NEW_SURFACE = Math.toRadians((double)35.0F);
   private static final int UNPOWERED_HOLD = 20;

   private WalkerClimb() {
   }

   private static void arm(WalkerCoreBlockEntity be, boolean on) {
      Level var3 = be.getLevel();
      if (var3 instanceof ServerLevel level) {
         for(LegRuntime leg : be.walking()) {
            java.util.List<BlockPos> positions=leg.built.dynamicFoot()&&!leg.built.functionalFootCells.isEmpty()?leg.built.functionalFootCells:java.util.List.of(leg.built.footBlockPlot());
            for(BlockPos pos:positions){
               BlockState state=level.getBlockState(pos);
               if(state.getBlock() instanceof SpikedFootBlock && state.getValue(SpikedFootBlock.ARMED)!=on)level.setBlock(pos,state.setValue(SpikedFootBlock.ARMED,on),3);
            }
         }

      }
   }

   public static boolean canClimb(List<LegRuntime> legs) {
      int climbing = 0;

      for(LegRuntime leg : legs) {
         if (leg.built.footKind == LegFootBlock.Kind.CLIMB) {
            ++climbing;
         }
      }

      return climbing >= Math.max(1, (legs.size() + 1) / 2);
   }

   public static void update(WalkerCoreBlockEntity be, ServerSubLevel sub, List<LegRuntime> legs, long time) {
      boolean able = !legs.isEmpty() && canClimb(legs) && !be.flying && !be.suctionOff && be.unpoweredTicks < 20;
      be.climbing = able && (!be.upright() || be.targetUp != null);
      if (able != be.spikesArmed || time % 40L == 0L) {
         be.spikesArmed = able;
         arm(be, able);
      }

      if (!able) {
         if (!be.upright()) {
            turnTo(be, legs, new Vector3d((double)0.0F, (double)1.0F, (double)0.0F));
         }

         be.targetUp = null;
      } else {
         if (!be.upright() && be.stanceCount == 0) {
            if (++be.unheldTicks > 10) {
               turnTo(be, legs, new Vector3d((double)0.0F, (double)1.0F, (double)0.0F));
               be.targetUp = null;
            }
         } else {
            be.unheldTicks = 0;
         }

         if (be.targetUp == null && be.throttle > 0.3 && time >= be.nextSurfaceCheck) {
            be.nextSurfaceCheck = time + 4L;
            Vector3d found = nextSurface(be, sub, legs);
            if (found != null && found.angle(be.surfaceUp) > NEW_SURFACE) {
               be.targetUp = found;
            }
         }

         if (be.targetUp != null) {
            double left = be.surfaceUp.angle(be.targetUp);
            double stepAngle = TURN_STEP;
            if (left <= stepAngle) {
               turnTo(be, legs, new Vector3d(be.targetUp));
               be.targetUp = null;
            } else {
               Quaterniond step = (new Quaterniond()).rotationTo(be.surfaceUp, be.targetUp);
               Quaterniond part = (new Quaterniond()).slerp(step, stepAngle / left);
               turnTo(be, legs, part.transform(new Vector3d(be.surfaceUp)).normalize());
            }
         }

      }
      be.climbing=able && (!be.upright() || be.targetUp!=null);
   }

   private static @Nullable Vector3d nextSurface(WalkerCoreBlockEntity be, ServerSubLevel sub, List<LegRuntime> legs) {
      Level level = be.getLevel();
      if (level == null) {
         return null;
      } else {
         Pose3dc pose = sub.logicalPose();
         Vec3 up = new Vec3(be.surfaceUp.x, be.surfaceUp.y, be.surfaceUp.z);
         Direction facing = aerowalker.legs.LegSettings.forward(be);
         Vec3 fwd = pose.transformNormal(Vec3.atLowerCornerOf(facing.getNormal()));
         fwd = fwd.subtract(up.scale(fwd.dot(up)));
         if (fwd.lengthSqr() < 1.0E-6) {
            return null;
         } else {
            fwd = fwd.normalize();
            double reach = (double)0.0F;
            double stand = Double.MAX_VALUE;

            for(LegRuntime leg : legs) {
               reach = Math.max(reach, leg.built.chain.reach());
               stand = Math.min(stand, leg.gait().standHeight());
            }

            double scale = WalkerFrame.scaleOf(pose);
            reach *= scale;
            stand *= scale;
            Vec3 centre = pose.transformPosition(Vec3.atCenterOf(be.getBlockPos()));
            BlockHitResult wall = clip(level, sub, centre, centre.add(fwd.scale(reach * 1.1 + (double)1.0F)));
            if (wall != null) {
               Vec3 n = Vec3.atLowerCornerOf(wall.getDirection().getNormal());
               if (n.dot(fwd) < -0.7) {
                  Vec3 high = centre.add(up.scale(stand));
                  if (clip(level, sub, high, high.add(fwd.scale(reach * 1.4 + (double)1.0F))) != null) {
                     return new Vector3d(n.x, n.y, n.z);
                  }
               }

               return null;
            } else {
               double height = (double)0.0F;
               int planted = 0;
               Pose3dc framed = WalkerFrame.pose(pose, be.toSurface);
               double centreUp = framed.transformPosition(Vec3.atCenterOf(be.getBlockPos())).y;

               for(LegRuntime leg : legs) {
                  if (leg.grounded) {
                     height += centreUp - leg.anchor.y;
                     ++planted;
                  }
               }

               height = planted > 0 ? height / (double)planted * scale : stand;
               if (height < (double)0.5F) {
                  return null;
               } else {
                  Vec3 ahead = centre.add(fwd.scale(reach * 0.8));
                  if (loaded(level, ahead) && loaded(level, ahead.subtract(up.scale(height * (double)2.0F + (double)1.0F)))) {
                     if (clip(level, sub, centre, ahead) == null && clip(level, sub, ahead, ahead.subtract(up.scale(height * (double)2.0F + (double)1.0F))) == null) {
                        Vec3 below = ahead.subtract(up.scale(height + (double)1.0F));
                        if (open(level, below) && clip(level, sub, ahead, below) == null) {
                           BlockHitResult face = clip(level, sub, below, below.subtract(fwd.scale(reach * (double)1.5F)));
                           if (face == null) {
                              return null;
                           } else {
                              Vec3 n = Vec3.atLowerCornerOf(face.getDirection().getNormal());
                              return n.dot(fwd) > 0.7 ? new Vector3d(n.x, n.y, n.z) : null;
                           }
                        } else {
                           return null;
                        }
                     } else {
                        return null;
                     }
                  } else {
                     return null;
                  }
               }
            }
         }
      }
   }

   private static @Nullable BlockHitResult clip(Level level, ServerSubLevel own, Vec3 from, Vec3 to) {
      ClipContext ctx = new ClipContext(from, to, Block.COLLIDER, Fluid.NONE, CollisionContext.empty());
      if (ctx instanceof ClipContextExtension ext) {
         ext.sable$setIgnoredSubLevel(own);
      }

      BlockHitResult hit = level.clip(ctx);
      if (hit.getType() != Type.BLOCK) {
         return null;
      } else if (!hit.isInside() && open(level, from)) {
         return Sable.HELPER.getContaining(level, hit.getBlockPos()) != null ? null : hit;
      } else {
         return null;
      }
   }

   private static boolean loaded(Level level, Vec3 p) {
      return level.isLoaded(BlockPos.containing(p));
   }

   private static boolean open(Level level, Vec3 p) {
      BlockPos pos = BlockPos.containing(p);
      return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
   }

   public static void turnTo(WalkerCoreBlockEntity be, List<LegRuntime> legs, Vector3d up) {
      Quaterniondc before = new Quaterniond(be.toSurface);
      Quaterniond after = WalkerFrame.toSurface(up);
      Quaterniond delta = (new Quaterniond(after)).mul((new Quaterniond(before)).conjugate());

      for(LegRuntime leg : be.legs) {
         leg.anchor = WalkerFrame.turn(delta, leg.anchor);
         leg.swingFrom = WalkerFrame.turn(delta, leg.swingFrom);
         leg.swingTo = WalkerFrame.turn(delta, leg.swingTo);
         if (leg.takeoff != null) {
            leg.takeoff = WalkerFrame.turn(delta, leg.takeoff);
         }

         if (leg.actualFoot != null) {
            leg.actualFoot = WalkerFrame.turn(delta, leg.actualFoot);
         }

         if (leg.lastFoothold != null) {
            leg.lastFoothold = WalkerFrame.turn(delta, leg.lastFoothold);
         }
      }

      if (be.supportPoint != null) {
         be.supportPoint = WalkerFrame.turn(delta, be.supportPoint);
      }

      delta.transform(be.terrainNormal);
      delta.transform(be.targetVelocity);
      be.desiredYaw += yawIn(after, be) - yawIn(before, be);
      be.toSurface.set(after);
      be.surfaceUp.set(up).normalize();
      be.undersides = null;
   }

   private static double yawIn(Quaterniondc frame, WalkerCoreBlockEntity be) {
      if (be.hullOrientation == null) {
         return (double)0.0F;
      } else {
         Vector3d x = (new Quaterniond(frame)).mul(be.hullOrientation).transform(new Vector3d((double)1.0F, (double)0.0F, (double)0.0F));
         return Math.atan2(-x.z, x.x);
      }
   }
}
