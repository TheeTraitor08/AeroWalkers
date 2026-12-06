package aerowalker.linkage;

public final class FollowerDriveLaw {
 private FollowerDriveLaw(){}
 public static final double DRAG=.12, BRAKE=14, SIDE_BRAKE=8;
 private static double finite(double v){return Double.isFinite(v)?v:0;}
 public static double target(double preceding){return Math.max(0,finite(preceding));}

 public static double throttle(double request,double preceding,double maxSpeed){return finite(request);}

 public static double driveDelta(double requested,double own,double preceding,double dt,boolean moving){
  if(!Double.isFinite(requested)||!Double.isFinite(own)||!Double.isFinite(preceding)||!Double.isFinite(dt)||dt<=0)return 0;
  if(requested<=0)return requested;
  if(!moving)return 0;
  return Math.min(requested,Math.max(0,target(preceding)-own));
 }

 public static double brakeDelta(double own,double preceding,double closing,double distance,double dt,boolean moving,boolean reverse){
  if(!Double.isFinite(own)||!Double.isFinite(preceding)||!Double.isFinite(closing)||!Double.isFinite(distance)||!Double.isFinite(dt)||dt<=0)return 0;
  double goal=moving?target(preceding):0;

  if(moving&&!reverse)goal=Math.max(0,goal-Math.max(0,closing)*.8-Math.max(0,1.98-distance)*4);
  if(own<0)return Math.min(-own,BRAKE*dt);
  double over=Math.max(0,own-goal);
  double slow=over*(1-Math.exp(-8*dt));

  if(moving&&!reverse&&own>0&&own>=goal-.15)slow+=DRAG*dt;
  return -Math.min(own,Math.min(BRAKE*dt,slow));
 }

 public static double lateralDelta(double slip,double dt){
  if(!Double.isFinite(slip)||!Double.isFinite(dt)||dt<=0)return 0;
  return -Math.copySign(Math.min(Math.abs(slip)*(1-Math.exp(-5*dt)),SIDE_BRAKE*dt),slip);
 }
 public static double boostScale(double requested,double own,double preceding){
  if(!Double.isFinite(requested)||!Double.isFinite(own)||!Double.isFinite(preceding))return 0;
  return requested<=1e-9?0:Math.max(0,Math.min(1,(target(preceding)-own)/requested));
 }
}
