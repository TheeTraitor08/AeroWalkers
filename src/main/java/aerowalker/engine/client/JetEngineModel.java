package aerowalker.engine.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;

public final class JetEngineModel {

   private JetEngineModel() {
   }

   public static void drawDoors(PoseStack ps, MultiBufferSource buffers, int light, int overlay, float open) {

  float v=Math.max(0,Math.min(1,open));float eased=v*v*(3-2*v);float angle=5f+17.5f*eased;

  for(int i=0;i<4;i++){float sx=(i==0||i==1)?-1:1,sz=(i==0||i==3)?-1:1;double x=.5+.375*sx,z=.5+.375*sz;ps.pushPose();ps.translate(x,.5,z);ps.mulPose(new org.joml.Quaternionf().rotationAxis((float)Math.toRadians(angle),-.70710678f*sz,0,.70710678f*sx));ps.translate(-x,-.5,-z);ModelParts.draw(ps,buffers,light,overlay,aerowalker.client.WaterJetModels.corner(i));ps.popPose();}

   }

   public static void drawEngine(PoseStack ps, MultiBufferSource buffers, int light, int overlay, float open) {
      ModelParts.draw(ps, buffers, light, overlay, ModelParts.JET_STATIC);
      ModelParts.draw(ps, buffers, light, overlay, ModelParts.JET_SOLE);
      drawDoors(ps, buffers, light, overlay, open);
   }


}
