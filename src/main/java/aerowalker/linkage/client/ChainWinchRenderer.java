package aerowalker.linkage.client;

import aerowalker.linkage.ChainWinchBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.resources.ResourceLocation;

public final class ChainWinchRenderer extends KineticBlockEntityRenderer<ChainWinchBlock.Winch> {
   static final ModelResourceLocation DRUM = ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath("aerowalker", "block/chain_drum"));

   public ChainWinchRenderer(BlockEntityRendererProvider.Context context) {
      super(context);
   }

   protected void renderSafe(ChainWinchBlock.Winch winch, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
      Direction.Axis axis = getRotationAxisOf(winch);
      float angle = getAngleForBe(winch, winch.getBlockPos(), axis);
      pose.pushPose();
      pose.translate((double)0.5F, (double)0.5F, (double)0.5F);
      if (axis == Axis.Y) {
         pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(90.0F));
      }

      pose.mulPose(com.mojang.math.Axis.ZP.rotation(angle));
      pose.translate((double)-0.5F, (double)-0.5F, (double)-0.5F);
      Minecraft mc = Minecraft.getInstance();
      mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(RenderType.solid()), winch.getBlockState(), mc.getModelManager().getModel(DRUM), 1.0F, 1.0F, 1.0F, light, overlay);
      pose.popPose();
   }
}
