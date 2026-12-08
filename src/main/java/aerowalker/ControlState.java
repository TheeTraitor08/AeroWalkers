package aerowalker;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import aerowalker.engine.walker.WalkerBrain;
import aerowalker.engine.walker.WalkerFlight;
import aerowalker.legs.MachineSettings;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.Direction;
import java.util.*;
public final class ControlState {
 private static final Map<WalkerCoreBlockEntity,Long> MANUAL=Collections.synchronizedMap(new WeakHashMap<>());
 private static final Map<WalkerCoreBlockEntity,Boolean> TOP_OWNED=Collections.synchronizedMap(new WeakHashMap<>());
 private static final Map<WalkerCoreBlockEntity,Command> ACTIVE=Collections.synchronizedMap(new WeakHashMap<>());
 public record Command(double throttle,double steer,double strafe,int height){}
 public static void manual(WalkerCoreBlockEntity c){if(c.getLevel()!=null)MANUAL.put(c,c.getLevel().getGameTime());ACTIVE.remove(c);TOP_OWNED.remove(c);}
 public static Command get(WalkerCoreBlockEntity c){return c.parked?null:ACTIVE.get(c);}
 public static void parked(WalkerCoreBlockEntity c){ACTIVE.remove(c);}
 public static void update(WalkerCoreBlockEntity c,ServerSubLevel sub){
  long t=sub.getLevel().getGameTime();Command previous=ACTIVE.remove(c);boolean manual=t-MANUAL.getOrDefault(c,t-100)<12;
  Direction front=aerowalker.legs.LegSettings.forward(c);
  Direction[] faces={front,front.getOpposite(),front.getCounterClockWise(),front.getClockWise(),Direction.UP,Direction.DOWN};
  double[] action=new double[MachineSettings.ACTIONS.length];boolean present=false,hasFlight=false;
  for(var a:sub.getPlot().getBlockEntityActors())if(a instanceof ControllerEntity e&&!e.isRemoved()){
   present=true;int[] cfg=MachineSettings.values(e);for(int i=0;i<6;i++){int channel=cfg[i];if(channel==0)continue;if(channel==5)hasFlight=true;double signal=Math.min(e.signal(faces[i]),cfg[i+6])/(double)cfg[i+6];action[channel]=Math.max(action[channel],signal);}
  }
  if(manual||!present||!c.isPowered()||c.parked)return;
  double throttle=action[1]-action[2],steer=action[3]-action[4];int height=(int)Math.round(action[5]*15);boolean owned=Boolean.TRUE.equals(TOP_OWNED.get(c));
  boolean any=Arrays.stream(action,1,action.length).anyMatch(v->v>0);
  var axes=aerowalker.legs.RedstoneDrive.axes(steer,action[8]>0,action[11],action[12]);
  steer=axes.steer();double strafe=axes.strafe(),sideKey=axes.sideKey();boolean crab=axes.crab();
  if(height==0&&owned){TOP_OWNED.remove(c);if(c.flying)WalkerFlight.toggle(c,sub,c.walking(),true);}
  if(height>0&&hasFlight){if(!owned){TOP_OWNED.put(c,true);if(!c.flying)WalkerFlight.toggle(c,sub,c.walking(),true);}if(c.flying)c.hoverHeight=2+6*(height-1)/14.0;}
  if(!any&&!owned&&previous==null)return;
  int gear=WalkerBrain.maxGear(c.walkerRpm());
  int keys=(throttle>0?WalkerBrain.KEY_FORWARD:throttle<0?WalkerBrain.KEY_BACK:0)|(sideKey>0?WalkerBrain.KEY_LEFT:sideKey<0?WalkerBrain.KEY_RIGHT:0)|(action[6]>0?WalkerBrain.KEY_JUMP:0)|(action[7]>0?WalkerBrain.KEY_GALLOP:0)|(crab?WalkerBrain.KEY_CRAB:0)|(action[9]>0?WalkerBrain.KEY_UP:0)|(action[10]>0?WalkerBrain.KEY_DOWN:0)|(gear<<WalkerBrain.GEAR_SHIFT);
  c.receiveInput(keys,t);if(any)ACTIVE.put(c,new Command(throttle,steer,strafe,height));
 }
}
