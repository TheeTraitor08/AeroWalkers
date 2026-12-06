package aerowalker.linkage;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class WinchChain {
   private static final int SUBSTEPS = 2;
   private static final int ITERATIONS = 10;
   private static final double NODE_SPACING = (double)0.5F;
   private static final double RADIUS = 0.08;
   private Vec3[] points;
   private Vec3[] previous;

   void tick(ServerLevel level, Vec3 winch, Vec3 connector, double length) {
      double span = winch.distanceTo(connector);
      int segments = span >= length - 0.015 ? 1 : (int)Math.ceil(length / (double)0.5F);
      if (this.points == null || this.points.length != segments + 1) {
         this.resize(winch, connector, segments);
      }

      double segmentLength = length / (double)segments;

      for(int substep = 1; substep <= 2; ++substep) {
         this.points[0] = this.previous[0].lerp(winch, (double)substep / (double)2.0F);
         this.points[segments] = this.previous[segments].lerp(connector, (double)substep / (double)2.0F);

         for(int i = 1; i < segments; ++i) {
            Vec3 point = this.points[i];
            this.points[i] = point.add(point.subtract(this.previous[i]).scale(0.965)).add((double)0.0F, -0.007, (double)0.0F);
            this.previous[i] = point;
         }

         for(int pass = 0; pass < 10; ++pass) {
            for(int i = 0; i < segments; ++i) {
               int a = (pass & 1) == 0 ? i : segments - i - 1;
               this.constrain(a, segmentLength, segments);
            }
         }

         for(int i = 1; i < segments; ++i) {
            this.resolveTerrain(level, i);
         }
      }

      this.previous[0] = winch;
      this.previous[segments] = connector;
   }

   private void resize(Vec3 winch, Vec3 connector, int segments) {
      Vec3[] next = new Vec3[segments + 1];
      Vec3[] history = new Vec3[next.length];

      for(int i = 0; i <= segments; ++i) {
         double t = (double)i / (double)segments;
         next[i] = this.points == null ? winch.lerp(connector, t) : sample(this.points, t);
         history[i] = this.previous == null ? next[i] : sample(this.previous, t);
      }

      this.points = next;
      this.previous = history;
   }

   private static Vec3 sample(Vec3[] positions, double fraction) {
      double index = fraction * (double)(positions.length - 1);
      int left = Math.min((int)index, positions.length - 2);
      return positions[left].lerp(positions[left + 1], index - (double)left);
   }

   private void constrain(int a, double rest, int segments) {
      int b = a + 1;
      Vec3 delta = this.points[b].subtract(this.points[a]);
      double length = delta.length();
      if (!(length < 1.0E-6)) {
         double movable = a != 0 && b != segments ? (double)2.0F : (double)1.0F;
         Vec3 correction = delta.scale((length - rest) / (length * movable));
         if (a > 0) {
            this.points[a] = this.points[a].add(correction);
         }

         if (b < segments) {
            this.points[b] = this.points[b].subtract(correction);
         }

      }
   }

   private void resolveTerrain(ServerLevel level, int index) {
      Vec3 point = this.points[index];
      BlockPos block = BlockPos.containing(point.add((double)0.0F, -0.08, (double)0.0F));
      if (level.hasChunkAt(block)) {
         BlockState state = level.getBlockState(block);
         if (!state.isAir()) {
            for(AABB box : state.getCollisionShape(level, block).toAabbs()) {
               AABB bounds = box.move(block).inflate(0.08);
               if (bounds.contains(point) && this.previous[index].y >= bounds.minY) {
                  this.points[index] = new Vec3(point.x, bounds.maxY, point.z);
                  return;
               }
            }

         }
      }
   }

   List<Vec3> interiorPoints() {
      return List.of(this.points).subList(1, this.points.length - 1);
   }

   List<Vec3> shape() {
      int last = this.points.length - 1;
      List<Vec3> offsets = new ArrayList<>(last - 1);

      for(int i = 1; i < last; ++i) {
         offsets.add(this.points[i].subtract(this.points[0].lerp(this.points[last], (double)i / (double)last)));
      }

      return offsets;
   }
}
