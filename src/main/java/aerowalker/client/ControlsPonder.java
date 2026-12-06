package aerowalker.client;
import net.createmod.ponder.api.registration.*;
import net.createmod.ponder.api.scene.*;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.catnip.math.Pointing;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import aerowalker.ControlsMod;
import aerowalker.engine.ModContent;
import aerowalker.engine.content.LegJointBlock;
import aerowalker.engine.content.LegJointBlockEntity;
import aerowalker.engine.content.SpikedFootBlock;
import aerowalker.power.PowerNodeBlock;
import aerowalker.legs.MachineSettings;
import net.minecraft.world.phys.Vec3;
public final class ControlsPonder implements PonderPlugin {
 public String getModId(){return "aerowalker";}
 private static ResourceLocation id(String path){return ResourceLocation.fromNamespaceAndPath("aerowalker",path);}
 public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper){
  helper.forComponents(id("kinetic_stabilizer")).addStoryBoard("controls",ControlsPonder::stabilizer);
  helper.forComponents(id("redstone_walker_controller")).addStoryBoard("controls",ControlsPonder::controller);
  helper.forComponents(id("water_jet_foot")).addStoryBoard("controls",ControlsPonder::water);
  helper.forComponents(id("coal_generator"),id("fe_connector"),id("copper_spool")).addStoryBoard("controls",ControlsPonder::electric);
  helper.forComponents(id("dynamic_offsetter")).addStoryBoard("controls",ControlsPonder::offsetter);
  helper.forComponents(id("tuner")).addStoryBoard("controls",ControlsPonder::tuner);
  helper.forComponents(id("transformer")).addStoryBoard("controls",ControlsPonder::transformer);
  helper.forComponents(id("sequenced_animator")).addStoryBoard("controls",ControlsPonder::animator);
  helper.forComponents(id("amphibious_foot")).addStoryBoard("controls",ControlsPonder::amphibious);
 }
 private static BlockPos p(int x,int y,int z){return new BlockPos(x,y,z);}
 private static Vec3 top(BlockPos pos){return Vec3.atBottomCenterOf(pos.above());}
 private static void demo(SceneBuilder s,SceneBuildingUtil u,String key,String title){s.title(key,title);s.configureBasePlate(0,0,7);s.scaleSceneView(.85f);s.showBasePlate();s.world().setBlocks(u.select().layersFrom(1),Blocks.AIR.defaultBlockState(),false);s.idle(10);}
 private static void place(SceneBuilder s,SceneBuildingUtil u,BlockPos pos,BlockState state){s.world().setBlock(pos,state,false);s.world().showSection(u.select().position(pos),Direction.DOWN);s.idle(12);}
 private static void caption(SceneBuilder s,String text,BlockPos pos){s.overlay().showText(115).text(text).pointAt(top(pos)).placeNearTarget().attachKeyFrame();s.idle(125);}
 private static void click(SceneBuilder s,BlockPos pos,ItemStack item){s.overlay().showControls(top(pos),Pointing.DOWN,60).rightClick().withItem(item);}
 private static void outline(SceneBuilder s,SceneBuildingUtil u,BlockPos pos){s.overlay().showOutline(PonderPalette.BLUE,pos,u.select().position(pos),95);}
 private static void wire(SceneBuilder s,BlockPos a,BlockPos b,int ticks){s.overlay().showLine(PonderPalette.MEDIUM,top(a).add(0,-.55,0),top(b).add(0,-.55,0),ticks);}
 private static void electric(SceneBuilder s,SceneBuildingUtil u){
  demo(s,u,"fe_network","Electrical networks");
  var burner=p(1,1,3);var transformer=p(3,1,3);var core=p(5,1,3);var a=burner.above();var b=transformer.above();var c=core.above();
  place(s,u,burner,ControlsMod.GENERATOR.get().defaultBlockState().setValue(PowerNodeBlock.FACING,Direction.NORTH));click(s,burner,new ItemStack(Items.COAL));
  caption(s,"Right-click the FE Burner with fuel. Shift-right-click inserts as much as fits. It generates 40 FE/t.",burner);
  s.world().modifyBlock(burner,state->state.setValue(PowerNodeBlock.LIT,true),false);s.effects().indicateSuccess(burner);
  caption(s,"The FE Burner takes in fuel to produce FE.",burner);
  place(s,u,core,ModContent.WALKER_CORE.get().defaultBlockState());place(s,u,a,ControlsMod.FE_CONNECTOR.get().defaultBlockState());place(s,u,c,ControlsMod.FE_CONNECTOR.get().defaultBlockState());
  caption(s,"Place a connector against the Burner and another against the Walker Core.",a);
  click(s,a,new ItemStack(ControlsMod.COPPER_SPOOL.get()));
  caption(s,"Right-click the first connector with a Copper Spool.",a);
  click(s,c,new ItemStack(ControlsMod.COPPER_SPOOL.get()));wire(s,a,c,130);s.effects().indicateSuccess(c);
  caption(s,"Connect a second terminal within 12 blocks. Each connection uses one spool.",c);
  place(s,u,transformer,ControlsMod.TRANSFORMER.get().defaultBlockState());place(s,u,b,ControlsMod.FE_CONNECTOR.get().defaultBlockState());click(s,a,new ItemStack(ControlsMod.COPPER_SPOOL.get()));s.idle(16);click(s,b,new ItemStack(ControlsMod.COPPER_SPOOL.get()));wire(s,a,c,130);wire(s,a,b,130);
  caption(s,"Use a Transformer to connect machines from other mods.",b);
  wire(s,a,c,130);wire(s,a,b,130);s.overlay().showControls(top(a),Pointing.DOWN,60).rightClick().whileSneaking().withItem(new ItemStack(ControlsMod.COPPER_SPOOL.get()));
  caption(s,"Sneak-right-click a connector with the spool to remove its links.",a);
  s.effects().indicateSuccess(a);
  caption(s,"Connect the Burner to a machine to supply power.",burner);
  s.markAsFinished();
 }
 private static void stabilizer(SceneBuilder s,SceneBuildingUtil u){
  demo(s,u,"stabilizer","Powered stabilization");
  var gyro=p(3,1,3);var shaft=p(2,1,3);var second=p(4,1,4);var motor=p(1,1,3);
  place(s,u,gyro,ControlsMod.STABILIZER.get().defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS,Direction.Axis.X));
  caption(s,"A Kinetic Stabilizer corrects rotation around its shaft axis.",gyro);
  place(s,u,shaft,com.simibubi.create.AllBlocks.SHAFT.get().defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS,Direction.Axis.X));place(s,u,motor,com.simibubi.create.AllBlocks.CREATIVE_MOTOR.get().defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING,Direction.EAST));var create=new com.simibubi.create.foundation.ponder.CreateSceneBuilder(s);create.world().setKineticSpeed(u.select().fromTo(1,1,3,3,1,3),64);
  caption(s,"Supply kinetic rotation. Higher RPM increases the available correction strength.",shaft);
  place(s,u,second,ControlsMod.STABILIZER.get().defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS,Direction.Axis.Z));
  caption(s,"Use perpendicular horizontal axes for pitch and roll. A vertical axis can assist yaw.",second);
  click(s,gyro,new ItemStack(ControlsMod.LIMB_TUNER.get()));
  caption(s,"Use the Tuner to adjust strength and responsiveness.",gyro);
  s.markAsFinished();
 }
 private static void controller(SceneBuilder s,SceneBuildingUtil u){
  demo(s,u,"controller","Analog redstone piloting");
  var controller=p(3,1,3);var core=p(3,1,2);var signal=p(3,1,4);
  place(s,u,core,ModContent.WALKER_CORE.get().defaultBlockState());place(s,u,controller,ControlsMod.CONTROLLER.get().defaultBlockState());
  caption(s,"Install a Redstone Controller on the same assembled walker as its Walker Core.",controller);
  click(s,controller,new ItemStack(ControlsMod.LIMB_TUNER.get()));
  caption(s,"Use the Tuner to assign an action and maximum signal to each face. Front follows the configured walking direction.",controller);
  place(s,u,signal,Blocks.REDSTONE_BLOCK.defaultBlockState());s.effects().indicateRedstone(controller);
  caption(s,"By default front and back control throttle, and left and right control turning. Opposing inputs subtract.",controller);
  s.world().setBlock(signal,Blocks.AIR.defaultBlockState(),false);place(s,u,controller.above(),Blocks.REDSTONE_BLOCK.defaultBlockState());s.effects().indicateRedstone(controller);
  caption(s,"Assign height or jump to an input in the Tuner.",controller);
  s.markAsFinished();
 }
 private static void water(SceneBuilder s,SceneBuildingUtil u){
  demo(s,u,"water_jets","Water Jet Feet");
  var foot=p(3,2,3);var core=p(3,4,3);
  place(s,u,foot,ControlsMod.WATER_JET.get().defaultBlockState());
  caption(s,"Water Jet Feet are sealed jet feet that can operate over water.",foot);
  place(s,u,foot.above(),ModContent.LEG_HINGE.get().defaultBlockState().setValue(LegJointBlock.FACING,Direction.DOWN));place(s,u,core,ModContent.WALKER_CORE.get().defaultBlockState());
  caption(s,"Attach them to walker limbs, supply kinetic power and compatible fluid fuel to the Walker Core.",core);
  s.world().setBlocks(u.select().fromTo(1,1,1,5,1,5),Blocks.WATER.defaultBlockState(),false);s.world().showSection(u.select().layer(1),Direction.UP);s.idle(15);
  caption(s,"Enable flight from Pilot Controls.",foot);
  s.markAsFinished();
 }
 private static void offsetter(SceneBuilder s,SceneBuildingUtil u){
  demo(s,u,"offsetter","Fixed limb geometry");
  var joint=p(3,2,3);var base=p(3,3,3);var tip=p(3,1,3);
  place(s,u,base,ModContent.ALBALITE_CASING.get().defaultBlockState());place(s,u,joint,ControlsMod.OFFSETTER.get().defaultBlockState().setValue(LegJointBlock.FACING,Direction.DOWN));
  caption(s,"Place a Dynamic Offsetter in a limb chain to set a fixed rotation.",joint);
  click(s,joint,new ItemStack(ControlsMod.LIMB_TUNER.get()));
  caption(s,"Use the Tuner to adjust all three axes, up to a combined 75 degrees.",joint);
  s.world().modifyBlockEntity(joint,LegJointBlockEntity.class,j->{var tag=new net.minecraft.nbt.CompoundTag();tag.putInt("v0",45);tag.putInt("v1",0);tag.putInt("v2",0);j.getPersistentData().put(MachineSettings.KEY,tag);});
  caption(s,"Adjust the three axes to set the limb’s fixed pose.",joint);
  outline(s,u,joint);
  caption(s,"The Offsetter sets limb geometry. Adjust it while building or on an assembled walker.",joint);
  s.markAsFinished();
 }
 private static void transformer(SceneBuilder s,SceneBuildingUtil u){
  demo(s,u,"transformer","Energy buffer");var at=p(3,1,3);place(s,u,at,ControlsMod.TRANSFORMER.get().defaultBlockState());
  caption(s,"The Transformer transfers FE between machines and cables.",at);
  place(s,u,at.above(),ControlsMod.FE_CONNECTOR.get().defaultBlockState());caption(s,"Mount a connector to link the Transformer into an Aerowalker electrical network.",at.above());s.markAsFinished();
 }
 private static void tuner(SceneBuilder s,SceneBuildingUtil u){
  demo(s,u,"tuner","Using the Tuner");var core=p(3,3,3);var left=p(2,3,3);var right=p(4,3,3);
  place(s,u,core,ModContent.WALKER_CORE.get().defaultBlockState());for(var at:java.util.List.of(left,right)){place(s,u,at,ModContent.ALBALITE_CASING.get().defaultBlockState());place(s,u,at.below(),ModContent.LEG_HINGE.get().defaultBlockState().setValue(LegJointBlock.FACING,Direction.DOWN));place(s,u,at.below(2),ModContent.LEG_FOOT.get().defaultBlockState());}
  var item=new ItemStack(ControlsMod.LIMB_TUNER.get());click(s,core,item);caption(s,"Right-click the Walker Core with the Tuner to adjust the Walk Style and movement settings.",core);
  click(s,left.below(),item);caption(s,"Tune individual hinges and swivels to change their limits, resting angles and animation curves.",left.below());
  place(s,u,p(3,3,4),ControlsMod.STABILIZER.get().defaultBlockState());click(s,p(3,3,4),item);caption(s,"The Tuner also configures stabilizers, chain winches, redstone controllers, Offsetters and Sequenced Animators.",p(3,3,4));s.markAsFinished();
 }
 private static void animator(SceneBuilder s,SceneBuildingUtil u){
  demo(s,u,"animator","Programming the Sequenced Animator");
  var joint=p(2,3,3);var animator=p(5,1,3);var end=p(2,2,3);
  place(s,u,p(2,4,3),ModContent.ALBALITE_CASING.get().defaultBlockState());place(s,u,joint,ModContent.LEG_HINGE.get().defaultBlockState().setValue(LegJointBlock.FACING,Direction.DOWN));
  click(s,joint,new ItemStack(ControlsMod.LIMB_TUNER.get()));
  caption(s,"Use the Tuner to set the limb type to Arm. The Sequenced Animator controls arm joints, not walking joints.",joint);
  click(s,joint,new ItemStack(ControlsMod.ANIMATOR_ITEM.get()));
  caption(s,"Before placing the Sequenced Animator, right-click up to four arm joints with its item to link them in order.",joint);
  place(s,u,animator,ControlsMod.ANIMATOR.get().defaultBlockState());click(s,animator,new ItemStack(ControlsMod.LIMB_TUNER.get()));
  caption(s,"Place the Sequenced Animator and use the Tuner to add Turn, Delay and pulse instructions. End returns the joints to rest.",animator);
  s.world().setBlock(end,ModContent.ALBALITE_CASING.get().defaultBlockState(),false);var arm=s.world().showIndependentSection(u.select().position(end),Direction.DOWN);s.world().configureCenterOfRotation(arm,Vec3.atCenterOf(joint));s.idle(15);place(s,u,animator.east(),Blocks.REDSTONE_BLOCK.defaultBlockState());s.effects().indicateRedstone(animator);s.world().modifyBlockEntity(joint,LegJointBlockEntity.class,j->aerowalker.legs.HingeOrientation.save(j,Direction.EAST));for(int n=1;n<=9;n++){final int angle=n*5;s.world().modifyBlockEntity(joint,LegJointBlockEntity.class,j->j.setRestOffset(angle));s.world().rotateSection(arm,5,0,0,3);s.idle(3);}s.idle(15);
  caption(s,"Supply a redstone pulse to start the sequence.",animator);
  for(int n=8;n>=0;n--){final int angle=n*5;s.world().modifyBlockEntity(joint,LegJointBlockEntity.class,j->j.setRestOffset(angle));s.world().rotateSection(arm,-5,0,0,3);s.idle(3);}s.idle(15);
  caption(s,"At End, linked joints return to their configured rest angles. The walker must be powered to move its arms.",joint);
  s.markAsFinished();
 }
 private static void amphibious(SceneBuilder s,SceneBuildingUtil u){
  demo(s,u,"amphibious","Underwater walking");
  var left=p(2,2,3);var right=p(4,2,3);var core=p(3,4,3);
  place(s,u,left,ControlsMod.AMPHIBIOUS.get().defaultBlockState());place(s,u,right,ControlsMod.AMPHIBIOUS.get().defaultBlockState());
  caption(s,"Fit Amphibious Feet to the walking legs.",left);
  place(s,u,left.above(),ModContent.LEG_HINGE.get().defaultBlockState().setValue(LegJointBlock.FACING,Direction.DOWN));place(s,u,right.above(),ModContent.LEG_HINGE.get().defaultBlockState().setValue(LegJointBlock.FACING,Direction.DOWN));place(s,u,left.above().above(),ModContent.ALBALITE_CASING.get().defaultBlockState());place(s,u,right.above().above(),ModContent.ALBALITE_CASING.get().defaultBlockState());place(s,u,core,ModContent.WALKER_CORE.get().defaultBlockState());
  caption(s,"Supply water to the Walker Core.",core);
  s.world().setBlocks(u.select().fromTo(1,1,1,5,1,5),Blocks.WATER.defaultBlockState(),false);s.world().showSection(u.select().layer(1),Direction.UP);s.idle(15);
  caption(s,"With water supplied, the walker sinks and walks on the bed.",left);

  caption(s,"Remove the water supply to return to normal swimming.",core);
  s.markAsFinished();
 }
}
