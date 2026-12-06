package aerowalker.engine.client;

import aerowalker.client.PaintRender;
import aerowalker.engine.content.LegJointBlock;
import aerowalker.engine.content.LegJointBlockEntity;
import aerowalker.legs.HingeOrientation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class LegJointRenderer implements BlockEntityRenderer<LegJointBlockEntity> {
   private static final ModelResourceLocation HINGE_BASE = part("leg_hinge_base");
   private static final ModelResourceLocation HINGE_KNUCKLE = part("leg_hinge_knuckle");
   private static final ModelResourceLocation HINGE_TIP = part("leg_hinge_tip");
   private static final ModelResourceLocation SWIVEL_BASE = part("leg_swivel_base");
   private static final ModelResourceLocation SWIVEL_KNUCKLE = part("leg_swivel_knuckle");
   private static final ModelResourceLocation SWIVEL_TIP = part("leg_swivel_tip");
   private static final ModelResourceLocation SIDED_BASE = part("leg_swivel_sided_base");
   private static final ModelResourceLocation SIDED_KNUCKLE = part("leg_swivel_sided_knuckle");
   private static final ModelResourceLocation SIDED_TIP = part("leg_swivel_sided_tip");

   public static List<ModelResourceLocation> parts() {
      return List.of(HINGE_BASE, HINGE_KNUCKLE, HINGE_TIP, SWIVEL_BASE, SWIVEL_KNUCKLE, SWIVEL_TIP, SIDED_BASE, SIDED_KNUCKLE, SIDED_TIP);
   }

   private static ModelResourceLocation part(String name) {
      return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath("aerowalker", "block/" + name));
   }

   public void render(LegJointBlockEntity be, float partialTick, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
      PaintRender.begin(be);

      for(Part part : pose(be, partialTick)) {
         draw(ps, buffers, light, overlay, part);
      }

      PaintRender.end();
   }

   public static List<Part> pose(LegJointBlockEntity be, float partialTick) {
if(aerowalker.legs.OffsetterSettings.isOffsetter(be)||be.getBlockState().getBlock() instanceof aerowalker.legs.DynamicFootBlock){org.joml.Quaternionf actual=null;if(be.child()!=null&&be.getLevel()!=null){var level=be.getLevel();var parent=dev.ryanhcode.sable.Sable.HELPER.getContaining(level,be.getBlockPos());var container=dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level);if(container!=null&&container.getSubLevel(be.child()) instanceof dev.ryanhcode.sable.sublevel.ClientSubLevel child&&!child.isRemoved()){if(parent instanceof dev.ryanhcode.sable.sublevel.ClientSubLevel)actual=bend(level,be,partialTick);else if(parent==null){var q=child.renderPose(partialTick).orientation();actual=new org.joml.Quaternionf((float)q.x(),(float)q.y(),(float)q.z(),(float)q.w());}}}return aerowalker.client.OffsetterModels.pose(be,actual);}

      Level level = be.getLevel();
      if (level != null) {
         Block var4 = be.getBlockState().getBlock();
         if (var4 instanceof LegJointBlock) {
            LegJointBlock block = (LegJointBlock)var4;
            Quaternionf var13 = bend(level, be, partialTick);
            if (be.child() == null && be.restOffset() != 0) {
               Direction f = (Direction)be.getBlockState().getValue(LegJointBlock.FACING);
               Vector3f about = block.isSwivel() ? new Vector3f((float)f.getStepX(), (float)f.getStepY(), (float)f.getStepZ()) : frame(Vec3.atLowerCornerOf(f.getOpposite().getNormal()), HingeOrientation.displayAxis(be, (Vector3f)null), f).transform(new Vector3f(1.0F, 0.0F, 0.0F));
               var13 = (new Quaternionf()).rotationAxis((float)Math.toRadians((double)be.restOffset()), about.x, about.y, about.z);
            }

            Quaternionf half = (new Quaternionf()).slerp(var13, 0.5F);
            Direction towardsChild = (Direction)be.getBlockState().getValue(LegJointBlock.FACING);
            Vector3f axis = HingeOrientation.displayAxis(be, be.axis());
            Quaternionf tip = frame(Vec3.atLowerCornerOf(towardsChild.getOpposite().getNormal()), axis, towardsChild);
            boolean swivel = block.isSwivel();
            Direction side = be.mount() != null ? be.mount() : LegJointBlock.mountSide(level, be.getBlockPos(), towardsChild);
            if (swivel && side.getAxis() != towardsChild.getAxis()) {
               Quaternionf sided = sided(side, towardsChild);
               return List.of(part(SIDED_BASE, new Quaternionf(), sided), part(SIDED_KNUCKLE, half, sided), part(SIDED_TIP, var13, sided));
            }

            Direction mount = swivel ? towardsChild.getOpposite() : side;
            Quaternionf base = frame(Vec3.atLowerCornerOf(mount.getNormal()), axis, towardsChild);
            return List.of(part(swivel ? SWIVEL_BASE : HINGE_BASE, new Quaternionf(), base), part(swivel ? SWIVEL_KNUCKLE : HINGE_KNUCKLE, half, tip), part(swivel ? SWIVEL_TIP : HINGE_TIP, var13, tip));
         }
      }

      return List.of();
   }

   private static Part part(ModelResourceLocation model, Quaternionf turn, Quaternionf facing) {
      return new Part(model, (new Quaternionf(turn)).mul(facing));
   }

   private static Quaternionf bend(Level level, LegJointBlockEntity be, float partialTick) {
      UUID childId = be.child();
      if (childId == null) {
         return new Quaternionf();
      } else {
         SubLevel parent = Sable.HELPER.getContaining(level, be.getBlockPos());
         SubLevelContainer container = SubLevelContainer.getContainer(level);
         SubLevel child = container != null ? container.getSubLevel(childId) : null;
         Pose3dc pp = renderPose(parent, partialTick);
         Pose3dc pc = renderPose(child, partialTick);
         if (pp != null && pc != null) {
            Quaterniond rel = (new Quaterniond(pp.orientation())).conjugate().mul(pc.orientation());
            return new Quaternionf((float)rel.x, (float)rel.y, (float)rel.z, (float)rel.w);
         } else {
            return new Quaternionf();
         }
      }
   }

   private static @Nullable Pose3dc renderPose(@Nullable SubLevel sub, float partialTick) {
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

   private static Quaternionf frame(Vec3 back, @Nullable Vector3f axis, Direction towardsChild) {
      Vector3f z = new Vector3f((float)back.x, (float)back.y, (float)back.z);
      Vector3f x = null;
      if (axis != null) {
         Vector3f a = (new Vector3f(axis)).sub((new Vector3f(z)).mul(axis.dot(z)));
         if (a.lengthSquared() > 1.0E-4F) {
            x = a.normalize();
         }
      }

      if (x == null) {
         Quaternionf f = facing(towardsChild);
         Vector3f fx = f.transform(new Vector3f(1.0F, 0.0F, 0.0F));
         Vector3f a = fx.sub((new Vector3f(z)).mul(fx.dot(z)));
         x = a.lengthSquared() > 1.0E-4F ? a.normalize() : f.transform(new Vector3f(0.0F, 1.0F, 0.0F)).cross(z).normalize();
      }

      Vector3f y = (new Vector3f(z)).cross(x);
      return (new Quaternionf()).setFromNormalized(new Matrix3f(x, y, z));
   }

   private static Quaternionf sided(Direction mount, Direction towardsChild) {
      Vector3f z = new Vector3f((float)mount.getStepX(), (float)mount.getStepY(), (float)mount.getStepZ());
      Vector3f y = new Vector3f((float)(-towardsChild.getStepX()), (float)(-towardsChild.getStepY()), (float)(-towardsChild.getStepZ()));
      Vector3f x = (new Vector3f(y)).cross(z);
      return (new Quaternionf()).setFromNormalized(new Matrix3f(x, y, z));
   }

   private static Quaternionf facing(Direction d) {
      short var10000;
      switch (d) {
         case UP -> var10000 = 270;
         case DOWN -> var10000 = 90;
         default -> var10000 = 0;
      }

      int x = var10000;
      switch (d) {
         case SOUTH -> var10000 = 180;
         case EAST -> var10000 = 90;
         case WEST -> var10000 = 270;
         default -> var10000 = 0;
      }

      int y = var10000;
      return (new Quaternionf()).rotateYXZ((float)Math.toRadians((double)(-y)), (float)Math.toRadians((double)(-x)), 0.0F);
   }

   private static void draw(PoseStack ps, MultiBufferSource buffers, int light, int overlay, Part part) {
      Minecraft mc = Minecraft.getInstance();
      BakedModel model = mc.getModelManager().getModel(part.model());
      RenderType type = Sheets.cutoutBlockSheet();
      ps.pushPose();
      ps.translate((double)0.5F, (double)0.5F, (double)0.5F);
      ps.mulPose(part.rotation());
      ps.translate((double)-0.5F, (double)-0.5F, (double)-0.5F);
      mc.getBlockRenderer().getModelRenderer().renderModel(ps.last(), buffers.getBuffer(type), (BlockState)null, model, PaintRender.r(), PaintRender.g(), PaintRender.b(), light, overlay, ModelData.EMPTY, type);
      ps.popPose();
   }

   public static record Part(ModelResourceLocation model, Quaternionf rotation) {
   }
}
