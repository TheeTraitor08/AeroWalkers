package aerowalker.legs;
import aerowalker.StabilizerEntity;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.Direction;
public final class GyroAuthority {
 private GyroAuthority(){}
 public static double turnScale(ServerSubLevel hull){
  double rpm=0,yaw=0;boolean hasYaw=false;
  for(var actor:hull.getPlot().getBlockEntityActors())if(actor instanceof StabilizerEntity g&&!g.isRemoved()){
   double speed=g.isOverStressed()?0:Math.min(256,Math.abs(g.getSpeed()));
   rpm=Math.max(rpm,speed);if(g.axis()==Direction.Axis.Y){hasYaw=true;yaw=Math.max(yaw,speed);}
  }
  return .15+.45*(hasYaw?yaw:rpm)/256.0;
 }
 public static double limit(double impulse,double capacity){return Math.max(-capacity,Math.min(capacity,impulse));}
}
