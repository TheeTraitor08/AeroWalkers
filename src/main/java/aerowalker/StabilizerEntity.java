package aerowalker;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.ChatFormatting;
import java.util.List;
public final class StabilizerEntity extends KineticBlockEntity implements BlockEntitySubLevelActor {
 public StabilizerEntity(BlockPos p,BlockState s){super(ControlsMod.SE.get(),p,s);}
 @Override public float calculateStressApplied(){return lastStressApplied=stress(aerowalker.legs.MachineSettings.values(this));}
 public static float stress(int[] v){return (float)(4*(.45+.25*v[0]/100d+.18*v[1]/100d+.12*v[2]/100d));}
 public double strength(){int[] v=aerowalker.legs.MachineSettings.values(this);return isOverStressed()?0:Math.min(1,Math.abs(getSpeed())/256.0)*v[0]/100d;}
 public double responsiveness(){return aerowalker.legs.MachineSettings.values(this)[1]/100d;}
 public double correction(){return aerowalker.legs.MachineSettings.values(this)[2]/100d;}
 public boolean redstoneEnabled(){return !getPersistentData().getBoolean("aw_tilt_disabled");}
 public void toggleRedstone(){getPersistentData().putBoolean("aw_tilt_disabled",redstoneEnabled());setChanged();sendData();}
 public int tiltSignal(){if(level==null||axis()==Direction.Axis.Y||!redstoneEnabled())return 0;

  Direction positive=axis()==Direction.Axis.X?Direction.SOUTH:Direction.EAST;
  int side=level.getSignal(worldPosition.relative(positive),positive)-level.getSignal(worldPosition.relative(positive.getOpposite()),positive.getOpposite());
  int vertical=level.getSignal(worldPosition.above(),Direction.UP)-level.getSignal(worldPosition.below(),Direction.DOWN);
  return Math.max(-15,Math.min(15,side==0?vertical:side));}
 @Override protected void write(net.minecraft.nbt.CompoundTag tag,net.minecraft.core.HolderLookup.Provider registries,boolean clientPacket){super.write(tag,registries,clientPacket);tag.putBoolean("AWRedstoneTiltDisabled",!redstoneEnabled());}
 @Override protected void read(net.minecraft.nbt.CompoundTag tag,net.minecraft.core.HolderLookup.Provider registries,boolean clientPacket){super.read(tag,registries,clientPacket);getPersistentData().putBoolean("aw_tilt_disabled",tag.getBoolean("AWRedstoneTiltDisabled"));}
 @Override public void sable$physicsTick(dev.ryanhcode.sable.sublevel.ServerSubLevel hull,dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle body,double dt){
  if(isRemoved()||hull.isRemoved()||!body.isValid()||!Double.isFinite(dt)||dt<=0||dt>.1)return;

  StabilizerEntity first=null; aerowalker.engine.content.WalkerCoreBlockEntity core=null;
  double[] authority=new double[3], gain=new double[3], tilt=new double[3];
  for(var actor:hull.getPlot().getBlockEntityActors()){
   if(actor instanceof aerowalker.engine.content.WalkerCoreBlockEntity c&&!c.isRemoved())core=c;
   if(!(actor instanceof StabilizerEntity g)||g.isRemoved()||g.strength()<=0)continue;
   if(first==null||g.getBlockPos().asLong()<first.getBlockPos().asLong())first=g;
   int i=switch(g.axis()){case X->0;case Y->1;case Z->2;};
   double power=g.strength()*g.correction();
   authority[i]+=power;gain[i]+=power*g.responsiveness();tilt[i]+=power*Math.toRadians(g.tiltSignal()*3);
  }
  if(first!=this)return;
  var mass=hull.getMassTracker();if(mass==null||mass.isInvalid())return;
  if(core==null){stabilizeStandalone(hull,body,mass,dt,authority,gain,tilt);return;}
  var q=hull.logicalPose().orientation();
  var up=q.transform(new org.joml.Vector3d(0,1,0));
  var target=new org.joml.Vector3d(0,1,0);
  boolean recovering=core!=null&&!core.climbing&&!core.groundPoseValid(hull);
  boolean walkerControlled=core!=null&&!core.walking().isEmpty()&&!core.folded;
  if(walkerControlled&&!recovering)return;
  if(!recovering){
   var localLean=new org.joml.Quaterniond().rotationX(authority[0]>0?tilt[0]/authority[0]:0).rotateZ(authority[2]>0?tilt[2]/authority[2]:0);
   var forward=q.transform(new org.joml.Vector3d(0,0,1));
   double yaw=Math.atan2(forward.x,forward.z);
   target=new org.joml.Quaterniond().rotationY(yaw).mul(localLean).transform(target);
  }
  if(!up.isFinite()||!target.isFinite()||target.lengthSquared()<1e-9)return;
  target.normalize();double angle=Math.acos(Math.max(-1,Math.min(1,up.dot(target))));
  var error=up.cross(target,new org.joml.Vector3d());
  if(error.lengthSquared()>1e-12)error.normalize(angle);
  else if(angle>Math.PI/2)error=q.transform(new org.joml.Vector3d(authority[0]>=authority[2]?1:0,0,authority[0]>=authority[2]?0:1)).mul(angle);
  else error.zero();
  q.transformInverse(error);
  var spin=q.transformInverse(body.getAngularVelocity(new org.joml.Vector3d()));
  if(!spin.isFinite())return;
  boolean steering=core!=null&&!recovering&&(Math.abs(core.yawRate)>.03||core.mouseTurnTicks>0||(core.input&(aerowalker.engine.walker.WalkerBrain.KEY_LEFT|aerowalker.engine.walker.WalkerBrain.KEY_RIGHT))!=0||aerowalker.linkage.ConvoyFuelBalance.linked(core));
  var delta=new org.joml.Vector3d();
  for(int i=0;i<3;i++)if(authority[i]>0&&gain[i]>0){
   double response=gain[i]/authority[i];
   double desired=i==1?(steering?spin.y:0):Math.max(-2.5,Math.min(2.5,error.get(i)*4));
   double change=(desired-spin.get(i))*(1-Math.exp(-7*response*dt));
   delta.setComponent(i,Math.max(-12*dt,Math.min(12*dt,change)));
  }
  var impulse=mass.getInertiaTensor().transform(delta);
  if(!impulse.isFinite())return;

  double capacity=6000*(authority[0]+authority[1]+authority[2])*dt;
  if(impulse.length()>capacity)impulse.normalize(capacity);
  if(impulse.lengthSquared()>1e-12)body.applyLinearAndAngularImpulse(new org.joml.Vector3d(),impulse,true);
 }
 private static void stabilizeStandalone(dev.ryanhcode.sable.sublevel.ServerSubLevel hull,
     dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle body,
     dev.ryanhcode.sable.api.physics.mass.MassData mass,double dt,
     double[] authority,double[] gain,double[] tilt){
  double power=authority[0]+authority[1]+authority[2];
  if(!Double.isFinite(power)||power<=0)return;
  double response=(gain[0]+gain[1]+gain[2])/power;
  if(!Double.isFinite(response)||response<=0)return;
  var q=new org.joml.Quaterniond(hull.logicalPose().orientation());
  if(!q.isFinite()||q.lengthSquared()<1e-12)return;
  q.normalize();

  var targetWorld=new org.joml.Vector3d(0,1,0);
  double pitch=authority[0]>0?tilt[0]/authority[0]:0;
  double roll=authority[2]>0?tilt[2]/authority[2]:0;
  if(pitch!=0||roll!=0){
   var forward=q.transform(new org.joml.Vector3d(0,0,1));
   double yaw=Math.atan2(forward.x,forward.z);
   new org.joml.Quaterniond().rotationY(yaw).rotateX(pitch).rotateZ(roll).transform(targetWorld);
  }
  var targetLocal=q.transformInverse(targetWorld);
  if(!targetLocal.isFinite()||targetLocal.lengthSquared()<1e-12)return;
  targetLocal.normalize();
  var spin=q.transformInverse(body.getAngularVelocity(new org.joml.Vector3d()));
  if(!spin.isFinite())return;

  var correctionAxis=new org.joml.Vector3d(targetLocal.z,0,-targetLocal.x);
  double sin=correctionAxis.length(),cos=Math.max(-1,Math.min(1,targetLocal.y));
  double angle=Math.atan2(sin,cos);
  if(sin>1e-7)correctionAxis.div(sin);
  else if(cos<0){

   correctionAxis.set(spin.x,0,spin.z);
   if(correctionAxis.lengthSquared()>1e-8)correctionAxis.normalize();
   else if(authority[2]>authority[0])correctionAxis.set(0,0,1);
   else correctionAxis.set(1,0,0);
  }else correctionAxis.zero();

  double speed=Math.min(1.6,Math.min(2.1*angle,Math.sqrt(6*angle)));
  var delta=correctionAxis.mul(speed);
  delta.x-=spin.x;delta.z-=spin.z;
  delta.y=authority[1]>0?-spin.y:0;
  delta.mul(1-Math.exp(-9*response*dt));
  double maxChange=8*dt;
  if(delta.length()>maxChange)delta.normalize(maxChange);

  var impulse=mass.getInertiaTensor().transform(new org.joml.Vector3d(delta));
  if(!impulse.isFinite())return;
  double capacity=6000*power*dt;
  double needed=impulse.length();
  if(needed>capacity)delta.mul(capacity/needed);
  var worldDelta=q.transform(delta);
  if(worldDelta.isFinite()&&worldDelta.lengthSquared()>1e-12)
   body.addLinearAndAngularVelocity(new org.joml.Vector3d(),worldDelta);
 }
 public Direction.Axis axis(){return getBlockState().getValue(StabilizerBlock.AXIS);}
 @Override public boolean addToGoggleTooltip(List<Component> tip,boolean sneak){super.addToGoggleTooltip(tip,sneak);double s=strength();var bar=Component.empty();for(int i=0;i<20;i++)bar.append(Component.literal("▮").withStyle(i>=Math.round(s*20)?ChatFormatting.DARK_GRAY:i<7?ChatFormatting.RED:i<14?ChatFormatting.YELLOW:ChatFormatting.GREEN));tip.add(Component.literal("Gyro strength: "+Math.round(s*100)+"%"));tip.add(bar);tip.add(Component.literal("Axis: "+axis()+" | "+Math.round(Math.abs(getSpeed())*calculateStressApplied())+" SU"));if(axis()!=Direction.Axis.Y)tip.add(Component.literal("Redstone tilt: "+(redstoneEnabled()?"enabled":"disabled")+" | "+(tiltSignal()*3)+"°"));else tip.add(Component.literal("Yaw steering (no redstone tilt)"));return true;}
}
