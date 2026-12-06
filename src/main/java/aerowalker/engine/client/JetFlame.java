package aerowalker.engine.client;

import aerowalker.engine.content.JetSource;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.RenderType.CompositeState;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public final class JetFlame {
   private static final float PX = 0.0625F;
   private static final float[][] BOXES = new float[][]{{7.0F, 15.0F, 0.83F, 0.0F}, {5.5F, 22.0F, 1.07F, 2.1F}, {4.0F, 29.0F, 1.31F, 4.4F}};
   private static final RenderType GLOW;

   private JetFlame() {
   }

   public static <T extends BlockEntity & JetSource> void render(T be, Vec3 nozzle, Vec3 axis, float partialTick, PoseStack ps, MultiBufferSource buffers) {
      boolean wide=aerowalker.jet.AmphibiousSupport.isWaterproof(be);var state=be.getLevel()==null?be.getBlockState():be.getLevel().getBlockState(be.getBlockPos());int color=aerowalker.ElectricDrive.ion(be)?0x87cfff:aerowalker.FuelColors.exhaust(state.hasProperty(aerowalker.FuelColors.FLAME)?state.getValue(aerowalker.FuelColors.FLAME):0,wide);

      Level level = be.getLevel();
      if (level != null) {
         float power = ((JetSource)be).jetPower(partialTick);
         if (!(power <= 0.0F)) {
            float time = (float)(level.getGameTime() % 100000L) + partialTick;
            ps.pushPose();
            ps.translate((double)0.5F, (double)0.0F, (double)0.5F);
            Matrix4f m = ps.last().pose();
            VertexConsumer vc = buffers.getBuffer(GLOW);
            float grow = power * power * (3.0F - 2.0F * power);

            for(float[] box : BOXES) {
               float stretch = (float)((double)1.5F * Math.sin((double)(time * box[2] + box[3])) + (double)0.5F * Math.sin((double)(time * box[2]) * 2.3 + (double)box[3] * 1.7));
               float half = box[0] * 0.0625F * (0.6F + 0.4F * grow);
               float length = (box[1] + stretch) * 0.0625F * grow;
               box(m,vc,wide?half*1.35f:half,length,0.95F*grow,color);
            }

            ps.popPose();
            JetGlow.keep(be.getBlockPos(), nozzle.add(axis.scale((double)1.0F)), level.getGameTime(), time, grow);
         }
      }
   }

   private static void box(Matrix4f m, VertexConsumer vc, float half, float length, float alpha, int color) {
      float x0 = -half;
      float z0 = -half;
      float y0 = -length;
      float y1 = 0.0F;
      float rt = 1.0F;
      float gt = 0.5F;
      float bt = 0.08F;
      float rb = 1.0F;
      float gb = 0.32F;
      float bb = 0.02F;
      quad(m, vc, x0, 0.0F, z0, x0, 0.0F, half, half, 0.0F, half, half, 0.0F, z0, 1.0F, 0.5F, 0.08F, alpha, 1.0F, 0.5F, 0.08F, alpha,color);
      side(m, vc, x0, z0, half, z0, y0, 0.0F, 1.0F, 0.5F, 0.08F, 1.0F, 0.32F, 0.02F, alpha,color);
      side(m, vc, half, half, x0, half, y0, 0.0F, 1.0F, 0.5F, 0.08F, 1.0F, 0.32F, 0.02F, alpha,color);
      side(m, vc, x0, half, x0, z0, y0, 0.0F, 1.0F, 0.5F, 0.08F, 1.0F, 0.32F, 0.02F, alpha,color);
      side(m, vc, half, z0, half, half, y0, 0.0F, 1.0F, 0.5F, 0.08F, 1.0F, 0.32F, 0.02F, alpha,color);
   }

   private static void side(Matrix4f m, VertexConsumer vc, float xa, float za, float xb, float zb, float y0, float y1, float rt, float gt, float bt, float rb, float gb, float bb, float alpha, int color) {
      vc.addVertex(m, xa, y1, za).setColor(tint(rt,gt,bt,color,16),tint(rt,gt,bt,color,8),tint(rt,gt,bt,color,0),alpha);
      vc.addVertex(m, xb, y1, zb).setColor(tint(rt,gt,bt,color,16),tint(rt,gt,bt,color,8),tint(rt,gt,bt,color,0),alpha);
      vc.addVertex(m, xb, y0, zb).setColor(tint(rb,gb,bb,color,16),tint(rb,gb,bb,color,8),tint(rb,gb,bb,color,0),0.0F);
      vc.addVertex(m, xa, y0, za).setColor(tint(rb,gb,bb,color,16),tint(rb,gb,bb,color,8),tint(rb,gb,bb,color,0),0.0F);
   }

   private static void quad(Matrix4f m, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3, float r, float g, float b, float a, float r2, float g2, float b2, float a2, int color) {
      vc.addVertex(m, x0, y0, z0).setColor(tint(r,g,b,color,16),tint(r,g,b,color,8),tint(r,g,b,color,0),a);
      vc.addVertex(m, x1, y1, z1).setColor(tint(r,g,b,color,16),tint(r,g,b,color,8),tint(r,g,b,color,0),a);
      vc.addVertex(m, x2, y2, z2).setColor(tint(r2,g2,b2,color,16),tint(r2,g2,b2,color,8),tint(r2,g2,b2,color,0),a2);
      vc.addVertex(m, x3, y3, z3).setColor(tint(r2,g2,b2,color,16),tint(r2,g2,b2,color,8),tint(r2,g2,b2,color,0),a2);
   }

   static {
      GLOW = RenderType.create("aerowalker:jet_flame", DefaultVertexFormat.POSITION_COLOR, Mode.QUADS, 1024, false, true, CompositeState.builder().setShaderState(RenderStateShard.RENDERTYPE_LIGHTNING_SHADER).setTransparencyState(RenderStateShard.LIGHTNING_TRANSPARENCY).setWriteMaskState(RenderStateShard.COLOR_WRITE).setCullState(RenderStateShard.NO_CULL).setOutputState(RenderStateShard.TRANSLUCENT_TARGET).createCompositeState(false));
   }

 private static float tint(float r,float g,float b,int rgb,int shift){float light=Math.max(r,Math.max(g,b)),white=Math.min(r,Math.min(g,b))*.75f;return light*((rgb>>shift)&255)/255f*(1-white)+white;}
}
