package aerowalker.engine.client.ponder;

import aerowalker.engine.ModContent;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

public final class WalkerScenes {
   private WalkerScenes() {
   }

   public static void walkerCore(SceneBuilder builder, SceneBuildingUtil util) {
      CreateSceneBuilder scene = new CreateSceneBuilder(builder);
      scene.title("walker_core", "Building a walker");
      scene.configureBasePlate(0, 0, 7);
      scene.world().showSection(util.select().layer(0), Direction.UP);
      scene.idle(10);
      BlockPos core = util.grid().at(3, 5, 3);
      BlockPos motor = util.grid().at(3, 5, 2);
      scene.world().showSection(util.select().fromTo(2, 4, 2, 4, 4, 4), Direction.DOWN);
      scene.idle(10);
      scene.world().showSection(util.select().position(core), Direction.DOWN);
      scene.idle(10);
      scene.overlay().showText(80).attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(core)).text("The Walker Core is the heart of a walker: place it on the hull you have built");
      scene.idle(90);
      scene.world().showSection(util.select().fromTo(2, 3, 2, 4, 3, 4), Direction.DOWN);
      scene.idle(10);
      scene.world().showSection(util.select().fromTo(2, 1, 2, 4, 2, 4), Direction.DOWN);
      scene.idle(10);
      scene.overlay().showText(90).attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(util.grid().at(2, 2, 2), Direction.WEST)).text("Hang legs off the hull with Leg Hinges or Leg Swivels, build them from any blocks and end each in a Leg Foot");
      scene.idle(100);
      scene.world().showSection(util.select().position(motor), Direction.SOUTH);
      scene.idle(10);
      scene.world().setKineticSpeed(util.select().fromTo(motor, core), 16.0F);
      scene.effects().indicateSuccess(core);
      scene.overlay().showText(90).attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(motor, Direction.NORTH)).text("The core needs rotation on its front face: without it the legs hold the hull up, but it does not walk");
      scene.idle(100);
      scene.overlay().showControls(util.vector().topOf(core), Pointing.DOWN, 60).rightClick();
      scene.idle(10);
      scene.overlay().showText(70).attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(core)).text("Right-click the core with an empty hand to assemble the walker");
      scene.idle(80);
      scene.overlay().showText(80).placeNearTarget().pointAt(util.vector().topOf(core)).text("Once assembled, right-click it again to park it: the hull settles down and the walker stays put");
      scene.idle(90);
      scene.markAsFinished();
   }

   public static void gears(SceneBuilder builder, SceneBuildingUtil util) {
      CreateSceneBuilder scene = new CreateSceneBuilder(builder);
      scene.title("walker_gears", "Gears, RPM and stress");
      scene.configureBasePlate(0, 0, 5);
      scene.world().showSection(util.select().layer(0), Direction.UP);
      scene.idle(10);
      BlockPos core = util.grid().at(2, 1, 2);
      Selection kinetic = util.select().fromTo(1, 1, 2, 2, 1, 2);
      scene.world().showSection(kinetic, Direction.DOWN);
      scene.world().setKineticSpeed(kinetic, 0.0F);
      scene.idle(15);
      scene.overlay().showText(90).attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(core)).text("A walker has five gears, shifted with the mouse wheel - but only as high as its shaft turns fast enough for");
      scene.idle(100);
      scene.world().setKineticSpeed(kinetic, 16.0F);
      scene.overlay().showText(60).attachKeyFrame().colored(PonderPalette.MEDIUM).placeNearTarget().pointAt(util.vector().topOf(core)).text("At 16 RPM it drives the first two gears");
      scene.idle(70);
      scene.world().setKineticSpeed(kinetic, 64.0F);
      scene.overlay().showText(60).colored(PonderPalette.MEDIUM).placeNearTarget().pointAt(util.vector().topOf(core)).text("32 RPM unlocks the third, 64 RPM the fourth");
      scene.idle(70);
      scene.world().setKineticSpeed(kinetic, 128.0F);
      scene.overlay().showText(60).colored(PonderPalette.FAST).placeNearTarget().pointAt(util.vector().topOf(core)).text("From 128 RPM it can use all five");
      scene.idle(70);
      scene.overlay().showText(110).attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(core)).text("The stress on the shaft grows with the walker's weight and with what it does: higher gears, flying and holding on to walls cost the most");
      scene.idle(120);
      scene.markAsFinished();
   }

   public static void legJoints(SceneBuilder builder, SceneBuildingUtil util) {
      CreateSceneBuilder scene = new CreateSceneBuilder(builder);
      scene.title("leg_joints", "Building legs");
      scene.configureBasePlate(0, 0, 5);
      scene.world().showSection(util.select().layer(0), Direction.UP);
      scene.idle(10);
      BlockPos swivel = util.grid().at(1, 4, 2);
      BlockPos hip = util.grid().at(1, 3, 2);
      BlockPos knee = util.grid().at(3, 3, 2);
      scene.world().showSection(util.select().fromTo(0, 5, 1, 1, 5, 3), Direction.DOWN);
      scene.idle(10);
      scene.world().showSection(util.select().position(swivel), Direction.DOWN);
      scene.idle(10);
      scene.overlay().showText(80).attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(swivel, Direction.WEST)).text("A leg starts at the hull with a joint; every joint points at the next part of the leg");
      scene.idle(90);
      ElementLink<WorldSectionElement> leg = scene.world().showIndependentSection(util.select().fromTo(1, 1, 2, 3, 3, 2), Direction.DOWN);
      scene.idle(20);
      scene.world().configureCenterOfRotation(leg, util.vector().centerOf(swivel));
      scene.overlay().showText(90).attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(swivel, Direction.WEST)).text("A Leg Swivel turns everything beyond it about the way it faces: under the hull it swings the leg sideways");
      scene.idle(10);
      scene.world().rotateSection(leg, (double)0.0F, (double)35.0F, (double)0.0F, 20);
      scene.idle(30);
      scene.world().rotateSection(leg, (double)0.0F, (double)-35.0F, (double)0.0F, 20);
      scene.idle(50);
      scene.world().configureCenterOfRotation(leg, util.vector().centerOf(hip));
      scene.overlay().showText(90).attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(hip, Direction.NORTH)).text("A Leg Hinge bends the next part in one plane, as hips and knees do");
      scene.idle(10);
      scene.world().rotateSection(leg, (double)0.0F, (double)0.0F, (double)20.0F, 20);
      scene.idle(30);
      scene.world().rotateSection(leg, (double)0.0F, (double)0.0F, (double)-20.0F, 20);
      scene.idle(50);
      scene.overlay().showText(90).attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(knee, Direction.NORTH)).text("Between the joints build the leg from any blocks, and end it with a foot");
      scene.idle(100);
      scene.overlay().showControls(util.vector().blockSurface(hip, Direction.NORTH),net.createmod.catnip.math.Pointing.DOWN,70).rightClick().withItem(new net.minecraft.world.item.ItemStack(aerowalker.ControlsMod.LIMB_TUNER.get()));
      scene.overlay().showText(90).attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(hip, Direction.NORTH)).text("The value panel on a joint's side sets the chain to Arm: an arm keeps its pose and swings along, but does not walk");
      scene.idle(100);
      scene.overlay().showControls(util.vector().blockSurface(knee, Direction.NORTH), Pointing.DOWN, 70).rightClick().whileSneaking();
      scene.overlay().showText(100).attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(knee, Direction.NORTH)).text("Shift + right-click a joint with an empty hand to lock it to the part it hangs from: blocks built next to it later will not join it or take it over");
      scene.idle(110);
      scene.markAsFinished();
   }

   public static void feet(SceneBuilder builder, SceneBuildingUtil util) {
      CreateSceneBuilder scene = new CreateSceneBuilder(builder);
      scene.title("walker_feet", "Feet: walking, flying and climbing");
      scene.configureBasePlate(0, 0, 5);
      scene.world().showSection(util.select().layer(0), Direction.UP);
      scene.idle(10);
      scene.world().showSection(util.select().fromTo(0, 2, 2, 4, 4, 3), Direction.DOWN);
      scene.idle(10);
      BlockPos plain = util.grid().at(0, 1, 2);
      BlockPos jet = util.grid().at(2, 1, 2);
      BlockPos climbing = util.grid().at(4, 1, 2);
      BlockPos core = util.grid().at(2, 5, 2);
      BlockPos tank = util.grid().at(2, 5, 3);
      scene.world().showSection(util.select().position(plain), Direction.DOWN);
      scene.idle(10);
      scene.overlay().showText(80).attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(plain, Direction.WEST)).text("Every leg ends in a foot: the walker stands and steps on its feet. The Leg Foot grips well and does nothing more");
      scene.idle(90);
      scene.world().showSection(util.select().position(jet), Direction.DOWN);
      scene.idle(10);
      scene.overlay().showText(90).attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(jet, Direction.NORTH)).text("Jet Foot: with them on at least half of its legs, G lifts the walker off and it flies");
      scene.idle(100);
      scene.world().showSection(util.select().position(core), Direction.DOWN);
      scene.idle(5);
      scene.world().showSection(util.select().position(tank), Direction.DOWN);
      scene.idle(10);
      scene.world().modifyBlockEntity(tank, FluidTankBlockEntity.class, (be) -> be.getTankInventory().fill(new FluidStack(Fluids.LAVA, 8000), FluidAction.EXECUTE));
      scene.overlay().showText(100).attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(tank, Direction.WEST)).text("The jets burn lava: pump it into the Walker Core through pipes (any face but the shaft's), or put a Fluid Tank of it against the core's back. Hovering burns a little, the faster it flies the more");
      scene.idle(110);
      scene.overlay().showText(80).colored(PonderPalette.RED).placeNearTarget().pointAt(util.vector().blockSurface(jet, Direction.NORTH)).text("Water puts the jets out at once: the walker drops, and G starts them again only once the Jet Feet are out of it");
      scene.idle(90);
      scene.world().showSection(util.select().position(climbing), Direction.DOWN);
      scene.idle(10);
      scene.overlay().showText(100).attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(climbing, Direction.EAST)).text("Spiked Foot: with them on at least half of its legs the walker walks up walls and across ceilings; G pulls the spikes in and lets them out");
      scene.idle(110);
      scene.overlay().showText(90).placeNearTarget().pointAt(util.vector().topOf(core)).text("Spikes and jets put extra stress on the core's shaft, and both let go when the rotation stops");
      scene.idle(100);
      scene.markAsFinished();
   }

   public static void pilotControls(SceneBuilder builder, SceneBuildingUtil util) {
      CreateSceneBuilder scene = new CreateSceneBuilder(builder);
      scene.title("pilot_controls", "Piloting a walker");
      scene.configureBasePlate(0, 0, 5);
      scene.world().showSection(util.select().layer(0), Direction.UP);
      scene.idle(10);
      scene.world().showSection(util.select().fromTo(1, 1, 1, 3, 1, 3), Direction.DOWN);
      scene.idle(5);
      BlockPos core = util.grid().at(2, 2, 1);
      BlockPos controls = util.grid().at(2, 2, 2);
      scene.world().showSection(util.select().position(core), Direction.DOWN);
      scene.world().showSection(util.select().position(2, 2, 3), Direction.DOWN);
      scene.idle(10);
      scene.world().showSection(util.select().position(controls), Direction.DOWN);
      scene.idle(10);
      scene.overlay().showControls(util.vector().topOf(controls), Pointing.DOWN, 50).rightClick();
      scene.overlay().showText(80).attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(controls)).text("Place the Pilot Controls on the walker and right-click them to take the controls");
      scene.idle(90);
      scene.overlay().showText(140).attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(controls)).text("W/S drive, A/D turn, the mouse wheel shifts gears, Space charges a jump, Ctrl gallops, X/Z raise and lower the hull, Alt and the mouse lean it (Tab: turn it instead), G flies or lets go of walls. Shift leaves");
      scene.idle(150);
      scene.overlay().showControls(util.vector().topOf(controls), Pointing.DOWN, 50).rightClick().whileSneaking();
      scene.overlay().showText(100).attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(controls)).text("Shift + right-click opens their menu: right click, left click, Q and E can power Redstone Link frequencies while piloting");
      scene.idle(110);
      scene.overlay().showText(110).attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(controls)).text("Hold 1 to 4 to move a limb by hand: the arms first, if the walker has any, then the legs from the front. It lifts; the mouse raises and lowers it and swings it forward and back");
      scene.idle(120);
      scene.overlay().showControls(util.vector().topOf(core), Pointing.DOWN, 50).rightClick().withItem(new ItemStack((ItemLike)ModContent.PILOT_CONTROLS_ITEM.get()));
      scene.overlay().showText(100).attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(core)).text("Right-click a Walker Core with the controls in hand to link them: placed anywhere, they steer that walker from afar");
      scene.idle(110);
      scene.markAsFinished();
   }
}
