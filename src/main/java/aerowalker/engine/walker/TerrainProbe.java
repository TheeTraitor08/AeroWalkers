package aerowalker.engine.walker;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.mixinterface.clip_overwrite.ClipContextExtension;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jetbrains.annotations.Nullable;

public final class TerrainProbe {
   public static int SELF_HITS;
   private static final ThreadLocal<Predicate<SubLevel>> ALSO_IGNORE = new ThreadLocal<>();

   public static void withIgnored(Predicate<SubLevel> ignore, Runnable body) {
      ALSO_IGNORE.set(ignore);

      try {
         body.run();
      } finally {
         ALSO_IGNORE.remove();
      }

   }

   private TerrainProbe() {
   }

   public static @Nullable Ground downFromAbove(Level level, Vec3 from, double depth, @Nullable SubLevel ignore) {
      Ground g = down(level, from, depth, ignore);
      return g != null && g.point().y >= from.y - 0.001 ? null : g;
   }

   public static @Nullable Ground down(Level level, Vec3 from, double depth, @Nullable SubLevel ignore) {
      if (!WalkerFrame.held()) {
         return cast(level, from, from.subtract((double)0.0F, depth, (double)0.0F), ignore);
      } else {
         Ground g = cast(level, WalkerFrame.toWorld(from), WalkerFrame.toWorld(from.subtract((double)0.0F, depth, (double)0.0F)), ignore);
         return g == null ? null : new Ground(WalkerFrame.fromWorld(g.point()), WalkerFrame.fromWorldDirection(g.normal()), g.state(), g.friction());
      }
   }

   private static @Nullable Ground cast(Level level, Vec3 from, Vec3 to, @Nullable SubLevel ignore) {
      Predicate<SubLevel> alsoIgnore = (Predicate)ALSO_IGNORE.get();
      ClipContext ctx = new ClipContext(from, to, Block.COLLIDER, Boolean.TRUE.equals(aerowalker.jet.AmphibiousSupport.FLIGHT_PROBE.get())?Fluid.WATER:Fluid.NONE, CollisionContext.empty());
      if (ctx instanceof ClipContextExtension ext) {
         if (ignore != null) {
            ext.sable$setIgnoredSubLevel(ignore);
         }

         if (alsoIgnore != null) {
            ext.sable$setSubLevelIgnoring(alsoIgnore);
         }
      }

      BlockHitResult hit = level.clip(ctx);
      if (hit.getType() != Type.BLOCK) {
         return null;
      } else {
         Vec3 point = hit.getLocation();
         BlockPos pos = hit.getBlockPos();
         Vec3 normal = Vec3.atLowerCornerOf(hit.getDirection().getNormal());
         BlockState state = level.getBlockState(pos);
         if (state.getCollisionShape(level, pos).isEmpty()
             && !(Boolean.TRUE.equals(aerowalker.jet.AmphibiousSupport.FLIGHT_PROBE.get())
                  && state.getFluidState().is(FluidTags.WATER))) return null;
         SubLevel hitSub = Sable.HELPER.getContaining(level, pos);
         if (hitSub != null) {
            if (hitSub == ignore || alsoIgnore != null && alsoIgnore.test(hitSub)) {
               ++SELF_HITS;
               return null;
            }

            point = hitSub.logicalPose().transformPosition(point);
            normal = hitSub.logicalPose().transformNormal(normal);
         }

         return new Ground(point, normal, state, frictionOf(state));
      }
   }

   public static @Nullable Ground waterFlightGround(Level level, Vec3 nozzle, SubLevel hull) {
      if (!Double.isFinite(nozzle.x+nozzle.y+nozzle.z)) return null;
      var oldIgnore=ALSO_IGNORE.get();
      var oldWater=aerowalker.jet.AmphibiousSupport.FLIGHT_PROBE.get();
      ALSO_IGNORE.set(s -> true);
      aerowalker.jet.AmphibiousSupport.FLIGHT_PROBE.set(true);
      try {
         Vec3 start=nozzle.add(0,.25,0);
         BlockPos pos=BlockPos.containing(start);
         if(!level.hasChunkAt(pos)) return null;

         if(level.getFluidState(pos).is(FluidTags.WATER)) {
            while(pos.getY()<level.getMaxBuildHeight()-1 && level.getFluidState(pos.above()).is(FluidTags.WATER)) pos=pos.above();
            return new Ground(new Vec3(start.x,pos.getY()+level.getFluidState(pos).getHeight(level,pos),start.z),new Vec3(0,1,0),level.getBlockState(pos),1);
         }
         return cast(level,start,new Vec3(start.x,Math.min(start.y-1,level.getMinBuildHeight()-1),start.z),hull);
      } finally {
         if(oldIgnore==null) ALSO_IGNORE.remove(); else ALSO_IGNORE.set(oldIgnore);
         if(oldWater==null) aerowalker.jet.AmphibiousSupport.FLIGHT_PROBE.remove(); else aerowalker.jet.AmphibiousSupport.FLIGHT_PROBE.set(oldWater);
      }
   }

   public static boolean standable(Ground g) {
      if (g.normal().y < 0.64) {
         return false;
      } else {
         BlockState s = g.state();
         if (!s.getFluidState().isEmpty() && s.getFluidState().is(FluidTags.LAVA)) {
            return false;
         } else {
            return !s.is(Blocks.MAGMA_BLOCK) && !s.is(Blocks.CACTUS) && !s.is(Blocks.SWEET_BERRY_BUSH) && !s.is(BlockTags.FIRE) && !s.is(Blocks.POWDER_SNOW) && !s.is(BlockTags.CAMPFIRES);
         }
      }
   }

   public static double frictionOf(BlockState state) {
      float slip = state.getBlock().getFriction();
      return Math.max(0.08, Math.min((double)1.0F, (double)1.0F - ((double)slip - 0.6) * 2.4));
   }

   public static record Ground(Vec3 point, Vec3 normal, BlockState state, double friction) {
   }
}
