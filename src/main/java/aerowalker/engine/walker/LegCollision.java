package aerowalker.engine.walker;

import dev.ryanhcode.sable.companion.math.Pose3dc;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class LegCollision {
   public static final double RADIUS = 0.3;

   private LegCollision() {
   }

   public static List<Vec3> joints(LegRuntime leg, Pose3dc pose, BlockPos core, Vec3 footWorld) {
      Vec3 t = pose.transformPositionInverse(footWorld).subtract(Vec3.atLowerCornerOf(core));
      double[] angles = (double[])leg.built.angles.clone();
      if(leg.built.dynamicFoot()&&!leg.arm) aerowalker.legs.DynamicFeet.preview(leg,pose,core,footWorld,angles);
      else leg.built.chain.solveContinuous(new double[]{t.x, t.y, t.z}, angles, 12, .08);
      List<Vec3> out = new ArrayList<>();

      for(double[] p : leg.built.chain.forward(angles, (double[][])null)) {
         out.add(pose.transformPosition(Vec3.atLowerCornerOf(core).add(p[0], p[1], p[2])));
      }

      if(leg.built.dynamicFoot()&&!leg.arm&&!out.isEmpty())out.set(out.size()-1,footWorld);
      return out;
   }

   public static boolean hitsBlocks(Level level,List<Vec3> joints){return hitsBlocks(level,joints,false);}
   public static boolean hitsBlocks(Level level, List<Vec3> joints,boolean ignoreLeaves) {
      int last = joints.size()-1;
      for(int i=0;i<last;i++) {
         Vec3 a=joints.get(i),b=joints.get(i+1);
         double length=a.distanceTo(b);
         if(length<.05)continue;
         int samples=Math.max(2,(int)Math.ceil(length/.20));
         for(int k=1;k<samples;k++) {
            double t=(double)k/samples;

            if(i==last-1 && (1-t)*length<.10)continue;
            if(solidAt(level,WalkerFrame.toWorld(a.lerp(b,t)),ignoreLeaves))return true;
         }
      }

      return false;
   }

   private static boolean solidAt(Level level, Vec3 p,boolean ignoreLeaves) {
      BlockPos pos = BlockPos.containing(p);
      BlockState state = level.getBlockState(pos);
      if (state.isAir()||ignoreLeaves&&GroundLimbSafety.naturalLeaves(level,pos,state)) {
         return false;
      } else {
         VoxelShape shape = state.getCollisionShape(level, pos);
         if (shape.isEmpty()) {
            return false;
         } else {
            Vec3 local = p.subtract((double)pos.getX(), (double)pos.getY(), (double)pos.getZ());

            for(AABB box : shape.toAabbs()) {
               if (box.deflate(.005).contains(local)) {
                  return true;
               }
            }

            return false;
         }
      }
   }

   public static double distance(List<Vec3> a, List<Vec3> b) {
      double min = Double.MAX_VALUE;

      for(int i = 1; i < a.size() - 1; ++i) {
         for(int j = 1; j < b.size() - 1; ++j) {
            min = Math.min(min, segmentDistance((Vec3)a.get(i), (Vec3)a.get(i + 1), (Vec3)b.get(j), (Vec3)b.get(j + 1)));
         }
      }

      return min;
   }

   private static Vec3 closestOnSegment(Vec3 a, Vec3 b, Vec3 p) {
      Vec3 ab = b.subtract(a);
      double len2 = ab.lengthSqr();
      double t = len2 == (double)0.0F ? (double)0.0F : Math.max((double)0.0F, Math.min((double)1.0F, p.subtract(a).dot(ab) / len2));
      return a.add(ab.scale(t));
   }

   private static double segmentDistance(Vec3 p1, Vec3 q1, Vec3 p2, Vec3 q2) {
      double min = Double.MAX_VALUE;

      for(int i = 0; i <= 4; ++i) {
         Vec3 p = p1.lerp(q1, (double)i / (double)4.0F);
         min = Math.min(min, p.distanceTo(closestOnSegment(p2, q2, p)));
      }

      return min;
   }
}
