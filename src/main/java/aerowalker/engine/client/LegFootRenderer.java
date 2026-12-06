package aerowalker.engine.client;

import aerowalker.client.PaintRender;
import aerowalker.engine.content.JetFootBlock;
import aerowalker.engine.content.LegFootBlock;
import aerowalker.engine.walker.TerrainProbe;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

public class LegFootRenderer implements BlockEntityRenderer<LegFootBlock.LegFootBlockEntity> {
   private static final double HOLD = 1.3;
   private static final double FADE = (double)2.0F;

   private static boolean firing(LegFootBlock.LegFootBlockEntity be) {
      return be.jetPower > 0.0F || be.jetPowerOld > 0.0F || (Boolean)be.getBlockState().getOptionalValue(JetFootBlock.LIT).orElse(false);
   }

   public AABB getRenderBoundingBox(LegFootBlock.LegFootBlockEntity be) {
      return firing(be) ? AABB.INFINITE : new AABB(be.getBlockPos());
   }

   public boolean shouldRenderOffScreen(LegFootBlock.LegFootBlockEntity be) {
      return firing(be);
   }

   public void render(LegFootBlock.LegFootBlockEntity be, float partialTick, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
      aerowalker.client.AmphibiousModels.ACTIVE.set(be.getBlockState().getBlock() instanceof aerowalker.legs.AmphibiousFootBlock);aerowalker.client.WaterJetModels.ACTIVE.set(aerowalker.jet.AmphibiousSupport.isWaterproof(be));aerowalker.client.IonModels.ACTIVE.set(aerowalker.ElectricDrive.ion(be));
      try {
      PaintRender.begin(be);
      Level level = be.getLevel();
      if (level == null) {
         PaintRender.end();
      } else {
         boolean orientedJet=be.getBlockState().getBlock() instanceof JetFootBlock && aerowalker.JetOrientation.direction(be.getBlockState())!=net.minecraft.core.Direction.DOWN;
         Vector3f pivot = orientedJet?new Vector3f(.5F,.5F,.5F):ModelParts.pivot(ModelParts.FOOT_SOLE);
         Quaternionf target = new Quaternionf();
         SubLevel sub = Sable.HELPER.getContaining(level, be.getBlockPos());
         Pose3dc legPose = null;
         if (sub instanceof ClientSubLevel) {
            ClientSubLevel client = (ClientSubLevel)sub;
            if (!client.isRemoved()) {
               Pose3dc pose = client.renderPose(partialTick);
               legPose = pose;
               if (be.probedAt != level.getGameTime()) {
                  be.probedAt = level.getGameTime();
                  Vec3 from = pose.transformPosition(Vec3.atLowerCornerOf(be.getBlockPos()).add((double)pivot.x, (double)pivot.y, (double)pivot.z));
                  TerrainProbe.Ground g = TerrainProbe.down(level, from, (double)2.5F, sub);
                  be.groundNormal = g != null ? g.normal() : null;
                  be.groundDistance = g != null ? from.y - g.point().y : Double.MAX_VALUE;
               }

               if (be.groundNormal != null && be.groundDistance < (double)2.0F) {
                  Vector3d n = pose.orientation().transformInverse(new Vector3d(be.groundNormal.x, be.groundNormal.y, be.groundNormal.z));
                  Quaternionf flat = (new Quaternionf()).rotationTo(0.0F, 1.0F, 0.0F, (float)n.x, (float)n.y, (float)n.z);
                  float hold = (float)Math.max((double)0.0F, Math.min((double)1.0F, ((double)2.0F - be.groundDistance) / 0.7));
                  target.slerp(flat, hold);
               }
            }
         }

         long now = System.nanoTime();
         float dt = be.lastFrameNanos == 0L ? 1.0F : Math.min(0.25F, (float)(now - be.lastFrameNanos) / 1.0E9F);
         be.lastFrameNanos = now;
         orientNozzle(be.sole,target,1.0F-(float)Math.exp(-15.0F*dt),be);
         ps.pushPose();
         ps.translate(pivot.x, pivot.y, pivot.z);
         ps.mulPose(be.sole);
         ps.translate(-pivot.x, -pivot.y, -pivot.z);
         Block var17 = be.getBlockState().getBlock();
         LegFootBlock.Kind var10000;
         if (var17 instanceof LegFootBlock) {
            LegFootBlock f = (LegFootBlock)var17;
            var10000 = f.kind;
         } else {
            var10000 = LegFootBlock.Kind.NORMAL;
         }

         LegFootBlock.Kind kind = var10000;
         ModelResourceLocation var10004;
         switch (kind) {
            case JET -> var10004 = ModelParts.JET_SOLE;
            case CLIMB -> var10004 = ModelParts.CLIMB_SOLE;
            default -> var10004 = ModelParts.FOOT_SOLE;
         }

         ModelParts.draw(ps, buffers, light, overlay, var10004);
         boolean jet = kind == LegFootBlock.Kind.JET;
         if (legPose != null && jet && firing(be)) {
            Vector3f n = (new Vector3f(0.5F, 0.0F, 0.5F)).sub(pivot);
            be.sole.transform(n).add(pivot);
            Vec3 nozzle = legPose.transformPosition(Vec3.atLowerCornerOf(be.getBlockPos()).add((double)n.x, (double)n.y, (double)n.z));
            Vector3f down = be.sole.transform(new Vector3f(0.0F, -1.0F, 0.0F));
            Vec3 axis = legPose.transformNormal(new Vec3((double)down.x, (double)down.y, (double)down.z));
            JetFlame.render(be, nozzle, axis, partialTick, ps, buffers);
         }

         if (jet) {
            JetEngineModel.drawDoors(ps, buffers, light, overlay, be.jetPower(partialTick));
         }

         ps.popPose();
         if (kind == LegFootBlock.Kind.CLIMB) {
            SpikeModel.draw(ps, buffers, light, overlay, be.spikeTime(partialTick));
         }

         PaintRender.end();
      }

      } finally {aerowalker.client.AmphibiousModels.ACTIVE.remove();aerowalker.client.WaterJetModels.ACTIVE.remove();aerowalker.client.IonModels.ACTIVE.remove();}
   }

 private Quaternionf orientNozzle(Quaternionf current,org.joml.Quaternionfc target,float alpha,LegFootBlock.LegFootBlockEntity e){
  if(!(e.getBlockState().getBlock() instanceof JetFootBlock)||e.getLevel()==null)return current.slerp(target,alpha);
  var dir=aerowalker.JetOrientation.direction(e.getBlockState());
  if(dir!=net.minecraft.core.Direction.DOWN){var q=aerowalker.JetOrientation.rotation(dir);return current.set((float)q.x,(float)q.y,(float)q.z,(float)q.w);}
  var sub=Sable.HELPER.getContaining(e.getLevel(),e.getBlockPos());boolean hull=sub==null;
  if(sub instanceof ClientSubLevel h){outer:for(var holder:h.getPlot().getLoadedChunks())for(var be:holder.getChunk().getBlockEntities().values())if(be instanceof aerowalker.engine.content.WalkerCoreBlockEntity){hull=true;break outer;}}

  if(!hull)return current.slerp(target,alpha);
  return current.identity();
 }
}
