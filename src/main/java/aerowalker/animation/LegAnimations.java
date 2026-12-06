package aerowalker.animation;
import aerowalker.engine.content.*;
import aerowalker.engine.walker.*;
import aerowalker.legs.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import java.util.*;

public final class LegAnimations {
 private static final String KEY="AerowalkerLegCurves",MASK="AerowalkerLegCurveMask";
 private static final int N=LegCurveProfile.N;
 private static final class Trace {final int[] data=new int[LegCurveProfile.SIZE];final boolean[] seen=new boolean[LegCurveProfile.SIZE];long last=Long.MIN_VALUE;}
 private static final Map<LegJointBlockEntity,Trace> TRACES=new WeakHashMap<>();
 private record Driven(double radians,long tick,int mode){}
 private static final Map<LegJointBlockEntity,Driven> DRIVEN=new WeakHashMap<>();
 public static LegCurveProfile profile(LegJointBlockEntity j){
  int[] ref=new int[LegCurveProfile.SIZE];Arrays.fill(ref,j.restOffset());int observed=0;Trace tr=TRACES.get(j);
  if(tr!=null)for(int m=0;m<3;m++){int count=0;for(int i=0;i<N;i++)if(tr.seen[m*N+i])count++;if(count==0)continue;if(count>=2)observed|=1<<m;
   for(int i=0;i<N;i++){int at=m*N+i;if(tr.seen[at]){ref[at]=tr.data[at];continue;}int before=1,after=1;while(!tr.seen[m*N+Math.floorMod(i-before,N)])before++;while(!tr.seen[m*N+(i+after)%N])after++;ref[at]=(int)Math.round((tr.data[m*N+Math.floorMod(i-before,N)]*after+tr.data[m*N+(i+after)%N]*before)/(double)(before+after));}
  }
  int[] saved=j.getPersistentData().getIntArray(KEY);if(saved.length!=LegCurveProfile.SIZE)saved=ref.clone();int mask=j.getPersistentData().getInt(MASK)&7;var p=new LegCurveProfile(mask,saved,ref,observed);return p.valid()?p:LegCurveProfile.empty();
 }
 public static void save(LegJointBlockEntity j,LegCurveProfile p){if(!p.valid())return;j.getPersistentData().putIntArray(KEY,p.values().clone());j.getPersistentData().putInt(MASK,p.enabled());j.setChanged();j.sendData();}
 private static double phase(WalkerCoreBlockEntity c,LegRuntime l,int mode,long now){
  if(mode==1)return LegCurveProfile.cycle(c.swimPhase/(2*Math.PI)+l.order*.25+(l.side>0?.5:0));
  if(mode==2)return LegCurveProfile.cycle(now/40.0+l.order*.25);
  double duration=Math.max(1,l.swingTicks);
  if(l.state==LegRuntime.State.SWING)return .5*GaitLaw.clamp((now-l.swingStart)/duration,0,.999);
  return .5+.5*GaitLaw.clamp((now-l.landedAt)/duration,0,.999);
 }
 public static double[] pose(WalkerCoreBlockEntity c,LegRuntime leg,double[] original){
  double[] result=original.clone();
  if(!(c.getLevel() instanceof ServerLevel level)||!c.isPowered()||c.parked||c.folded)return result;
  if(FootContactDrive.standaloneGround(c)&&c.stanceCount==0&&c.lastFallSpeed>.20)return result;
  int mode=c.flying?2:c.swimming?1:0;long now=level.getGameTime();boolean moving=mode!=0||Math.abs(c.throttle)+Math.abs(c.strafe)+Math.abs(c.turnRate)>.04;
  if(leg.arm||leg.configuredArm||leg.grip!=null||leg.manualFoot!=null||leg.heldElsewhere())return result;
  {var b=leg.built;double phase=phase(c,leg,mode,now);
   for(int i=0;i<b.angles.length&&i<b.joints.size();i++){
    if(!(level.getBlockEntity(BlockPos.containing(b.joints.get(i).parentPlot)) instanceof LegJointBlockEntity j)||OffsetterSettings.isOffsetter(j)||j.getBlockState().getBlock() instanceof DynamicFootBlock)continue;
    int mask=j.getPersistentData().getInt(MASK)&7;int[] values=j.getPersistentData().getIntArray(KEY);boolean enabled=(mask&(1<<mode))!=0&&values.length==LegCurveProfile.SIZE;
    if(!moving||!enabled){DRIVEN.remove(j);if(moving&&Double.isFinite(b.angles[i])){var trace=TRACES.computeIfAbsent(j,k->new Trace());if(trace.last!=now){trace.last=now;int bin=mode*N+LegCurveProfile.bin(phase);trace.data[bin]=(int)Math.round(GaitLaw.clamp(Math.toDegrees(b.angles[i]),-175,175));trace.seen[bin]=true;}}continue;}
    int[] curve=Arrays.copyOfRange(values,mode*N,(mode+1)*N);if(!AnimationProgram.validCurve(curve))continue;
    var limits=LegSettings.limits(j);double target=GaitLaw.clamp(Math.toRadians(AnimationProgram.sample(curve,phase)),limits.min(),limits.max());var prior=DRIVEN.get(j);double from=prior!=null&&prior.mode()==mode&&now-prior.tick()<=2?prior.radians():b.angles[i];if(!Double.isFinite(from))from=b.restOffsets[i];double step=GaitLaw.jointStep(false,c.gear)*LegSettings.jointSpeed(j);
    double angle=prior!=null&&prior.mode()==mode&&prior.tick()==now?prior.radians():GaitLaw.clamp(from+GaitLaw.clamp(target-from,-step,step),limits.min(),limits.max());result[i]=angle;DRIVEN.put(j,new Driven(angle,now,mode));
   }
  }
  return result;
 }
}
