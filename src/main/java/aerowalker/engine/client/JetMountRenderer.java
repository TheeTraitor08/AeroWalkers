package aerowalker.engine.client;

import aerowalker.client.PaintRender;
import aerowalker.engine.content.JetMountBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public class JetMountRenderer implements BlockEntityRenderer<JetMountBlockEntity> {
   public void render(JetMountBlockEntity be, float partialTick, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
      aerowalker.client.IonModels.ACTIVE.set(aerowalker.ElectricDrive.ion(be));
      try {
      PaintRender.begin(be);
      if (be.attachment() != JetMountBlockEntity.Attachment.NONE && be.getLevel() != null) {
         Matrix4f m = be.shownTransform(be.getBlockState(), partialTick);
         ps.pushPose();
         ps.mulPose(m);
         if (be.hasSpike()) {
            ModelParts.draw(ps, buffers, light, overlay, ModelParts.CLIMB_STATIC);
            ModelParts.draw(ps, buffers, light, overlay, ModelParts.CLIMB_SOLE);
            SpikeModel.draw(ps, buffers, light, overlay, be.spikeTimeOld + (be.spikeTime - be.spikeTimeOld) * partialTick);
            ps.popPose();
            PaintRender.end();
         } else {
            float power = be.jetPower(partialTick);
            JetEngineModel.drawEngine(ps, buffers, light, overlay, power);
            if (power > 0.0F) {
               Pose3dc pose = pose(be, partialTick);
               Vec3 nozzle = be.nozzlePlot();
               Vec3 axis = be.nozzleAxis();
               JetFlame.render(be, pose != null ? pose.transformPosition(nozzle) : nozzle, pose != null ? pose.transformNormal(axis) : axis, partialTick, ps, buffers);
            }

            ps.popPose();
            PaintRender.end();
         }
      } else {
         PaintRender.end();
      }

      } finally {aerowalker.client.IonModels.ACTIVE.remove();}
   }

   private static Pose3dc pose(JetMountBlockEntity be, float partialTick) {
      SubLevel sub = Sable.HELPER.getContaining(be.getLevel(), be.getBlockPos());
      Pose3dc var10000;
      if (sub instanceof ClientSubLevel client) {
         if (!client.isRemoved()) {
            var10000 = client.renderPose(partialTick);
            return var10000;
         }
      }

      var10000 = null;
      return var10000;
   }

   public AABB getRenderBoundingBox(JetMountBlockEntity be) {
      return (new AABB(be.getBlockPos())).inflate(!be.firing() && !(be.jetPower > 0.0F) ? (double)1.5F : (double)3.0F);
   }
}
