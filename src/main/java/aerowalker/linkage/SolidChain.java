package aerowalker.linkage;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.constraint.*;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.physics.object.box.BoxPhysicsObject;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import java.util.*;

public final class SolidChain {
 public static final double LENGTH=6.0;
 private static final double START_MAX=6.10, MIN=.5, SETTLE_STEP=.025;

 private static final double YAW_DAMPING=3.0, PITCH_ROLL_DAMPING=.75;
 private static final Set<ConstraintJointAxis> BALL=Collections.unmodifiableSet(EnumSet.of(ConstraintJointAxis.LINEAR_X,ConstraintJointAxis.LINEAR_Y,ConstraintJointAxis.LINEAR_Z));
 private record Key(UUID a, BlockPos ap, UUID b, BlockPos bp) {
  static Key of(Convoys.Link l){return new Key(l.ahead().hull(),l.ahead().pos(),l.trailer().hull(),l.trailer().pos());}
 }
 private record End(ServerSubLevel hull, Vec3 local, Vec3 world){}
 private static final class LinkBody extends BoxPhysicsObject {
  LinkBody(Pose3d pose,double mass,double length){super(pose,new Vector3d(Math.max(.15,length*.5-.02),.045,.045),mass);}
  @Override protected void remove(){if(isActive())super.remove();}
  @Override public void getBoundingBox(dev.ryanhcode.sable.companion.math.BoundingBox3d box){if(isActive())updatePose();super.getBoundingBox(box);}
 }
 private static final class Joint {
  final SubLevelPhysicsSystem system;final LinkBody body;final GenericConstraintHandle a,b;final End ea,eb;
  double span;
  Joint(SubLevelPhysicsSystem s,LinkBody body,GenericConstraintHandle a,GenericConstraintHandle b,End ea,End eb,double span){this.system=s;this.body=body;this.a=a;this.b=b;this.ea=ea;this.eb=eb;this.span=span;}
  boolean valid(){return body.isActive()&&!ea.hull.isRemoved()&&!eb.hull.isRemoved()&&a.isValid()&&b.isValid();}
  void close(){try{if(a.isValid())a.remove();}finally{try{if(b.isValid())b.remove();}finally{body.onRemoved();}}}
 }
 private static final Map<ServerLevel,Map<Key,Joint>> LIVE=new HashMap<>();
 private static final Map<ServerLevel,Set<Key>> FREE=new HashMap<>();
 private static final Map<ServerLevel,Set<UUID>> UNSAFE=new HashMap<>();
 public static boolean blocked(aerowalker.engine.content.WalkerCoreBlockEntity core){return core.getLevel() instanceof ServerLevel l&&UNSAFE.getOrDefault(l,Set.of()).contains(core.walkerId());}
 private static Vector3d v(Vec3 p){return new Vector3d(p.x,p.y,p.z);}
 private static End end(ServerLevel level,Convoys.Endpoint e,boolean winch){
  if(!level.hasChunkAt(e.pos()))return null;
  if(!(Sable.HELPER.getContaining(level,e.pos()) instanceof ServerSubLevel hull)||hull.isRemoved()||!hull.getUniqueId().equals(e.hull()))return null;
  var state=level.getBlockState(e.pos());
  if(winch?!(state.getBlock() instanceof ChainWinchBlock):!(state.getBlock() instanceof ConvoyCouplerBlock c&&c.physical()))return null;
  var face=state.getValue(BlockStateProperties.FACING);
  Vec3 local=Vec3.atCenterOf(e.pos()).add(Vec3.atLowerCornerOf(face.getNormal()).scale(winch?.44:.22));
  return new End(hull,local,hull.logicalPose().transformPosition(local));
 }
 private static Vector3d offset(double length,boolean first){return new Vector3d((first?-1:1)*length*.5,0,0);}
 private static void damp(GenericConstraintHandle joint,double resistance){
  joint.setMotor(ConstraintJointAxis.ANGULAR_X,0,0,PITCH_ROLL_DAMPING*resistance,false,0);
  joint.setMotor(ConstraintJointAxis.ANGULAR_Y,0,0,YAW_DAMPING*resistance,false,0);
  joint.setMotor(ConstraintJointAxis.ANGULAR_Z,0,0,PITCH_ROLL_DAMPING*resistance,false,0);
 }
 private static Joint create(ServerLevel level,End a,End b){
  if(a.hull==b.hull)return null;
  Vec3 delta=b.world.subtract(a.world);double distance=delta.length();

  if(!Double.isFinite(distance)||distance<MIN||distance>START_MAX)return null;
  var ha=RigidBodyHandle.of(a.hull);var hb=RigidBodyHandle.of(b.hull);
  if(!ha.isValid()||!hb.isValid())return null;
  var ma=a.hull.getMassTracker();var mb=b.hull.getMassTracker();if(ma==null||mb==null||ma.isInvalid()||mb.isInvalid())return null;
  double mass=java.lang.Math.max(1,java.lang.Math.min(64,java.lang.Math.min(ma.getMass(),mb.getMass())*.10));
  if(!Double.isFinite(mass))return null;
  var system=SubLevelPhysicsSystem.get(level);if(system==null)return null;
  var pose=new Pose3d();pose.position().set(v(a.world.lerp(b.world,.5)));
  pose.orientation().rotationTo(new Vector3d(1,0,0),v(delta).normalize());
  var body=new LinkBody(pose,mass,Math.min(LENGTH,distance));var pipeline=system.getPipeline();
  GenericConstraintHandle first=null,second=null;boolean success=false;
  try {
   body.onAddition(system);if(!body.isActive())return null;

   double span=Math.min(LENGTH,distance);
   first=pipeline.addConstraint(a.hull,body,new GenericConstraintConfiguration(v(a.local),offset(span,true),new Quaterniond(),new Quaterniond(),BALL));
   if(first==null||!first.isValid())return null;
   second=pipeline.addConstraint(b.hull,body,new GenericConstraintConfiguration(v(b.local),offset(span,false),new Quaterniond(),new Quaterniond(),BALL));
   if(second==null||!second.isValid())return null;
   first.setContactsEnabled(false);second.setContactsEnabled(false);
   damp(first,1);damp(second,1);
   pipeline.addLinearAndAngularVelocity(body,new Vector3d(ha.getLinearVelocity()).add(hb.getLinearVelocity()).mul(.5),new Vector3d());
   success=true;return new Joint(system,body,first,second,a,b,span);
  } finally {if(!success){try{if(first!=null&&first.isValid())first.remove();}finally{try{if(second!=null&&second.isValid())second.remove();}finally{body.onRemoved();}}}}
 }
 private static boolean matches(Joint j,End a,End b){return j.ea.hull==a.hull&&j.eb.hull==b.hull&&j.ea.local.equals(a.local)&&j.eb.local.equals(b.local);}
 private static boolean tension(End a,End b,double length,double resistance){
  if(a.hull==b.hull)return false;var ha=RigidBodyHandle.of(a.hull);var hb=RigidBodyHandle.of(b.hull);
  if(!ha.isValid()||!hb.isValid())return false;
  var ma=a.hull.getMassTracker();var mb=b.hull.getMassTracker();if(ma==null||mb==null||ma.isInvalid()||mb.isInvalid())return false;
  double am=ma.getMass(),bm=mb.getMass();if(!Double.isFinite(am+bm)||am<=0||bm<=0)return false;
  var delta=v(b.world.subtract(a.world));double distance=delta.length();if(!Double.isFinite(distance))return false;
  if(distance<=length||distance<1e-5)return true;
  delta.div(distance);double separation=new Vector3d(hb.getLinearVelocity()).sub(ha.getLinearVelocity()).dot(delta);
  double amount=WinchLaw.tension(distance,length,separation,am,bm,resistance,.05);
  var impulse=delta.mul(amount);ha.applyLinearAndAngularImpulse(impulse,new Vector3d(),false);hb.applyLinearAndAngularImpulse(new Vector3d(impulse).negate(),new Vector3d(),false);return true;
 }
 public static void tick(ServerLevel level){
  var active=LIVE.computeIfAbsent(level,k->new HashMap<>());var wanted=new HashSet<Key>();var free=FREE.computeIfAbsent(level,k->new HashSet<>());free.clear();
  try{
   for(var link:ConvoyFuelBalance.links(Convoys.get(level)).values()){
    if(!link.physical())continue;var key=Key.of(link);wanted.add(key);
    End a=end(level,link.ahead(),true),b=end(level,link.trailer(),false);Joint j=active.get(key);
    if(a==null||b==null){if(j!=null&&!j.valid()){active.remove(key);j.close();}continue;}
    int[] cfg=aerowalker.legs.MachineSettings.values(level.getBlockEntity(link.ahead().pos()));if(cfg.length!=4)cfg=aerowalker.legs.MachineSettings.defaults(aerowalker.legs.MachineSettings.WINCH);
    double target=WinchLaw.length(link.chainLength(),cfg[2]/100d,cfg[3]/100d),resistance=cfg[1]/100d;
    if(cfg[0]==1){if(j!=null){active.remove(key);j.close();}if(tension(a,b,target,resistance))free.add(key);continue;}
    if(j!=null&&(!j.valid()||!matches(j,a,b))){active.remove(key);j.close();j=null;}
    if(j==null){j=create(level,a,b);if(j!=null)active.put(key,j);continue;}

    double change=java.lang.Math.max(-SETTLE_STEP,java.lang.Math.min(SETTLE_STEP,target-j.span));
    damp(j.a,resistance);damp(j.b,resistance);
    if(java.lang.Math.abs(change)>1e-6){j.span+=change;j.a.setFrame2(offset(j.span,true),new Quaterniond());j.b.setFrame2(offset(j.span,false),new Quaterniond());}
   }
   for(var it=active.entrySet().iterator();it.hasNext();){var e=it.next();if(!wanted.contains(e.getKey())){var j=e.getValue();it.remove();j.close();}}

   var unsafe=new HashSet<UUID>();var links=ConvoyFuelBalance.links(Convoys.get(level)).values();
   for(var l:links)if(l.physical()&&!ready(level,l)){unsafe.add(l.ahead().walker());unsafe.add(l.trailer().walker());}
   boolean changed;do{changed=false;for(var l:links)if(l.physical()&&(unsafe.contains(l.ahead().walker())||unsafe.contains(l.trailer().walker()))){changed|=unsafe.add(l.ahead().walker());changed|=unsafe.add(l.trailer().walker());}}while(changed);
   UNSAFE.put(level,unsafe);
  }catch(Exception ex){}
 }
 public static boolean allowPair(ServerLevel level,Object first,Object second){
  if(!(first instanceof Convoys.Mounted a)||!(second instanceof Convoys.Mounted b))return false;
  End ea=end(level,a.endpoint(),true),eb=end(level,b.endpoint(),false);
  if(ea==null||eb==null||ea.hull==eb.hull)return false;
  double distance=ea.world.distanceTo(eb.world);return Double.isFinite(distance)&&distance>=MIN&&distance<=LENGTH;
 }
 public static boolean allowLink(Convoys state,Object candidate){
  if(!(candidate instanceof Convoys.Link l)||!l.physical())return true;
  if(l.ahead().hull().equals(l.trailer().hull()))return false;
  try{for(var old:ConvoyFuelBalance.links(state).values())if(old.physical()){

    if(old.ahead().hull().equals(l.ahead().hull())||old.trailer().hull().equals(l.trailer().hull()))return false;
  }}catch(ReflectiveOperationException ex){return false;}
  return true;
 }
 static boolean ready(ServerLevel level,Convoys.Link link){var map=LIVE.get(level);var j=map==null?null:map.get(Key.of(link));return FREE.getOrDefault(level,Set.of()).contains(Key.of(link))||j!=null&&j.valid();}
 public static boolean ready(Object a,Object b,Object link){return a instanceof Convoys.Mounted m&&link instanceof Convoys.Link l&&l.physical()&&ready(m.hull().getLevel(),l);}
 public static void unload(LevelEvent.Unload event){if(event.getLevel() instanceof ServerLevel level){LIVE.remove(level);FREE.remove(level);UNSAFE.remove(level);GroundConvoyDrive.clear(level);}}
}
