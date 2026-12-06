package aerowalker.engine.client;

import aerowalker.client.PaintRender;
import aerowalker.engine.content.WalkerCoreBlock;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3dc;
import org.joml.Vector3f;

public class WalkerCoreRenderer implements BlockEntityRenderer<WalkerCoreBlockEntity> {
   private static final float HANDLE_TILT = 53.35F;

   public void render(WalkerCoreBlockEntity be, float partialTick, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {

  if(!be.isCalcifer()){
  aerowalker.client.WalkingDirectionArrow.draw(be,ps,buffers);
  for(var d:Direction.values()){int t=aerowalker.CorePorts.type(be,d);if(t==0)continue;ps.pushPose();ps.translate(.5,.5,.5);ps.mulPose(d.getRotation());ps.translate(-.5,-.5,-.5);ModelParts.draw(ps,buffers,light,overlay,t==1?aerowalker.client.IonModels.FLUID_PORT:aerowalker.client.IonModels.FE_PORT);ps.popPose();}
 }

      if(be.isCalcifer()) {

         if(be.getLevel()==null)return;
         long t=be.getLevel().getGameTime();
         ps.pushPose();
         ModelParts.turnLikeVariant(ps,ModelParts.variantY(be.getBlockState().getValue(WalkerCoreBlock.FACING)));
         PaintRender.end();
         ModelParts.draw(ps,buffers,light,overlay,ModelParts.calcifer((int)Math.floorMod(t/2,8),(int)Math.floorMod(t/20,4)));
         ps.popPose();
         return;
      }
      PaintRender.begin(be);
      Level level = be.getLevel();
      if (level == null) {
         PaintRender.end();
      } else {
         this.renderShaft(be, ps, buffers, light, overlay);
         this.renderHandles(be, ps, buffers, light, overlay);
         PaintRender.end();
      }
   }

   private void renderShaft(WalkerCoreBlockEntity be, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
      Direction facing = (Direction)be.getBlockState().getValue(WalkerCoreBlock.FACING);
      Direction.Axis axis = facing.getAxis();
      float angle = KineticBlockEntityRenderer.getAngleForBe(be, be.getBlockPos(), axis);
      Direction positive = Direction.get(AxisDirection.POSITIVE, axis);
      ps.pushPose();
      ps.translate((double)0.5F, (double)0.5F, (double)0.5F);
      ps.mulPose((new Quaternionf()).rotationAxis(angle, (float)positive.getStepX(), (float)positive.getStepY(), (float)positive.getStepZ()));
      ps.translate((double)-0.5F, (double)-0.5F, (double)-0.5F);
      ModelParts.turnLikeVariant(ps, ModelParts.variantY(facing));
      ModelParts.draw(ps, buffers, light, overlay, ModelParts.CORE_SHAFT);
      ps.popPose();
   }

   private void renderHandles(WalkerCoreBlockEntity be, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
      Vector3f pivot = ModelParts.pivot(ModelParts.CORE_HANDLES);
      ps.pushPose();
      ModelParts.turnLikeVariant(ps, ModelParts.variantY((Direction)be.getBlockState().getValue(WalkerCoreBlock.FACING)));
      ps.translate(pivot.x, pivot.y, pivot.z);
      ps.mulPose(Axis.XP.rotationDegrees(53.35F));
      ps.translate(-pivot.x, -pivot.y, -pivot.z);
      ModelParts.draw(ps, buffers, light, overlay, ModelParts.CORE_HANDLES);
      ps.popPose();
   }

   public boolean shouldRenderOffScreen(WalkerCoreBlockEntity be) {
      return true;
   }

   public int getViewDistance() {
      return 160;
   }

   public AABB getRenderBoundingBox(WalkerCoreBlockEntity be) {
      return AABB.INFINITE;
   }
}
