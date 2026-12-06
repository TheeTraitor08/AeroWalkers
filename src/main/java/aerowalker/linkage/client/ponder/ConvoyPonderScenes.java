package aerowalker.linkage.client.ponder;

import com.simibubi.create.AllItems;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.InputElementBuilder;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class ConvoyPonderScenes {
   private static final BlockPos REAR = new BlockPos(4, 3, 6);
   private static final BlockPos FRONT = new BlockPos(8, 3, 6);
   private static final BlockPos PILOT = new BlockPos(2, 4, 6);
   private static final Vec3 REAR_CHAIN;
   private static final Vec3 FRONT_CHAIN;

   private ConvoyPonderScenes() {
   }

   static void chain(SceneBuilder builder, SceneBuildingUtil util) {
      CreateSceneBuilder scene = start(builder, "link_walkers");
      scene.world().showSection(util.select().fromTo(0, 1, 4, 3, 4, 8), Direction.DOWN);
      scene.world().showSection(util.select().fromTo(9, 1, 4, 12, 4, 8), Direction.DOWN);
      scene.idle(24);
      scene.world().showSection(util.select().position(REAR), Direction.WEST);
      outline(scene, util, REAR, PonderPalette.BLUE);
      caption(scene, REAR, "mount_winch", 80);
      scene.world().showSection(util.select().position(FRONT), Direction.EAST);
      outline(scene, util, FRONT, PonderPalette.MEDIUM);
      caption(scene, FRONT, "mount_connector", 100);
      ItemStack chain = new ItemStack(Items.CHAIN);
      click(scene, REAR, chain, false);
      scene.overlay().showLine(PonderPalette.MEDIUM, REAR_CHAIN, REAR_CHAIN.lerp(FRONT_CHAIN, 0.6), 85);
      caption(scene, REAR, "start_chain", 85);
      click(scene, FRONT, chain, false);
      scene.overlay().showLine(PonderPalette.GREEN, REAR_CHAIN, FRONT_CHAIN, 32);
      scene.idle(24);
      scene.world().showSection(util.select().fromTo(5, 3, 6, 7, 3, 6), Direction.WEST);
      caption(scene, FRONT, "finish_chain", 105);
      outline(scene, util, PILOT, PonderPalette.BLUE);
      caption(scene, PILOT, "pilot_leader", 90);
      click(scene, FRONT, AllItems.WRENCH.asStack(), true);
      caption(scene, FRONT, "disconnect_chain", 95);
      scene.world().hideSection(util.select().fromTo(5, 3, 6, 7, 3, 6), Direction.DOWN);
      scene.markAsFinished();
   }

   static void winch(SceneBuilder builder, SceneBuildingUtil util) {
      CreateSceneBuilder scene = start(builder, "reel_chain");
      scene.world().showSection(util.select().fromTo(0, 1, 4, 7, 4, 8).substract(util.select().position(REAR.above())), Direction.DOWN);
      ElementLink<WorldSectionElement> trailer = scene.world().showIndependentSection(util.select().fromTo(8, 1, 4, 12, 4, 8), Direction.DOWN);
      scene.idle(24);
      scene.world().showSection(util.select().position(REAR.above()), Direction.DOWN);
      outline(scene, util, REAR.above(), PonderPalette.BLUE);
      caption(scene, REAR.above(), "shaft_drive", 110);
      click(scene, REAR.above(), ItemStack.EMPTY, false);
      scene.world().setKineticSpeed(util.select().fromTo(REAR, REAR.above()), 64.0F);
      scene.world().hideSection(util.select().fromTo(5, 3, 6, 7, 3, 6), Direction.DOWN);
      Vec3 lowLeft = REAR_CHAIN.lerp(FRONT_CHAIN, 0.32).add((double)0.0F, -0.65, (double)0.0F);
      Vec3 lowRight = REAR_CHAIN.lerp(FRONT_CHAIN, 0.67).add((double)0.0F, -0.65, (double)0.0F);
      scene.overlay().showLine(PonderPalette.WHITE, REAR_CHAIN, lowLeft, 95);
      scene.overlay().showLine(PonderPalette.WHITE, lowLeft, lowRight, 95);
      scene.overlay().showLine(PonderPalette.WHITE, lowRight, FRONT_CHAIN, 95);
      caption(scene, REAR, "pay_out", 95);
      scene.world().setKineticSpeed(util.select().fromTo(REAR, REAR.above()), -64.0F);
      click(scene, REAR.above(), ItemStack.EMPTY, true);
      showCaption(scene, REAR, "reel_in", 100);
      scene.overlay().showLine(PonderPalette.WHITE, REAR_CHAIN, FRONT_CHAIN, 22);
      scene.idle(22);
      scene.world().moveSection(trailer, new Vec3((double)-2.0F, (double)0.0F, (double)0.0F), 44);
      scene.idle(44);
      scene.overlay().showLine(PonderPalette.WHITE, REAR_CHAIN, FRONT_CHAIN.add((double)-2.0F, (double)0.0F, (double)0.0F), 95);
      scene.world().setKineticSpeed(util.select().fromTo(REAR, REAR.above()), 0.0F);
      scene.idle(34);
      click(scene, REAR, ItemStack.EMPTY, false);
      caption(scene, REAR, "read_length", 125);
      scene.markAsFinished();
   }

   static void wireless(SceneBuilder builder, SceneBuildingUtil util) {
      CreateSceneBuilder scene = start(builder, "wireless_gap");
      scene.world().showSection(util.select().fromTo(0, 1, 4, 4, 4, 8), Direction.DOWN);
      ElementLink<WorldSectionElement> trailer = scene.world().showIndependentSection(util.select().fromTo(8, 1, 4, 12, 4, 8), Direction.DOWN);
      scene.idle(24);
      ItemStack wrench = AllItems.WRENCH.asStack();
      click(scene, REAR, wrench, false);
      outline(scene, util, REAR, PonderPalette.BLUE);
      caption(scene, REAR, "select_wireless_leader", 110);
      click(scene, FRONT, wrench, false);
      outline(scene, util, FRONT, PonderPalette.MEDIUM);
      caption(scene, FRONT, "link_wireless_trailer", 75);
      Vec3 rear = Vec3.atCenterOf(REAR).add(0.07, (double)0.0F, (double)0.0F);
      Vec3 front = Vec3.atCenterOf(FRONT).add(-0.07, (double)0.0F, (double)0.0F);
      scene.overlay().showLine(PonderPalette.GREEN, rear, front, 100);
      caption(scene, FRONT, "reveal_wireless", 100);
      scene.overlay().showControls(Vec3.atCenterOf(FRONT).add((double)0.0F, 0.45, (double)0.0F), Pointing.DOWN, 45).withItem(wrench);
      scene.overlay().showCenteredScrollInput(FRONT, Direction.UP, 55);
      showCaption(scene, FRONT, "scroll_wireless", 105);
      scene.world().moveSection(trailer, new Vec3((double)1.0F, (double)0.0F, (double)0.0F), 35);
      scene.idle(35);
      scene.overlay().showLine(PonderPalette.GREEN, rear, front.add((double)1.0F, (double)0.0F, (double)0.0F), 70);
      scene.idle(70);
      caption(scene, REAR, "wireless_range", 110);
      scene.markAsFinished();
   }

   static void pivot(SceneBuilder builder, SceneBuildingUtil util) {
      CreateSceneBuilder scene = start(builder, "steering_pivot");
      ElementLink<WorldSectionElement> body = scene.world().showIndependentSection(util.select().fromTo(4, 1, 4, 8, 4, 8), Direction.DOWN);
      BlockPos controller = new BlockPos(6, 4, 7);
      BlockPos hitch = new BlockPos(8, 3, 6);
      BlockPos proposed = new BlockPos(9, 3, 6);
      scene.idle(24);
      outline(scene, util, controller, PonderPalette.BLUE);
      click(scene, controller, ItemStack.EMPTY, false);
      caption(scene, controller, "open_pivot", 110);
      scene.overlay().showLine(PonderPalette.BLUE, Vec3.atCenterOf(hitch), Vec3.atCenterOf(proposed), 100);
      caption(scene, proposed, "recommend_pivot", 115);
      Vec3 rotationCenter = Vec3.atCenterOf(proposed);
      scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, proposed, (new AABB(rotationCenter, rotationCenter)).inflate(0.18), 90);
      showCaption(scene, proposed, "select_pivot", 90);
      scene.world().configureCenterOfRotation(body, rotationCenter);
      scene.world().rotateSection(body, (double)0.0F, (double)-40.0F, (double)0.0F, 60);
      scene.idle(95);
      caption(scene, controller, "reset_pivot", 90);
      scene.markAsFinished();
   }

   private static CreateSceneBuilder start(SceneBuilder builder, String id) {
      CreateSceneBuilder scene = new CreateSceneBuilder(builder);
      scene.title(id, ConvoyPonderText.get(id + ".header"));
      scene.configureBasePlate(0, 0, 13);
      scene.scaleSceneView(0.68F);
      scene.setSceneOffsetY(-0.85F);
      scene.showBasePlate();
      scene.idle(10);
      return scene;
   }

   private static void caption(CreateSceneBuilder scene, BlockPos pos, String text, int duration) {
      showCaption(scene, pos, text, duration);
      scene.idle(duration + 7);
   }

   private static void showCaption(CreateSceneBuilder scene, BlockPos pos, String text, int duration) {
      scene.overlay().showText(duration).sharedText(text).pointAt(Vec3.atBottomCenterOf(pos.above())).placeNearTarget().attachKeyFrame();
   }

   private static void outline(CreateSceneBuilder scene, SceneBuildingUtil util, BlockPos pos, PonderPalette color) {
      scene.overlay().showOutline(color, pos, util.select().position(pos), 75);
   }

   private static void click(CreateSceneBuilder scene, BlockPos pos, ItemStack item, boolean sneak) {
      InputElementBuilder control = scene.overlay().showControls(Vec3.atBottomCenterOf(pos.above()), Pointing.DOWN, 45).rightClick();
      if (!item.isEmpty()) {
         control.withItem(item);
      }

      if (sneak) {
         control.whileSneaking();
      }

   }

   static {
      REAR_CHAIN = Vec3.atCenterOf(REAR).add(0.44, (double)0.0F, (double)0.0F);
      FRONT_CHAIN = Vec3.atCenterOf(FRONT).add(-0.22, (double)0.0F, (double)0.0F);
   }
}
