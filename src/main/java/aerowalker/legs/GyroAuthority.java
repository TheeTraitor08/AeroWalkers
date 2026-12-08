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
 public record Budget(double x,double y,double z,double rx,double ry,double rz,double mass,double load){
  public double power(){return x+y+z;}
  public double authority(){return WalkerBalance.coverage((x+z)*WalkerBalance.WALKER_GYRO_BOOST,load);}
  public double authorityX(){return WalkerBalance.coverage(x*WalkerBalance.WALKER_GYRO_BOOST,load);}
  public double authorityZ(){return WalkerBalance.coverage(z*WalkerBalance.WALKER_GYRO_BOOST,load);}
  public double deltaX(double error,double spin,double dt,boolean supported){return WalkerBalance.delta(error,spin,0,authorityX(),rx,dt,supported,false);}
  public double deltaZ(double error,double spin,double dt,boolean supported){return WalkerBalance.delta(error,spin,0,authorityZ(),rz,dt,supported,false);}
  public double impulseLimit(double dt){return GyroCapacity.torque(power()*WalkerBalance.WALKER_GYRO_BOOST,load)*Math.max(0,dt);}
  public double response(){double p=x+z;return p>0?(x*rx+z*rz)/p:1;}
  public double walk(){return WalkerBalance.walk(authority());}
  public double turn(){return WalkerBalance.turn(y,load);}
  public double delta(double error,double spin,double feedForward,double dt,boolean supported,boolean yaw){
   return WalkerBalance.delta(error,spin,feedForward,authority(),response(),dt,supported,yaw);
  }
 }
 public static Budget budget(ServerSubLevel hull,double totalMass){
  double x=0,y=0,z=0,rx=0,ry=0,rz=0;
  for(var actor:hull.getPlot().getBlockEntityActors())if(actor instanceof StabilizerEntity g&&!g.isRemoved()){
   double p=g.strength()*g.correction();
   if(!Double.isFinite(p)||p<=0)continue;
   double response=g.responsiveness();
   switch(g.axis()){case X->{x+=p;rx+=p*response;}case Y->{y+=p;ry+=p*response;}case Z->{z+=p;rz+=p*response;}}
  }
  var tracker=hull.getMassTracker();double m=tracker==null||tracker.isInvalid()?0:tracker.getMass();
  if(Double.isFinite(totalMass))m=Math.max(m,totalMass);
  double hm=tracker==null||tracker.isInvalid()?0:tracker.getMass();
  double inertia=0;
  if(tracker!=null&&!tracker.isInvalid()){
   var tensor=tracker.getInertiaTensor();
   inertia=Math.max(tensor.m00(),Math.max(tensor.m11(),tensor.m22()));
  }
  return new Budget(x,y,z,x>0?rx/x:0,y>0?ry/y:0,z>0?rz/z:0,m,WalkerBalance.effectiveLoad(m,hm,inertia));
 }
 public static double limit(double impulse,double capacity){return Math.max(-capacity,Math.min(capacity,impulse));}
}
