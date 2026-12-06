package aerowalker.engine.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.model.ModelResourceLocation;

public final class SpikeModel {
   public static final float LENGTH = 0.5F;
   private static final float PX = 0.0625F;
   private static final float[] P0 = new float[]{8.0F, 3.0F, 11.0F};
   private static final float[] P1 = new float[]{8.0F, 11.0F, 13.0F};
   private static final float[] P2 = new float[]{8.0F, 11.0F, 13.0F};
   private static final float[] P3 = new float[]{8.0F, 9.025F, 15.0F};

   private SpikeModel() {
   }

   public static void draw(PoseStack ps, MultiBufferSource buffers, int light, int overlay, float t) {
      float a0 = key(t, 0.0F, 0.20833F, 0.0F, 22.5F);
      float a1 = key(t, 0.20833F, 0.375F, 0.0F, -10.0F);
      float a2 = key(t, 0.0F, 0.375F, 0.0F, -12.5F);
      float drop = key(t, 0.375F, 0.5F, 0.0F, -7.0F);

      for(int side = 0; side < 4; ++side) {
         ps.pushPose();
         ps.translate((double)0.5F, (double)0.0F, (double)0.5F);
         ps.mulPose(Axis.YP.rotationDegrees((float)(90 * side)));
         ps.translate((double)-0.5F, (double)0.0F, (double)-0.5F);
         bone(ps, P0, a0);
         ModelParts.draw(ps, buffers, light, overlay, ModelParts.SPIKE[0]);
         bone(ps, P1, a1);
         ModelParts.draw(ps, buffers, light, overlay, ModelParts.SPIKE[1]);
         bone(ps, P2, a2);
         ModelParts.draw(ps, buffers, light, overlay, ModelParts.SPIKE[2]);
         ps.translate(0.0F, drop * 0.0625F, 0.0F);
         ModelParts.draw(ps, buffers, light, overlay, ModelParts.SPIKE[3]);
         ps.popPose();
      }

   }

   private static void bone(PoseStack ps, float[] pivot, float degrees) {
      ps.translate(pivot[0] * 0.0625F, pivot[1] * 0.0625F, pivot[2] * 0.0625F);
      ps.mulPose(Axis.XP.rotationDegrees(degrees));
      ps.translate(-pivot[0] * 0.0625F, -pivot[1] * 0.0625F, -pivot[2] * 0.0625F);
   }

   private static float key(float t, float t0, float t1, float from, float to) {
      if (t <= t0) {
         return from;
      } else if (t >= t1) {
         return to;
      } else {
         float f = (t - t0) / (t1 - t0);
         return from + (to - from) * f * f * (3.0F - 2.0F * f);
      }
   }

   static ModelResourceLocation[] parts() {
      return ModelParts.SPIKE;
   }
}
