package aerowalker.legs;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import aerowalker.engine.walker.LegRuntime;
import dev.ryanhcode.sable.companion.math.Pose3dc;

public final class AdaptiveGait {
 private AdaptiveGait(){}
 private static void unplant(WalkerCoreBlockEntity c,LegRuntime l,Pose3dc pose){
  l.anchor=pose.transformPosition(l.restFootLocal(c.getBlockPos()));

  l.grounded=false;l.state=LegRuntime.State.STANCE;l.swingFrom=l.anchor;l.swingTo=l.anchor;l.swingTicks=1;l.swingHeight=0;
 }

 public static void preparePlanner(WalkerCoreBlockEntity c,dev.ryanhcode.sable.sublevel.ServerSubLevel hull,Pose3dc pose){
  for(var l:c.walking()){
   boolean incomplete=l.anchor==null||(l.state==LegRuntime.State.SWING&&(l.swingFrom==null||l.swingTo==null||l.swingTicks<=0));
   if(incomplete)unplant(c,l,pose);
   else {
    if(l.swingFrom==null)l.swingFrom=l.anchor;
    if(l.swingTo==null)l.swingTo=l.anchor;
    if(l.swingTicks<1)l.swingTicks=1;
   }

  }
 }
}
