package aerowalker.engine.client;

import aerowalker.client.PaintRender;
import aerowalker.engine.content.PilotControlsBlockEntity;
import aerowalker.engine.content.SimpleFacingBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import org.joml.Vector3f;

public class PilotControlsRenderer implements BlockEntityRenderer<PilotControlsBlockEntity> {
   private static final float MAX_ANGLE = 45.0F;
   private static final float SPEED = 5.0F;

   public void render(PilotControlsBlockEntity be, float partialTick, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
      PaintRender.begin(be);
      int own = PilotInput.keysAt(be.getBlockPos());
      float[] target = PilotControlsBlockEntity.leverTargets(own >= 0 ? own : be.keys);
      long now = System.nanoTime();
      float dt = be.lastLeverNanos == 0L ? 1.0F : Math.min(0.25F, (float)(now - be.lastLeverNanos) / 1.0E9F);
      be.lastLeverNanos = now;
      be.leftLever = approach(be.leftLever, target[0], 5.0F * dt);
      be.rightLever = approach(be.rightLever, target[1], 5.0F * dt);
      ps.pushPose();
      ModelParts.turnLikeVariant(ps, (ModelParts.variantY((Direction)be.getBlockState().getValue(SimpleFacingBlock.FACING)) + 180) % 360);
      lever(ps, buffers, light, overlay, ModelParts.LEVER_LEFT, be.leftLever);
      lever(ps, buffers, light, overlay, ModelParts.LEVER_RIGHT, be.rightLever);
      ps.popPose();
      PaintRender.end();
   }

   private static void lever(PoseStack ps, MultiBufferSource buffers, int light, int overlay, ModelResourceLocation part, float position) {
      Vector3f pivot = ModelParts.pivot(part);
      ps.pushPose();
      ps.translate(pivot.x, pivot.y, pivot.z);
      ps.mulPose(Axis.XP.rotationDegrees(position * 45.0F));
      ps.translate(-pivot.x, -pivot.y, -pivot.z);
      ModelParts.draw(ps, buffers, light, overlay, part);
      ps.popPose();
   }

   private static float approach(float from, float to, float step) {
      return from < to ? Math.min(to, from + step) : Math.max(to, from - step);
   }
}
