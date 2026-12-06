package aerowalker;
import aerowalker.engine.content.*;
import aerowalker.engine.walker.*;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import java.util.*;

public final class DirectionalBoost {
 private static final class State {boolean held;int charge;long ready,until;final Set<BlockPos> firing=new HashSet<>();}
 private static final Map<WalkerCoreBlockEntity,State> STATES=new WeakHashMap<>();
 public static void cancel(WalkerCoreBlockEntity c){var s=STATES.get(c);if(s!=null){s.firing.clear();s.charge=0;s.held=false;s.until=0;}}
 public static boolean firing(WalkerCoreBlockEntity c,BlockPos p){var s=STATES.get(c);return s!=null&&c.getLevel()!=null&&s.until>=c.getLevel().getGameTime()&&s.firing.contains(p);}
 private static int bit(int keys,int b){return (keys&b)!=0?1:0;}
 public static Vec3 requested(WalkerCoreBlockEntity c,int keys){
  Direction front=aerowalker.legs.LegSettings.forward(c);Vec3 f=Vec3.atLowerCornerOf(front.getNormal()),right=Vec3.atLowerCornerOf(front.getClockWise().getNormal());
  int forward=bit(keys,WalkerBrain.KEY_FORWARD)-bit(keys,WalkerBrain.KEY_BACK);
  int strafe=(keys&WalkerBrain.KEY_CRAB)!=0?bit(keys,WalkerBrain.KEY_RIGHT)-bit(keys,WalkerBrain.KEY_LEFT):0;
  int vertical=bit(keys,WalkerBrain.KEY_JUMP)+bit(keys,WalkerBrain.KEY_UP)-bit(keys,WalkerBrain.KEY_DOWN);
  return f.scale(forward).add(right.scale(strafe)).add(0,Math.max(-1,Math.min(1,vertical)),0).normalize();
 }
 public static boolean hasHullJets(WalkerCoreBlockEntity c){return Propulsion.engines(c).stream().anyMatch(Propulsion.Engine::hull);}
 public static void tick(WalkerCoreBlockEntity c,ServerSubLevel hull){
  var level=c.getLevel();if(level==null||level.isClientSide)return;
  long now=level.getGameTime();State s=STATES.computeIfAbsent(c,k->new State());int keys=aerowalker.linkage.ConvoyFuelBalance.boostInput(c);
  boolean dash=(keys&WalkerBrain.KEY_DASH)!=0,release=s.held&&!dash;int charge=s.charge;s.held=dash;s.charge=dash?Math.min(20,charge+1):0;
  if(now>s.until)s.firing.clear();if(c.parked||!c.isPowered()||aerowalker.engine.walker.JetHeat.blocked(c)||aerowalker.linkage.SolidChain.blocked(c)){s.firing.clear();return;}
  boolean continuous=(keys&WalkerBrain.KEY_GALLOP)!=0;
  boolean burst=release&&charge>0&&now>=s.ready;
  if(!continuous&&!burst)return;

  if((c.flying||c.swimming)&&!burst)return;
  s.firing.clear();
  Vec3 want=requested(c,keys);if(want.lengthSqr()<1e-8)return;
  var handle=RigidBodyHandle.of(hull);if(!handle.isValid())return;
  var massData=hull.getMassTracker();if(massData==null||massData.isInvalid())return;double mass=Math.max(1,massData.getMass());double factor=burst?(.8+charge*.09):.10;
  var velocity=handle.getLinearVelocity();
  double reach=c.walking().stream().mapToDouble(l->l.built.chain.motionReach()).min().orElse(6);
  double cap=c.flying?aerowalker.engine.WalkersConfig.jetSpeed():c.swimming?aerowalker.engine.WalkersConfig.swimSpeed():aerowalker.legs.TravelDynamics.walkCap(reach,aerowalker.engine.WalkersConfig.walkSpeed(),aerowalker.engine.WalkersConfig.largeWalkSpeed());
  Vector3d delta=new Vector3d();int count=0;
  for(var engine:Propulsion.engines(c)){
   if(!engine.hull()||!Propulsion.available(c,engine))continue;
   Vec3 push=JetOrientation.vector(engine.entity().getBlockState()).scale(-1);
   if(push.dot(want)<.55)continue;

   if(Propulsion.lift(engine)&&(want.y<=0||c.flying||c.airTicks>0))continue;
   var world=hull.logicalPose().transformNormal(push).normalize();
   if(velocity.x()*world.x+velocity.y()*world.y+velocity.z()*world.z>cap)continue;
   var probe=new Vector3d(world.x,world.y,world.z).mul(factor);aerowalker.linkage.GroundConvoyDrive.governBoost(c,probe);if(probe.lengthSquared()<1e-10)continue;
   double due=burst?3+charge*.25:.25;
   boolean paid=engine.electric()?ElectricDrive.consume(c,due,false):WalkerFuel.canBurnFluid(c,due)&&WalkerFuel.burnFluid(c,due);
   if(!paid)continue;
   delta.add(world.x,world.y,world.z);count++;s.firing.add(engine.entity().getBlockPos());
  }

  if((continuous&&!burst)||(burst&&aerowalker.linkage.ConvoyFuelBalance.boostInput(c)!=c.input))for(var mount:WalkerDash.engines(c,hull)){
   var part=dev.ryanhcode.sable.Sable.HELPER.getContaining(level,mount.getBlockPos());
   Vec3 push=(part==null?mount.nozzleAxis():part.logicalPose().transformNormal(mount.nozzleAxis())).normalize().scale(-1);
   Vec3 worldWant=hull.logicalPose().transformNormal(want).normalize();if(push.dot(worldWant)<.55||(worldWant.y>.55&&(c.flying||c.airTicks>0)))continue;
   if(velocity.x()*push.x+velocity.y()*push.y+velocity.z()*push.z>cap)continue;
   var probe=new Vector3d(push.x,push.y,push.z).mul(factor);aerowalker.linkage.GroundConvoyDrive.governBoost(c,probe);if(probe.lengthSquared()<1e-10)continue;
   var pos=part==null?mount.nozzlePlot():part.logicalPose().transformPosition(mount.nozzlePlot());
   if(!ElectricDrive.ion(mount)&&level.getFluidState(BlockPos.containing(pos)).is(net.minecraft.tags.FluidTags.WATER))continue;
   boolean paid=ElectricDrive.ion(mount)?ElectricDrive.consume(c,.25,false):WalkerFuel.canBurnFluid(c,.25)&&WalkerFuel.burnFluid(c,.25);if(!paid)continue;
   delta.add(push.x,push.y,push.z);count++;mount.fire(now+3);
  }
  if(count==0)return;

  delta.mul(factor/Math.max(1,count/4.0));aerowalker.linkage.GroundConvoyDrive.governBoost(c,delta);
  double vx=velocity.x()+delta.x,vz=velocity.z()+delta.z;
  double speed=Math.hypot(vx,vz);if(speed>cap){double scale=cap/speed;delta.x=vx*scale-velocity.x();delta.z=vz*scale-velocity.z();}
  delta.mul(mass);handle.applyLinearAndAngularImpulse(delta,new Vector3d(),false);
  s.until=now+(burst?6:2);if(burst)s.ready=now+15;
 }
}
