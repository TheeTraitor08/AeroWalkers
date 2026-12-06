package aerowalker.engine.client;

import aerowalker.engine.ModContent;
import aerowalker.engine.content.PilotControlsBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class RemoteControllerRenderer extends BlockEntityWithoutLevelRenderer {
   public static final ResourceLocation ITEM = ResourceLocation.fromNamespaceAndPath("aerowalker", "item/remote_pilot_controller");
   private static final ModelResourceLocation BASE = part("base");
   private static final ModelResourceLocation LEFT = part("left");
   private static final ModelResourceLocation RIGHT = part("right");
   private static final Vector3f LEVER_PIVOT = new Vector3f(8.0F, 0.0F, 8.0F);
   private static final float MAX_ANGLE = 22.5F;
   private static final float LEVER_SPEED = 5.0F;
   private static final float RAISE_RATE = 9.0F;
   private static final float[] raised = new float[2];
   private static final float[] leftLever = new float[2];
   private static final float[] rightLever = new float[2];
   private static final long[] lastNanos = new long[2];
   private static final Map<String, PanelLevers> PANEL_LEVERS = new HashMap<>();

   public RemoteControllerRenderer() {
      super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
   }

   public static List<ModelResourceLocation> parts() {
      return List.of(BASE, LEFT, RIGHT);
   }

   private static ModelResourceLocation part(String name) {
      return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath("aerowalker", "item/remote_pilot_controller_" + name));
   }

   public static void wrap(ModelEvent.ModifyBakingResult event) {
      ModelResourceLocation id = ModelResourceLocation.inventory(ResourceLocation.fromNamespaceAndPath("aerowalker", "remote_pilot_controller"));
      BakedModel model = (BakedModel)event.getModels().get(id);
      if (model != null) {
         event.getModels().put(id, new BakedModelWrapper<BakedModel>(model) {
            public BakedModel applyTransform(ItemDisplayContext context, PoseStack ps, boolean leftHand) {
               return (BakedModel)(context.firstPerson() ? this : super.applyTransform(context, ps, leftHand));
            }
         });
      }
   }

   public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
      Minecraft mc = Minecraft.getInstance();
      ps.pushPose();
      float left = 0.0F;
      float right = 0.0F;
      if (context.firstPerson() && mc.player != null) {
         boolean leftArm = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
         int i = leftArm ? 1 : 0;
         int keys = PilotInput.remoteKeys(leftArm ? HumanoidArm.LEFT : HumanoidArm.RIGHT);
         long now = System.nanoTime();
         float dt = lastNanos[i] == 0L ? 0.0F : Math.min(0.25F, (float)(now - lastNanos[i]) / 1.0E9F);
         lastNanos[i] = now;
         float[] var10000 = raised;
         var10000[i] += ((keys >= 0 ? 1.0F : 0.0F) - raised[i]) * (1.0F - (float)Math.exp((double)(-9.0F * dt)));
         float[] target = PilotControlsBlockEntity.leverTargets(PilotInput.remoteLevers(leftArm ? HumanoidArm.LEFT : HumanoidArm.RIGHT));
         leftLever[i] = approach(leftLever[i], target[0], 5.0F * dt);
         rightLever[i] = approach(rightLever[i], target[1], 5.0F * dt);
         left = leftLever[i];
         right = rightLever[i];
         ps.translate((double)0.5F, (double)0.5F, (double)0.5F);
         applyHeld(mc.getItemRenderer().getModel(stack, (Level)null, (LivingEntity)null, 0), leftArm, raised[i], ps);
         ps.translate((double)-0.5F, (double)-0.5F, (double)-0.5F);
      }

      draw(stack, ps, buffers, light, overlay, left, right);
      ps.popPose();
   }

   private static void applyHeld(BakedModel model, boolean leftArm, float t, PoseStack ps) {
      ItemTransform held = model.getTransforms().firstPersonLeftHand;
      ItemTransform steering = model.getTransforms().firstPersonRightHand;
      float s = leftArm ? -1.0F : 1.0F;
      Vector3f move = (new Vector3f(held.translation)).lerp(steering.translation, t);
      Vector3f size = (new Vector3f(held.scale)).lerp(steering.scale, t);
      Quaternionf turn = rotation(held, leftArm).slerp(rotation(steering, leftArm), t);
      ps.translate(s * move.x, move.y, move.z);
      ps.mulPose(turn);
      ps.scale(size.x, size.y, size.z);
   }

   private static Quaternionf rotation(ItemTransform transform, boolean leftArm) {
      float s = leftArm ? -1.0F : 1.0F;
      return (new Quaternionf()).rotationXYZ((float)Math.toRadians((double)transform.rotation.x), (float)Math.toRadians((double)(s * transform.rotation.y)), (float)Math.toRadians((double)(s * transform.rotation.z)));
   }

   public static void drawOnPanel(String key, int keys, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
      PanelLevers lever = (PanelLevers)PANEL_LEVERS.computeIfAbsent(key, (k) -> new PanelLevers());
      long now = System.nanoTime();
      float dt = lever.nanos == 0L ? 0.0F : Math.min(0.25F, (float)(now - lever.nanos) / 1.0E9F);
      lever.nanos = now;
      float[] target = PilotControlsBlockEntity.leverTargets(keys);
      lever.left = approach(lever.left, target[0], 5.0F * dt);
      lever.right = approach(lever.right, target[1], 5.0F * dt);
      ps.pushPose();
      ps.translate(0.3125F, 0.0F, 0.1875F);
      ps.mulPose(Axis.YP.rotationDegrees(180.0F));
      ps.translate(-0.5F, 0.0F, -0.5F);
      draw(new ItemStack((ItemLike)ModContent.REMOTE_CONTROLLER.get()), ps, buffers, light, overlay, lever.left, lever.right);
      ps.popPose();
   }

   private static void draw(ItemStack stack, PoseStack ps, MultiBufferSource buffers, int light, int overlay, float left, float right) {
      part(stack, BASE, ps, buffers, light, overlay, 0.0F);
      part(stack, LEFT, ps, buffers, light, overlay, left);
      part(stack, RIGHT, ps, buffers, light, overlay, right);
   }

   private static void part(ItemStack stack, ModelResourceLocation part, PoseStack ps, MultiBufferSource buffers, int light, int overlay, float lever) {
      BakedModel model = Minecraft.getInstance().getModelManager().getModel(part);
      ps.pushPose();
      if (lever != 0.0F) {
         ps.translate(LEVER_PIVOT.x / 16.0F, LEVER_PIVOT.y / 16.0F, LEVER_PIVOT.z / 16.0F);
         ps.mulPose(Axis.XP.rotationDegrees(-lever * 22.5F));
         ps.translate(-LEVER_PIVOT.x / 16.0F, -LEVER_PIVOT.y / 16.0F, -LEVER_PIVOT.z / 16.0F);
      }

      Minecraft.getInstance().getItemRenderer().renderModelLists(model, stack, light, overlay, ps, ItemRenderer.getFoilBufferDirect(buffers, Sheets.cutoutBlockSheet(), true, stack.hasFoil()));
      ps.popPose();
   }

   private static float approach(float from, float to, float step) {
      return from < to ? Math.min(to, from + step) : Math.max(to, from - step);
   }

   private static final class PanelLevers {
      float left;
      float right;
      long nanos;
   }
}
