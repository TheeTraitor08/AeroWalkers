package aerowalker.linkage;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import aerowalker.engine.content.WalkerCoreBlock;
import aerowalker.engine.walker.WalkerBrain;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerLevel;
import org.joml.Vector3d;
import java.util.*;

public final class GroundConvoyDrive {
 private GroundConvoyDrive(){}
 private static final int F=WalkerBrain.KEY_FORWARD,B=WalkerBrain.KEY_BACK;
 private static double angle(Vec3 v){return Math.atan2(-v.z,v.x);}
 private static Vec3 flat(Vec3 v){return new Vec3(v.x,0,v.z).normalize();}
 static Vec3 coreForward(Convoys.Mounted m){return flat(m.forward());}
 public static double[] localForward(Object mount){var m=(Convoys.Mounted)mount;var d=aerowalker.legs.LegSettings.forward(m.core());return new double[]{d.getStepX(),d.getStepY(),d.getStepZ()};}
 private record Command(long tick,int keys){}
 private static final Map<WalkerCoreBlockEntity,Command> ROOT_COMMAND=new WeakHashMap<>();
 private record Tow(long tick,Convoys.Mounted ahead,Convoys.Mounted own,boolean reverse,boolean moving,int crab,double catchup,double gap){}
 private static final Map<WalkerCoreBlockEntity,Tow> TOW=Collections.synchronizedMap(new WeakHashMap<>());
 private static Tow tow(WalkerCoreBlockEntity c){var t=TOW.get(c);return t!=null&&c.getLevel()!=null&&c.getLevel().getGameTime()-t.tick()<=1&&!t.ahead().hull().isRemoved()&&!t.own().hull().isRemoved()?t:null;}
 public static void clear(ServerLevel level){synchronized(TOW){TOW.entrySet().removeIf(e->e.getKey().getLevel()==level);}}
 private static Vec3 direction(Tow t){
  var f=coreForward(t.own());return t.crab()!=0?new Vec3(-f.z,0,f.x).scale(t.crab()):f.scale(t.reverse()?-1:1);
 }
 private static Vector3d hitchVelocity(Convoys.Mounted m,boolean rear){
  var body=RigidBodyHandle.of(m.hull());if(!body.isValid())return new Vector3d();
  var velocity=new Vector3d(body.getLinearVelocity());
  var mass=m.hull().getMassTracker();
  if(mass!=null&&!mass.isInvalid()){
   var com=mass.getCenterOfMass();var worldCom=m.hull().logicalPose().transformPosition(new Vec3(com.x(),com.y(),com.z()));
   var r=m.anchor(rear).subtract(worldCom);
   velocity.add(new Vector3d(body.getAngularVelocity()).cross(new Vector3d(r.x,r.y,r.z)));
  }
  return velocity.isFinite()?velocity:new Vector3d();
 }
 private static double speedAhead(Tow t){

  var v=hitchVelocity(t.ahead(),true);
  double speed=Math.hypot(v.x,v.z)+t.catchup();
  if(t.moving()&&t.own().core().flying&&t.ahead().core().flying) {
   var a=t.ahead().core();
   var commanded=a.toSurface.transformInverse(new Vector3d(a.targetVelocity)).mul(Math.max(.05,a.frameScale));

   speed=Math.max(speed,Math.min(Math.hypot(commanded.x,commanded.z),speed+.65));
  }
  return speed;
 }
 private static double component(Vector3d v,Vec3 d){return v.x*d.x+v.z*d.z;}
 public static boolean follower(WalkerCoreBlockEntity c){return tow(c)!=null;}
 public static double throttle(WalkerCoreBlockEntity c,double requested){return requested;}

 public static void limitTarget(WalkerCoreBlockEntity c){
  var t=tow(c);if(t==null)return;
  var world=c.toSurface.transformInverse(new Vector3d(c.targetVelocity)).mul(Math.max(.05,c.frameScale));
  double speed=Math.hypot(world.x,world.z),max=t.moving()?speedAhead(t):0;
  if(speed>max&&speed>1e-8){world.x*=max/speed;world.z*=max/speed;}
  c.targetVelocity.set(c.toSurface.transform(world).div(Math.max(.05,c.frameScale)));
 }

 public static void governImpulse(WalkerCoreBlockEntity c,ServerSubLevel hull,Vector3d force,boolean local,double dt){
  var t=tow(c);if(t==null||t.own().hull()!=hull)return;
  var mass=hull.getMassTracker();if(mass==null||mass.isInvalid()||mass.getMass()<=0)return;
  var axis=direction(t);if(axis.lengthSqr()<.1)return;
  var body=RigidBodyHandle.of(hull);if(!body.isValid())return;
  var q=hull.logicalPose().orientation();var world=local?q.transform(new Vector3d(force)):new Vector3d(force);
  double along=component(world,axis),own=component(new Vector3d(body.getLinearVelocity()),axis);
  double permitted=FollowerDriveLaw.driveDelta(along/mass.getMass(),own,speedAhead(t),dt,t.moving())*mass.getMass();
  world.x+=axis.x*(permitted-along);world.z+=axis.z*(permitted-along);
  force.set(local?q.transformInverse(world):world);
 }

 public static void brake(WalkerCoreBlockEntity c,ServerSubLevel hull,RigidBodyHandle body,double dt){
  var t=tow(c);if(t==null||t.own().hull()!=hull||!body.isValid()||!c.upright())return;
  if(!c.flying&&!c.swimming&&c.stanceCount<=0)return;
  var axis=direction(t);if(axis.lengthSqr()<.1)return;
  var side=new Vec3(-axis.z,0,axis.x);
  var vel=new Vector3d(body.getLinearVelocity());if(!vel.isFinite())return;
  var link=t.ahead().anchor(true).subtract(t.own().anchor(false));var radial=flat(link);
  double closing=component(hitchVelocity(t.own(),false).sub(hitchVelocity(t.ahead(),true)),radial);
  double longitudinal=FollowerDriveLaw.brakeDelta(component(vel,axis),speedAhead(t),closing,c.flying?link.length()-t.gap()+2:link.length(),dt,t.moving(),t.reverse()||t.crab()!=0);
  double lateral=FollowerDriveLaw.lateralDelta(component(vel,side),dt);
  var delta=new Vector3d(axis.x*longitudinal+side.x*lateral,0,axis.z*longitudinal+side.z*lateral);
  if(delta.isFinite()&&delta.lengthSquared()>1e-12)body.addLinearAndAngularVelocity(delta,new Vector3d());
 }
 public static void governBoost(WalkerCoreBlockEntity c,Vector3d delta){
  var t=tow(c);if(t==null)return;
  var axis=direction(t);var body=RigidBodyHandle.of(t.own().hull());
  if(axis.lengthSqr()<.1||!body.isValid()){delta.x=delta.z=0;return;}
  double along=component(delta,axis);
  double scale=t.moving()?FollowerDriveLaw.boostScale(along,component(new Vector3d(body.getLinearVelocity()),axis),speedAhead(t)):0;
  delta.x*=scale;delta.z*=scale;
 }
 private static int rawInput(WalkerCoreBlockEntity c,long now){return c.parked||!c.isPowered()?0:(now-c.lastInputTime<=10?c.input:c.latchedInput);}
 private static int input(WalkerCoreBlockEntity c,long now){var cmd=ROOT_COMMAND.get(c);return cmd!=null&&cmd.tick()==now?cmd.keys():rawInput(c,now);}
 private static Convoys.Mounted mounted(ServerLevel level,Convoys.Endpoint e){var m=Convoys.mounted(level,e.pos());return m!=null&&m.hull().getUniqueId().equals(e.hull())?m:null;}
 private static WalkerCoreBlockEntity root(ServerLevel level,Map<UUID,Convoys.Link> links,WalkerCoreBlockEntity c){
  var seen=new HashSet<UUID>();while(seen.add(c.walkerId())){var l=links.get(c.walkerId());if(l==null||!l.physical())return c;var a=mounted(level,l.ahead());if(a==null)return null;c=a.core();}return null;
 }
 private static void hold(WalkerCoreBlockEntity c,ServerSubLevel hull,double error){
  var axis=hull.logicalPose().transformNormal(new Vec3(1,0,0));
  double yaw=angle(axis);c.yawInitialised=true;c.desiredYaw=yaw+error;c.airYaw=c.desiredYaw;
  c.mouseTurn=0;c.mouseTurnRate=0;c.mouseTurnTicks=0;
 }
 private static double flightGap(ServerLevel level,Convoys.Link l){
  var cfg=aerowalker.legs.MachineSettings.values(level.getBlockEntity(l.ahead().pos()));
  if(cfg.length!=4)cfg=aerowalker.legs.MachineSettings.defaults(aerowalker.legs.MachineSettings.WINCH);
  return WinchLaw.length(l.chainLength(),cfg[2]/100d,cfg[3]/100d);
 }
 private static boolean free(ServerLevel level,Convoys.Link l){var cfg=aerowalker.legs.MachineSettings.values(level.getBlockEntity(l.ahead().pos()));return cfg.length==4&&cfg[0]==1;}
 private static double freeError(Convoys.Mounted a,Convoys.Mounted b,double gap){
  Vec3 f=coreForward(a),own=coreForward(b),rear=a.anchor(true),front=b.anchor(false);
  Vec3 offset=front.subtract(rear); double along=offset.dot(f); Vec3 side=new Vec3(-f.z,0,f.x);
  Vec3 goal=rear.subtract(f.scale(Math.max(1.8,gap-.4)));
  if(along>-.6){double sign=offset.dot(side)>=0?1:-1;goal=rear.add(side.scale(sign*Math.max(2.5,a.center().distanceTo(rear)+1))).subtract(f.scale(1.2));}
  Vec3 target=flat(goal.subtract(front));return target.lengthSqr()<.1?0:ConvoySteeringLaw.wrap(angle(target)-angle(own));
 }
 private static double error(Convoys.Mounted a,Convoys.Mounted b,boolean reverse){
  var own=coreForward(b);var lead=coreForward(a);if(own.lengthSqr()<.1||lead.lengthSqr()<.1)return 0;
  var hitch=flat(a.anchor(true).subtract(b.anchor(false)));
  double h=hitch.lengthSqr()<.1?angle(lead):angle(hitch);
  return ConvoySteeringLaw.wrap(ConvoySteeringLaw.target(angle(own),angle(lead),h,reverse)-angle(own));
 }
 private static int crab(int keys){if((keys&WalkerBrain.KEY_CRAB)==0)return 0;return ((keys&WalkerBrain.KEY_RIGHT)!=0?1:0)-((keys&WalkerBrain.KEY_LEFT)!=0?1:0);}
 private static boolean hasMotion(int keys){return (keys&(F|B))==F||(keys&(F|B))==B||crab(keys)!=0;}
 private static void stop(WalkerCoreBlockEntity c,ServerSubLevel s,long t){c.receiveInput(0,t);c.throttle=0;hold(c,s,0);}

 public static void follow(WalkerCoreBlockEntity c,ServerSubLevel hull){
  var level=hull.getLevel();long now=level.getGameTime();try{
   var links=ConvoyFuelBalance.links(Convoys.get(level));var l=links.get(c.walkerId());
   if(l==null||!l.physical()){
    TOW.remove(c);
    if(links.values().stream().noneMatch(x->x.physical()&&x.ahead().walker().equals(c.walkerId())))return;

    int command=rawInput(c,now);
    for(var next:links.values())if(next.physical()&&next.ahead().walker().equals(c.walkerId())&&free(level,next)){
     var a=mounted(level,next.ahead());var b=mounted(level,next.trailer());if(a!=null&&b!=null&&a.anchor(true).distanceTo(b.anchor(false))>Math.min(6,next.chainLength())+.15&&(command&F)!=0){command&=~F;c.receiveInput(command,now);c.throttle=0;}
    }
    ROOT_COMMAND.put(c,new Command(now,command));return;
   }
   if(!l.trailer().hull().equals(hull.getUniqueId()))return;
   var a=mounted(level,l.ahead());var b=mounted(level,l.trailer());var lead=root(level,links,c);
   if(a==null||b==null||lead==null){TOW.remove(c);stop(c,hull,now);return;}
   int keys=input(lead,now);boolean reverse=(keys&B)!=0;
   boolean free=free(level,l)&&!c.flying&&!c.swimming&&!reverse&&crab(keys)==0;
   double gap=Math.max(2,Math.min(6,l.chainLength()));double distance=a.anchor(true).distanceTo(b.anchor(false));
   double catchup=free?Math.min(2,Math.max(0,(distance-gap+.4)*.85)):0;
   boolean moving=(hasMotion(keys)||catchup>.15)&&SolidChain.ready(level,l)&&c.isPowered()&&!c.parked&&c.upright();
   TOW.put(c,new Tow(now,a,b,reverse,moving,crab(keys),catchup,flightGap(level,l)));
   boolean usable=SolidChain.ready(level,l)&&c.isPowered()&&!c.parked&&c.upright();
   if(!usable){stop(c,hull,now);return;}
   double e=free?freeError(a,b,gap):error(a,b,reverse);if(c.flying||c.swimming)hold(c,hull,e);
   int gear=Math.max(0,Math.min(WalkerBrain.maxGear(c.walkerRpm()),lead.gear));
   int out=(keys&(F|B|WalkerBrain.KEY_GALLOP|WalkerBrain.KEY_DASH|WalkerBrain.KEY_CRAB|WalkerBrain.KEY_JUMP))|(gear<<WalkerBrain.GEAR_SHIFT);
   if(free&&catchup>.15&&Math.abs(e)<.9)out|=F;
   if(free&&Math.abs(e)>.9)out&=~F;
   if(!c.flying)out|=keys&(WalkerBrain.KEY_UP|WalkerBrain.KEY_DOWN);
   if((keys&WalkerBrain.KEY_CRAB)!=0)out|=keys&(WalkerBrain.KEY_LEFT|WalkerBrain.KEY_RIGHT);
   else if(!c.flying&&!c.swimming&&Math.abs(e)>.075)out|=e>0?WalkerBrain.KEY_LEFT:WalkerBrain.KEY_RIGHT;
   c.receiveInput(out,now);
  }catch(Exception ex){}
 }

 public static void afterFlight(Object core,Object sub){
  if(!(core instanceof WalkerCoreBlockEntity c)||!(sub instanceof ServerSubLevel hull)||!c.flying||c.jetsStopping)return;
  var level=hull.getLevel();try{
   var links=ConvoyFuelBalance.links(Convoys.get(level));var l=links.get(c.walkerId());
   if(l==null||!l.physical())return;
   var a=mounted(level,l.ahead());var b=mounted(level,l.trailer());var lead=root(level,links,c);
   if(a==null||b==null||lead==null||!SolidChain.ready(level,l)){c.targetVelocity.x=0;c.targetVelocity.z=0;hold(c,hull,0);return;}
   int keys=input(lead,level.getGameTime());boolean reverse=(keys&B)!=0;

   hold(c,hull,error(a,b,reverse));
   limitTarget(c);
  }catch(Exception ex){}
 }
}
