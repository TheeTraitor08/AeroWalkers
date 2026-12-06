package aerowalker.animation;
import aerowalker.engine.content.*;
import aerowalker.engine.walker.*;
import aerowalker.legs.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import java.util.*;

public final class ArmAnimations {
 private static final String CURVE="AerowalkerArmCurve", ID="AerowalkerAnimationId";
 private static final class Clock {long last=Long.MIN_VALUE; double phase;}
 private static final Map<WalkerCoreBlockEntity,Clock> CLOCKS=new WeakHashMap<>();
 private record Sample(double angle,double rest,long tick){}
 private record Driven(double radians,long tick){}
 private static final Map<LegJointBlockEntity,Driven> DRIVEN=new WeakHashMap<>();
 private static final Map<ServerLevel,Map<UUID,Sample>> SAMPLES=new WeakHashMap<>();
 public static boolean armJoint(LegJointBlockEntity j){return !OffsetterSettings.isOffsetter(j)&&!(j.getBlockState().getBlock() instanceof DynamicFootBlock)&&(j.limbMode()==LimbMode.ARM||j.inArm());}
 public static UUID id(LegJointBlockEntity j,boolean create){var tag=j.getPersistentData();if(tag.hasUUID(ID))return tag.getUUID(ID);if(!create)return null;UUID id=UUID.randomUUID();tag.putUUID(ID,id);j.setChanged();j.sendData();return id;}
 public static int[] curve(LegJointBlockEntity j){int[] v=j.getPersistentData().getIntArray(CURVE);return AnimationProgram.readCurve(v);}
 public static void save(LegJointBlockEntity j,int[] v){if(!AnimationProgram.validCurve(v))return;j.getPersistentData().putIntArray(CURVE,v.clone());j.setChanged();j.sendData();}
 public static double actual(ServerLevel l,UUID id){var map=SAMPLES.get(l);var s=map==null?null:map.get(id);return s==null||l.getGameTime()-s.tick()>3?0:s.angle();}
 public static double rest(ServerLevel l,UUID id){var map=SAMPLES.get(l);var s=map==null?null:map.get(id);return s==null||l.getGameTime()-s.tick()>3?0:s.rest();}
 public static void apply(WalkerCoreBlockEntity c){
  if(!(c.getLevel() instanceof ServerLevel level))return;
  Clock clock=CLOCKS.computeIfAbsent(c,k->new Clock());long now=level.getGameTime();boolean fresh=clock.last!=now;clock.last=now;
  boolean walking=c.isPowered()&&!c.parked&&!c.flying&&!c.swimming&&(Math.abs(c.throttle)+Math.abs(c.strafe)>.04||Math.abs(c.turnRate)>.04);
  if(walking&&fresh){
   double duration=0;int active=0;
   for(var leg:c.walking())if(leg.state==LegRuntime.State.SWING){duration+=Math.max(1,leg.swingTicks);active++;}
   double cycle=active>0?Math.max(6,2*duration/active):40.0;
   clock.phase=(clock.phase+(LegSettings.armSpeed(c)/100.0)/cycle)%1;
  }
  var samples=SAMPLES.computeIfAbsent(level,k->new HashMap<>());samples.values().removeIf(s->now-s.tick()>40);
  for(var limb:c.legs){if(!limb.arm||limb.grip!=null)continue;var b=limb.built;
   boolean manual=WalkerLimbs.limb(c,c.manualLimb)==limb&&now-c.lastInputTime<=20;
   for(int i=0;i<b.angles.length&&i<b.joints.size();i++){
    if(!(level.getBlockEntity(BlockPos.containing(b.joints.get(i).parentPlot)) instanceof LegJointBlockEntity j)||OffsetterSettings.isOffsetter(j)||j.getBlockState().getBlock() instanceof DynamicFootBlock)continue;
    double rest=Math.max(Math.toDegrees(LegSettings.limits(j).min()),Math.min(Math.toDegrees(LegSettings.limits(j).max()),j.restOffset()));
    UUID id=id(j,false);if(id!=null)samples.put(id,new Sample(Math.toDegrees(NativeArmDrive.actualAngle(c,b,i)),rest,now));
    Double target=id==null?null:SequencedAnimatorEntity.target(level,id);boolean sequenced=target!=null;
    int[] curve=curve(j);
    if(target==null&&walking&&!manual&&!limb.heldElsewhere()&&AnimationProgram.enabled(curve))target=AnimationProgram.sample(curve,clock.phase);
    if(!c.isPowered()){DRIVEN.remove(j);continue;}
    if(target==null&&(manual||limb.heldElsewhere())){DRIVEN.remove(j);if(id!=null)samples.put(id,new Sample(Math.toDegrees(NativeArmDrive.actualAngle(c,b,i)),rest,now));continue;}
    if(target==null)target=rest;
    var limits=LegSettings.limits(j);var prior=DRIVEN.get(j);double a=prior!=null&&now-prior.tick()<=2?prior.radians():b.angles[i];if(!Double.isFinite(a))a=b.restOffsets[i];
    double t=GaitLaw.clamp(Math.toRadians(target),limits.min(),limits.max());double speed=.22*LegSettings.jointSpeed(j)*(sequenced?1:Math.max(1,Math.min(3,LegSettings.armSpeed(c)/100.0)));
    b.angles[i]=prior!=null&&prior.tick()==now?prior.radians():GaitLaw.clamp(a+GaitLaw.clamp(t-a,-speed,speed),limits.min(),limits.max());DRIVEN.put(j,new Driven(b.angles[i],now));
    if(id!=null)samples.put(id,new Sample(Math.toDegrees(NativeArmDrive.actualAngle(c,b,i)),rest,now));
   }
  }
 }
}
