package aerowalker.legs;

import aerowalker.engine.content.*;
import aerowalker.engine.WalkersConfig;
import aerowalker.engine.walker.BuiltLegAssembler;
import aerowalker.engine.walker.WalkerAssembler;
import aerowalker.engine.walker.WalkerTracker;
import aerowalker.engine.walker.WalkerDeferred;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.constraint.*;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.simulated_team.simulated.util.SimAssemblyHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import java.util.*;

public final class StandaloneLimb {
 private static final String KEY="AerowalkerStandaloneLimb";
 private static final Set<ConstraintJointAxis> LOCKED=EnumSet.of(ConstraintJointAxis.LINEAR_X,ConstraintJointAxis.LINEAR_Y,ConstraintJointAxis.LINEAR_Z,ConstraintJointAxis.ANGULAR_Y,ConstraintJointAxis.ANGULAR_Z);
 private record Live(UUID child,ServerSubLevel parent,GenericConstraintHandle handle){}
 private record ReturnRequest(UUID player,long until){}
 private static final Map<LegJointBlockEntity,ReturnRequest> RETURNS=new WeakHashMap<>();
 private record AssemblyRequest(UUID player,long until){}
 private static final Map<WalkerCoreBlockEntity,AssemblyRequest> ASSEMBLIES=new WeakHashMap<>();
 private static final Map<LegJointBlockEntity,ReturnRequest> DISASSEMBLIES=new WeakHashMap<>();
 private static final Set<LegJointBlockEntity> CORE_RETURNS=Collections.newSetFromMap(new WeakHashMap<>());
 private static final Map<LegJointBlockEntity,Long> LAST_TICK=new WeakHashMap<>();
 private static final Map<LegJointBlockEntity,Live> LIVE=new WeakHashMap<>();
 private static final Map<LegJointBlockEntity,Long> RETRY=new WeakHashMap<>();
 public static boolean isStandalone(LegJointBlockEntity j){return j.getPersistentData().contains(KEY);}
 private static Vector3d vector(Vec3 v){return new Vector3d(v.x,v.y,v.z);}
 private static Vec3 axis(LegJointBlock joint,Direction facing,Direction mount){
  if(joint.isSwivel())return Vec3.atLowerCornerOf(facing.getNormal());

  Vec3 inward=Vec3.atLowerCornerOf(facing.getOpposite().getNormal());
  Vec3 side=Vec3.atLowerCornerOf(mount.getNormal());
  Vec3 projected=side.subtract(inward.scale(side.dot(inward)));
  if(projected.lengthSqr()>.5)return projected.normalize();
  return switch(facing.getOpposite()){case EAST->new Vec3(0,0,-1);case WEST->new Vec3(0,0,1);case NORTH->new Vec3(-1,0,0);default->new Vec3(1,0,0);};
 }
 private static void say(ServerPlayer p,String text){if(p!=null)p.displayClientMessage(Component.literal(text),true);}
 public static boolean canStart(LegJointBlockEntity joint){
  if(joint.child()!=null||joint.getLevel()==null||!(joint.getBlockState().getBlock() instanceof LegJointBlock)||joint.getBlockState().getBlock() instanceof DynamicFootBlock)return false;
  var containing=Sable.HELPER.getContaining(joint.getLevel(),joint.getBlockPos());

  if(containing!=null&&PhysicalLegs.isManaged(joint.getLevel(),containing))return false;
  var pos=joint.getBlockPos();var face=joint.getBlockState().getValue(LegJointBlock.FACING);
  return NativeHoneyGlue.hasLimb(joint.getLevel(),pos,pos.relative(face));
 }
 public static boolean tryAssemble(ServerPlayer player,LegJointBlockEntity joint,boolean announce){
  if(!(joint.getLevel() instanceof ServerLevel level)||!canStart(joint))return false;
  var pos=joint.getBlockPos();var face=joint.getBlockState().getValue(LegJointBlock.FACING);var seed=pos.relative(face);
  if(player==null||!player.mayBuild()||!level.mayInteract(player,pos)||Sable.HELPER.distanceSquaredWithSubLevels(level,player.position(),Vec3.atCenterOf(pos))>100)return false;
  var mount=joint.locked()!=null?joint.locked():!level.getBlockState(pos.relative(face.getOpposite())).isAir()?face.getOpposite():LegJointBlock.mountSide(level,pos,face);
  if(mount==null)mount=face.getOpposite();
  if(level.getBlockState(pos.relative(mount)).isAir()){say(player,"Attach the hinge to a support first.");return false;}
  var parent=Sable.HELPER.getContaining(level,pos);
  try{

   var support=pos.relative(mount);if(NativeHoneyGlue.regions(level,seed).stream().allMatch(g->g.contains(support))){say(player,"Honey Glue crosses the stationary support. Select the moving side only.");return false;}
   var cells=NativeHoneyGlue.movingTree(level,pos,seed,pos.relative(mount));
   if(cells.isEmpty()||cells.size()>WalkersConfig.maxBlocks()){say(player,"Limb selection is empty or exceeds the configured limit ("+WalkersConfig.maxBlocks()+" blocks).");return false;}
   for(BlockPos cell:cells){
    if(cell.equals(pos)||cell.equals(pos.relative(mount))||Sable.HELPER.getContaining(level,cell)!=parent||!level.hasChunkAt(cell)||!level.mayInteract(player,cell)||level.getBlockEntity(cell) instanceof WalkerCoreBlockEntity||level.getBlockEntity(cell) instanceof LegJointBlockEntity other&&other.child()!=null){say(player,"The moving limb contains a support or an already simulated joint.");return false;}
   }
   var glue=NativeHoneyGlue.touching(level,cells);var complete=NativeHoneyGlue.captureMoves(level,cells);var savedGlue=NativeHoneyGlue.remember(glue,pos);
   var child=dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(level,seed,cells,dev.ryanhcode.sable.companion.math.BoundingBox3i.from(cells));
   if(child==null||child.isRemoved())return false;
   var offset=child.getPlot().getCenterBlock().subtract(seed);BlockPos anchor=pos.offset(offset);
   NativeHoneyGlue.transferMoves(level,complete,offset);

   Vec3 axis=axis((LegJointBlock)joint.getBlockState().getBlock(),face,mount);
   if(OffsetterSettings.isOffsetter(joint))axis=OffsetterSettings.axis(joint);
   else if(HingeOrientation.explicit(joint)!=null)axis=Vec3.atLowerCornerOf(HingeOrientation.explicit(joint).getNormal());
   CompoundTag tag=new CompoundTag();tag.putUUID("child",child.getUniqueId());tag.putLong("anchor",anchor.asLong());tag.putDouble("ax",axis.x);tag.putDouble("ay",axis.y);tag.putDouble("az",axis.z);tag.put("glue",savedGlue);
   joint.getPersistentData().put(KEY,tag);joint.setChild(child.getUniqueId(),axis,mount);joint.setChanged();joint.sendData();
   LAST_TICK.remove(joint);RETRY.remove(joint);tick(joint);
   if(!LIVE.containsKey(joint)){

    try{SimAssemblyHelper.disassembleSubLevel(level,child,anchor,pos,Rotation.NONE,false);NativeHoneyGlue.restore(level,savedGlue,pos);joint.getPersistentData().remove(KEY);joint.setChild(null,null,mount);joint.setChanged();joint.sendData();RETRY.remove(joint);say(player,"Native hinge could not be created. Limb restored to its blocks.");}
    catch(RuntimeException rollback){say(player,"Native hinge creation and rollback failed. Do not remove this hinge; restore the test world backup.");}
    return false;
   }
   if(announce)say(player,OffsetterSettings.isOffsetter(joint)?"Fixed offset assembled.":"Limb simulated. Use the Tuner to adjust it.");return true;
  }catch(RuntimeException ex){say(player,"Limb assembly could not finish: "+ex.getMessage());return false;}
 }

 public static boolean retargetOffset(LegJointBlockEntity joint,OffsetRotation rotation){
  if(!(joint.getLevel() instanceof ServerLevel level)||!OffsetterSettings.isOffsetter(joint)||!isStandalone(joint)||joint.isRemoved()||RETURNS.containsKey(joint)||DISASSEMBLIES.containsKey(joint)||CORE_RETURNS.contains(joint))return false;
  var container=SubLevelContainer.getContainer(level);var tag=joint.getPersistentData().getCompound(KEY);
  if(container==null||!tag.hasUUID("child")||!tag.getUUID("child").equals(joint.child())||!(container.getSubLevel(joint.child()) instanceof ServerSubLevel child)||child.isRemoved())return false;
  var containing=Sable.HELPER.getContaining(level,joint.getBlockPos());var parent=containing instanceof ServerSubLevel ps?ps:null;
  if(parent!=null&&(parent.isRemoved()||PhysicalLegs.isManaged(level,parent)))return false;
  var anchor=Vec3.atCenterOf(BlockPos.of(tag.getLong("anchor")));var pivot=Vec3.atCenterOf(joint.getBlockPos());var world=parent==null?pivot:parent.logicalPose().transformPosition(pivot);
  if(child.logicalPose().transformPosition(anchor).distanceTo(world)>.25)return false;
  var a=rotation.axis();var unit=new Vector3d(a[0],a[1],a[2]);var old=LIVE.get(joint);
  var previous=new Vector3d(tag.getDouble("ax"),tag.getDouble("ay"),tag.getDouble("az"));

  if(old!=null&&old.handle.isValid()&&old.parent==parent&&old.child.equals(joint.child())&&previous.distanceSquared(unit)<1e-12)return true;
  GenericConstraintHandle next=null;
  try{
   var frame=new Quaterniond().rotationTo(new Vector3d(1,0,0),unit);
   next=container.physicsSystem().getPipeline().addConstraint(parent,child,new GenericConstraintConfiguration(vector(pivot),vector(anchor),frame,new Quaterniond(frame),LOCKED));
   if(next==null||!next.isValid())return false;
   next.setContactsEnabled(parent==null);
   double angle=rotation.angle();next.setLimit(ConstraintJointAxis.ANGULAR_X,angle-.0005,angle+.0005);

   release(joint);LIVE.put(joint,new Live(joint.child(),parent,next));
   tag.putDouble("ax",a[0]);tag.putDouble("ay",a[1]);tag.putDouble("az",a[2]);joint.getPersistentData().put(KEY,tag);joint.setChild(joint.child(),new Vec3(a[0],a[1],a[2]),joint.locked());joint.setChanged();LAST_TICK.remove(joint);RETRY.remove(joint);return true;
  }catch(RuntimeException ex){if(next!=null&&next.isValid())next.remove();return false;}
 }
 public static void tick(LegJointBlockEntity joint){
  if(!(joint.getLevel() instanceof ServerLevel level)||!isStandalone(joint)||joint.isRemoved())return;
  long tick=level.getGameTime();if(Objects.equals(LAST_TICK.put(joint,tick),tick))return;
  var containing=Sable.HELPER.getContaining(level,joint.getBlockPos());
  ServerSubLevel parent=containing instanceof ServerSubLevel ps?ps:null;
  if(parent!=null&&(parent.isRemoved()||PhysicalLegs.isManaged(level,parent))){release(joint);return;}
  var tag=joint.getPersistentData().getCompound(KEY);if(!tag.hasUUID("child"))return;
  UUID id=tag.getUUID("child");if(!id.equals(joint.child())){release(joint);return;}
  var container=SubLevelContainer.getContainer(level);if(container==null)return;
  if(!(container.getSubLevel(id) instanceof ServerSubLevel child)||child.isRemoved()){release(joint);return;}
  BlockPos anchor=BlockPos.of(tag.getLong("anchor"));var local=Vec3.atCenterOf(anchor);var localParent=Vec3.atCenterOf(joint.getBlockPos());var world=parent==null?localParent:parent.logicalPose().transformPosition(localParent);
  Live live=LIVE.get(joint);
  if(live==null||!live.child.equals(id)||live.parent!=parent||!live.handle.isValid()){
   release(joint);long now=level.getGameTime();if(now<RETRY.getOrDefault(joint,Long.MIN_VALUE))return;RETRY.put(joint,now+20);

   if(child.logicalPose().transformPosition(local).distanceTo(world)>.25)return;
   var unit=new Vector3d(tag.getDouble("ax"),tag.getDouble("ay"),tag.getDouble("az"));if(unit.lengthSquared()<.5||!unit.isFinite())return;unit.normalize();

   var frame=new Quaterniond().rotationTo(new Vector3d(1,0,0),unit);
   try{
    var handle=container.physicsSystem().getPipeline().addConstraint(parent,child,new GenericConstraintConfiguration(vector(localParent),vector(local),frame,new Quaterniond(frame),LOCKED));
    if(handle==null||!handle.isValid())return;

    handle.setContactsEnabled(parent==null);live=new Live(id,parent,handle);LIVE.put(joint,live);
   }catch(RuntimeException ex){return;}
  }
  var request=RETURNS.get(joint);
  if(request!=null&&tick>request.until){RETURNS.remove(joint);say(level.getServer().getPlayerList().getPlayer(request.player),"Limb could not return to its rest position; left assembled.");request=null;}
  var limits=LegSettings.limits(joint);double lo=limits.min(),hi=limits.max();
  if(request!=null){lo=Math.min(lo,-.001);hi=Math.max(hi,.001);}if(hi-lo<.001){lo-=.0005;hi+=.0005;}
  double angle=request!=null?0:Math.max(lo,Math.min(hi,(OffsetterSettings.isOffsetter(joint)?OffsetterSettings.angle(joint):Math.toRadians(joint.restOffset()))));
  double mass=child.getMassTracker()==null?1:child.getMassTracker().getMass();if(!Double.isFinite(mass)||mass<1)mass=1;

  var unit=new Vector3d(tag.getDouble("ax"),tag.getDouble("ay"),tag.getDouble("az")).normalize();
  double inertia=child.getMassTracker()==null?mass:child.getMassTracker().getInertiaTensor().transform(unit,new Vector3d()).dot(unit);
  if(!Double.isFinite(inertia)||inertia<1)inertia=1;
  double gravity=dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData.getGravity(level).length();
  double lever=Math.max(.5,Math.sqrt(inertia/mass)*2);double chainMass=mass;for(var actor:child.getPlot().getBlockEntityActors())if(actor instanceof LegJointBlockEntity next&&isStandalone(next))chainMass+=descendantMass(level,next,new HashSet<>(Set.of(id)),0);
  var gains=SupportLaw.nativeGains(64,gravity,0,chainMass,inertia,lever,false);double strength=gains.stiffness(),damping=gains.damping();
  live.handle.setLimit(ConstraintJointAxis.ANGULAR_X,lo,hi);live.handle.setMotor(ConstraintJointAxis.ANGULAR_X,angle,strength,damping,true,gains.torque());
  if(request!=null){
   var expected=request;

   WalkerDeferred.later(()->{
    if(joint.isRemoved()||RETURNS.get(joint)!=expected||child.isRemoved())return;
    var player=level.getServer().getPlayerList().getPlayer(expected.player);
    if(player==null||player.level()!=level||!player.mayBuild()||!level.mayInteract(player,joint.getBlockPos())){RETURNS.remove(joint);return;}
    if(Sable.HELPER.getContaining(level,joint.getBlockPos())!=parent){RETURNS.remove(joint);return;}
    finishReturn(player,joint,child,parent);
   });
  }
 }
 private static double descendantMass(ServerLevel level,LegJointBlockEntity joint,Set<UUID> seen,int depth){
  if(depth>128||joint.child()==null||!seen.add(joint.child()))return 0;var c=SubLevelContainer.getContainer(level);if(c==null||!(c.getSubLevel(joint.child()) instanceof ServerSubLevel child)||child.isRemoved())return 0;
  var tracker=child.getMassTracker();double mass=tracker!=null&&!tracker.isInvalid()&&Double.isFinite(tracker.getMass())?Math.max(0,tracker.getMass()):0;
  for(var actor:child.getPlot().getBlockEntityActors())if(actor instanceof LegJointBlockEntity next&&isStandalone(next))mass+=descendantMass(level,next,seen,depth+1);return mass;
 }
 public static void release(LegJointBlockEntity j){var live=LIVE.remove(j);if(live!=null&&live.handle.isValid())live.handle.remove();}
 public static void unload(net.neoforged.neoforge.event.level.LevelEvent.Unload event){for(var j:new ArrayList<>(LIVE.keySet()))if(j.getLevel()==event.getLevel())release(j);ASSEMBLIES.keySet().removeIf(c->c.getLevel()==event.getLevel());CORE_RETURNS.removeIf(j->j.getLevel()==event.getLevel());DISASSEMBLIES.keySet().removeIf(j->j.getLevel()==event.getLevel());}

 public static boolean disassemble(ServerPlayer p,LegJointBlockEntity joint){
  if(!(joint.getLevel() instanceof ServerLevel level)||!isStandalone(joint)||!p.mayBuild()||!level.mayInteract(p,joint.getBlockPos()))return false;
  var tag=joint.getPersistentData().getCompound(KEY);if(!tag.hasUUID("child"))return false;
  var container=SubLevelContainer.getContainer(level);if(container==null||!(container.getSubLevel(tag.getUUID("child")) instanceof ServerSubLevel child)||child.isRemoved()){say(p,"Limb not loaded; do not remove the hinge.");return false;}
  if(RETURNS.containsKey(joint)){RETURNS.remove(joint);say(p,"Limb return cancelled.");return true;}
  if(DISASSEMBLIES.remove(joint)!=null){say(p,"Limb tree return cancelled.");return true;}
  var leaf=leaf(level,joint,new HashSet<>(),0);
  if(leaf==null){say(p,"Nested limb is unloaded. No blocks moved.");return false;}
  if(leaf!=joint){DISASSEMBLIES.put(joint,new ReturnRequest(p.getUUID(),level.getGameTime()+1200));say(p,"Returning nested limbs from the foot toward the root.");return true;}
  RETURNS.put(joint,new ReturnRequest(p.getUUID(),level.getGameTime()+200));
  say(p,"Returning limb to its assembly position.");return true;
 }
 private static boolean finishReturn(ServerPlayer p,LegJointBlockEntity joint,ServerSubLevel child,ServerSubLevel parent){
  if(!(joint.getLevel() instanceof ServerLevel level))return false;
  var tag=joint.getPersistentData().getCompound(KEY);var anchor=BlockPos.of(tag.getLong("anchor"));var pos=joint.getBlockPos();
  var handle=RigidBodyHandle.of(child);var q=new Quaterniond(child.logicalPose().orientation());
  Vec3 world=Vec3.atCenterOf(pos);var relativeAngular=handle==null?new Vector3d():new Vector3d(handle.getAngularVelocity());
  if(parent!=null){q=new Quaterniond(parent.logicalPose().orientation()).invert().mul(q);world=parent.logicalPose().transformPosition(world);var ph=RigidBodyHandle.of(parent);if(ph==null||!ph.isValid())return false;relativeAngular.sub(ph.getAngularVelocity());}
  if(Math.abs(q.w())<.9998||child.logicalPose().transformPosition(Vec3.atCenterOf(anchor)).distanceTo(world)>.10||handle==null||!handle.isValid()||(parent==null&&handle.getLinearVelocity().lengthSquared()>.04)||relativeAngular.lengthSquared()>.04)return false;
  int count=0;Set<BlockPos> returned=new LinkedHashSet<>();
  for(var holder:child.getPlot().getLoadedChunks()){
   var b=holder.getBoundingBox();if(b==null)continue;
   for(int x=b.minX();x<=b.maxX();x++)for(int y=b.minY();y<=b.maxY();y++)for(int z=b.minZ();z<=b.maxZ();z++){
    var from=new BlockPos(x+holder.getPos().getMinBlockX(),y,z+holder.getPos().getMinBlockZ());if(level.getBlockState(from).isAir())continue;
    returned.add(from);var dest=pos.offset(from.subtract(anchor));
    ++count;
    if(!level.hasChunkAt(dest)||!level.mayInteract(p,dest)||!level.getBlockState(dest).isAir()||level.getBlockEntity(from) instanceof LegJointBlockEntity other&&other.child()!=null){RETURNS.remove(joint);say(p,"Return space is blocked or contains another simulated joint. No blocks moved.");return false;}
   }
  }
  if(count==0){RETURNS.remove(joint);return false;}
  boolean coreReturn=CORE_RETURNS.contains(joint);int savedOffset=joint.restOffset();var liveGlue=NativeHoneyGlue.remember(NativeHoneyGlue.touching(level,returned),anchor);
  RETURNS.remove(joint);release(joint);
  try{SimAssemblyHelper.disassembleSubLevel(level,child,anchor,pos,Rotation.NONE,true);NativeHoneyGlue.restore(level,liveGlue,pos);NativeHoneyGlue.restore(level,tag.getList("glue",10),pos);joint.getPersistentData().remove(KEY);joint.setChild(null,null,joint.mount());joint.setRestOffset(coreReturn?savedOffset:0);CORE_RETURNS.remove(joint);joint.setChanged();joint.sendData();RETRY.remove(joint);if(!coreReturn)say(p,"Limb returned to blocks.");return true;}
  catch(RuntimeException ex){say(p,"Could not return limb: "+ex.getMessage());return false;}
 }

 public static Iterable<SubLevel> dependencies(LegJointBlockEntity joint){
  if(!isStandalone(joint)||!(joint.getLevel() instanceof ServerLevel level))return List.of();
  var c=SubLevelContainer.getContainer(level);if(c==null||joint.child()==null)return List.of();
  var child=c.getSubLevel(joint.child());return child!=null&&!child.isRemoved()?List.of(child):List.of();
 }
 public static boolean containsStandalone(ServerLevel level,BlockPos core){return !roots(level,core).isEmpty();}
 private static List<LegJointBlockEntity> roots(ServerLevel level,BlockPos core){
  var result=new ArrayList<LegJointBlockEntity>();
  for(var pos:BuiltLegAssembler.chassisSelection(level,core))
   if(level.getBlockEntity(pos) instanceof LegJointBlockEntity j&&isStandalone(j))result.add(j);
  return result;
 }

 public static boolean requestCoreAssembly(ServerPlayer player,WalkerCoreBlockEntity c,ServerLevel level){
  if(Sable.HELPER.getContaining(level,c.getBlockPos())!=null||c.isAssembled()||!player.mayBuild()||!level.mayInteract(player,c.getBlockPos())||Sable.HELPER.distanceSquaredWithSubLevels(level,player.position(),Vec3.atCenterOf(c.getBlockPos()))>100)return false;
  if(ASSEMBLIES.containsKey(c))return true;
  if(roots(level,c.getBlockPos()).isEmpty())return false;
  ASSEMBLIES.put(c,new AssemblyRequest(player.getUUID(),level.getGameTime()+1200));say(player,"Preparing simulated limbs for Walker Core assembly.");return true;
 }

 private static LegJointBlockEntity leaf(ServerLevel level,LegJointBlockEntity joint,Set<UUID> seen,int depth){
  var container=SubLevelContainer.getContainer(level);
  if(container==null)return null;
  while(joint.child()!=null&&seen.add(joint.child())){
   if(!(container.getSubLevel(joint.child()) instanceof ServerSubLevel child)||child.isRemoved())return null;
   LegJointBlockEntity deeper=null;
   for(var actor:child.getPlot().getBlockEntityActors())if(actor instanceof LegJointBlockEntity next&&next.child()!=null){if(!isStandalone(next))return null;deeper=next;break;}
   if(deeper==null)return joint;
   joint=deeper;
  }
  return null;
 }
 public static void onServerTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event){
  for(var entry:new ArrayList<>(DISASSEMBLIES.entrySet())){
   var root=entry.getKey();var req=entry.getValue();if(root==null||!(root.getLevel() instanceof ServerLevel level)||level.getServer()!=event.getServer())continue;
   var player=level.getServer().getPlayerList().getPlayer(req.player());
   if(root.isRemoved()||!isStandalone(root)||player==null||player.level()!=level||level.getGameTime()>req.until()){DISASSEMBLIES.remove(root);continue;}
   if(level.getGameTime()%5!=0)continue;
   var next=leaf(level,root,new HashSet<>(),0);
   if(next==null||!player.mayBuild()||!level.mayInteract(player,next.getBlockPos())){DISASSEMBLIES.remove(root);say(player,"Nested limb return stopped safely.");continue;}
   if(!RETURNS.containsKey(next))RETURNS.put(next,new ReturnRequest(player.getUUID(),Math.min(req.until(),level.getGameTime()+240)));
   if(next==root)DISASSEMBLIES.remove(root);
  }
  for(var entry:new ArrayList<>(ASSEMBLIES.entrySet())){
   var core=entry.getKey();var request=entry.getValue();if(core==null||!(core.getLevel() instanceof ServerLevel level)||level.getServer()!=event.getServer()){continue;}
   var player=level.getServer().getPlayerList().getPlayer(request.player());
   if(core.isRemoved()||core.isAssembled()||player==null||player.level()!=level||!player.mayBuild()||!level.mayInteract(player,core.getBlockPos())||level.getGameTime()>request.until()){
    ASSEMBLIES.remove(core);if(player!=null)say(player,"Core assembly stopped: incomplete limb return or unavailable structure.");continue;
   }
   if(level.getGameTime()%5!=0)continue;
   var roots=roots(level,core.getBlockPos());
   if(roots.isEmpty()){
    ASSEMBLIES.remove(core);boolean prior=LegSettings.nativeAttached(core);LegSettings.nativeAttached(core,true);var error=aerowalker.engine.walker.WalkerAssemblyShow.begin(level,core.getBlockPos(),player);if(error!=null){LegSettings.nativeAttached(core,prior);player.displayClientMessage(error,false);}continue;
   }
   var joint=leaf(level,roots.get(0),new HashSet<>(),0);
   if(joint==null){ASSEMBLIES.remove(core);say(player,"Core assembly stopped: a nested limb is unloaded or not independently managed.");continue;}
   if(RETURNS.containsKey(joint))continue;
   if(CORE_RETURNS.contains(joint)){CORE_RETURNS.remove(joint);ASSEMBLIES.remove(core);say(player,"Core assembly stopped: a limb could not return safely.");continue;}
   if(!level.mayInteract(player,joint.getBlockPos())){ASSEMBLIES.remove(core);continue;}
   CORE_RETURNS.add(joint);RETURNS.put(joint,new ReturnRequest(player.getUUID(),Math.min(request.until(),level.getGameTime()+240)));
  }
 }
}
