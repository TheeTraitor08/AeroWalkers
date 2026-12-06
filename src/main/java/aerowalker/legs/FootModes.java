package aerowalker.legs;
import aerowalker.engine.content.*;
import aerowalker.engine.walker.*;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.phys.Vec3;
import java.util.*;

public final class FootModes {
 private FootModes(){}
 private static boolean isAmphibious(WalkerCoreBlockEntity c,LegRuntime l){return l.built.footPlot!=null&&c.getLevel().getBlockState(l.built.footBlockPlot()).getBlock() instanceof AmphibiousFootBlock;}
 public static boolean amphibious(WalkerCoreBlockEntity c,List<LegRuntime> legs){return c.getLevel()!=null&&BallastTank.amount(c)>0&&!legs.isEmpty()&&ClearanceLaw.enoughContacts((int)legs.stream().filter(l->isAmphibious(c,l)).count(),legs.size());}
 public static boolean underwater(WalkerCoreBlockEntity c,List<LegRuntime> legs){if(!amphibious(c,legs)||c.flying)return false;if(c.swimming){c.swimming=false;c.swimLift=0;c.swimStroke=0;c.unsupportedTicks=0;for(var l:legs){l.flightFoot=null;l.grounded=false;l.state=LegRuntime.State.STANCE;if(l.actualFoot!=null)l.anchor=l.actualFoot;if(l.anchor!=null){l.swingFrom=l.anchor;l.swingTo=l.anchor;l.swingTicks=1;}}}return true;}
 public static void update(WalkerCoreBlockEntity c,ServerSubLevel hull){if(c.getLevel()==null)return;var legs=c.walking();
  var container=dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(hull.getLevel());
  for(var l:legs)if(l.built.dynamicFoot()&&!l.built.joints.isEmpty()){
   var joint=c.getLevel().getBlockEntity(BlockPos.containing(l.built.joints.getLast().parentPlot));
   boolean fixed=MachineSettings.kind(joint)==MachineSettings.FOOT&&MachineSettings.values(joint)[0]==1;
   if(fixed!=l.built.staticFoot){l.built.staticFoot=fixed;l.grounded=false;l.groundSeek=true;l.plantedSoleAnchor=null;l.built.prevDesired=null;l.built.prevDesiredRot=null;RigidPoseBlend.reset(l.built);}
  }
  for(var l:legs)if(l.built.dynamicFoot()&&!l.built.segments.isEmpty()&&container!=null&&(!l.built.functionalFootChecked||c.getLevel().getGameTime()%20==0)){
   var seg=container.getSubLevel(l.built.segments.getLast());
   if(seg instanceof ServerSubLevel part){
    l.built.functionalFootChecked=true; LegFootBlock.LegFootBlockEntity chosen=null;int rank=0;List<BlockPos> cells=new ArrayList<>();
    for(var holder:part.getPlot().getLoadedChunks())for(var actor:holder.getChunk().getBlockEntities().values())if(actor instanceof LegFootBlock.LegFootBlockEntity foot&&!foot.isRemoved()&&foot.getBlockState().getBlock() instanceof LegFootBlock block){
     cells.add(foot.getBlockPos().immutable());
     int priority=block.kind==LegFootBlock.Kind.JET?3:block.kind==LegFootBlock.Kind.CLIMB?2:1;
     if(priority>rank||priority==rank&&chosen!=null&&foot.getBlockPos().asLong()<chosen.getBlockPos().asLong()){chosen=foot;rank=priority;}
    }
    l.built.functionalFootCells=List.copyOf(cells);
    l.built.functionalFootPlot=chosen==null?null:Vec3.atCenterOf(chosen.getBlockPos());
    l.built.footKind=chosen==null?LegFootBlock.Kind.NORMAL:((LegFootBlock)chosen.getBlockState().getBlock()).kind;l.built.footKindKnown=true;
   }
  }
  boolean amph=amphibious(c,legs);
  for(var l:legs){if(l.built.footPlot==null)continue;var pos=l.built.footBlockPlot();var state=c.getLevel().getBlockState(pos);
   if(state.getBlock() instanceof SpikedFootBlock){l.built.footKind=LegFootBlock.Kind.CLIMB;l.built.footKindKnown=true;continue;}
   if(!(state.getBlock() instanceof AmphibiousFootBlock))continue;
   l.built.footKind=LegFootBlock.Kind.NORMAL;l.built.footKindKnown=true;
   if(state.getValue(SpikedFootBlock.ARMED))c.getLevel().setBlock(pos,state.setValue(SpikedFootBlock.ARMED,false),3);
  }
 }
 public static double descentAcceleration(WalkerCoreBlockEntity c,ServerSubLevel s,dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle body){
  if(!body.isValid()||c.flying||c.climbing||!c.isPowered()||!amphibious(c,c.walking()))return Double.NaN;
  var centre=s.logicalPose().transformPosition(Vec3.atCenterOf(c.getBlockPos()));boolean wet=s.getLevel().getFluidState(BlockPos.containing(centre.add(0,-.5,0))).is(FluidTags.WATER);
  if(!wet)for(var l:c.walking()){if(!isAmphibious(c,l)||l.actualFoot==null)continue;var foot=WalkerFrame.outOfFrame(c.toSurface,c.frameScale,l.actualFoot);if(s.getLevel().getFluidState(BlockPos.containing(foot.add(0,-.15,0))).is(FluidTags.WATER)||s.getLevel().getFluidState(BlockPos.containing(foot.add(0,.2,0))).is(FluidTags.WATER)){wet=true;break;}}
  if(!wet)return Double.NaN;
  int contacts=0;for(var l:c.walking())if(l.actualFoot!=null){var ground=GroundProbe.contact(c,s,l,l.actualFoot,.3,.22);if(ground!=null&&Math.abs(ground.point().y-l.actualFoot.y)<.22)contacts++;}if(ClearanceLaw.enoughContacts(contacts,c.walking().size()))return Double.NaN;
  double vy=body.getLinearVelocity().y();if(!Double.isFinite(vy))return Double.NaN;double g=dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData.getGravity(c.getLevel()).length();
  return Math.max(0,Math.min(g*2.5,g+(vy+3.0)*5));
 }
 public static void ballast(WalkerCoreBlockEntity c,ServerSubLevel s,dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle body,double dt){double a=descentAcceleration(c,s,body);var mass=s.getMassTracker();if(dt>0&&Double.isFinite(a)&&mass!=null&&!mass.isInvalid()&&Double.isFinite(mass.getMass())&&mass.getMass()>0)body.applyLinearAndAngularImpulse(new org.joml.Vector3d(0,-mass.getMass()*Math.min(dt,.05)*a,0),new org.joml.Vector3d(),false);}
}
