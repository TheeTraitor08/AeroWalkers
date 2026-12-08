package aerowalker.legs;

 

public final class WalkerBalance {
 private WalkerBalance() {}
 public static final double WALKER_GYRO_BOOST=25.0;
 public static final double MIN_TURN=.07, MAX_TURN=2.5;
 public static double clamp(double v,double lo,double hi){return Math.max(lo,Math.min(hi,v));}
 public static double coverage(double power,double load){
  if(!Double.isFinite(power)||!Double.isFinite(load)||power<=0||load<=0)return 0;
  return clamp(GyroCapacity.ratedMass(power)/load,0,1);
 }
 public static double effectiveLoad(double mass,double hullMass,double largestInertia){
  if(!Double.isFinite(mass)||mass<=0)return 0;
  double radiusFactor=1;
  if(Double.isFinite(hullMass)&&hullMass>0&&Double.isFinite(largestInertia)&&largestInertia>0)
   radiusFactor=Math.sqrt(Math.max(1,largestInertia/(16*hullMass)));
  return mass*radiusFactor;
 }
 public static boolean contactOnly(double upDot,double authority){
  return Double.isFinite(upDot)&&Double.isFinite(authority)&&upDot<Math.cos(Math.toRadians(15))&&authority<.35;
 }
 public static double walk(double authority){return .25+.75*Math.sqrt(clamp(authority,0,1));}
  
 public static double turn(double verticalPower,double load){
  if(!Double.isFinite(verticalPower)||!Double.isFinite(load)||verticalPower<=0||load<=0)return MIN_TURN;
  return clamp(MIN_TURN+(1-MIN_TURN)*GyroCapacity.ratedMass(verticalPower*WALKER_GYRO_BOOST)/load,MIN_TURN,MAX_TURN);
 }
 public static double weightPace(double ratio,double loadRatio){
  return Math.max(.45,Math.pow(Math.max(1,ratio),-.20))*Math.max(.55,Math.pow(Math.max(1,loadRatio),-.25));
 }
 public static boolean massChanged(double previous,double current){
  return Double.isFinite(previous)&&Double.isFinite(current)&&previous>0&&current>0&&Math.abs(current-previous)>Math.max(.01,previous*.001);
 }
 public static boolean editKick(double before,double after){
  return Double.isFinite(before)&&Double.isFinite(after)&&Math.abs(before)<.35&&after>Math.max(.40,before+.35);
 }
 public static boolean externalHeadingChange(double actualDelta,double commandedRate,double elapsed){
  if(!Double.isFinite(actualDelta)||!Double.isFinite(commandedRate)||!Double.isFinite(elapsed)||elapsed<=0)return false;
  return Math.abs(actualDelta)>Math.abs(commandedRate)*elapsed+.045;
 }
 public static double settlingLift(double requested,double mass,double gravity,double dt,double speed){
   
   
  if(!Double.isFinite(requested)||!Double.isFinite(speed)||mass<=0||dt<=0)return 0;
  double acceleration=clamp((.20-speed)*4,-gravity,2.0);
  return Math.max(0,Math.min(requested,mass*dt*Math.max(0,gravity+acceleration)));
 }
 public static double steeringDelta(double commandedRate,double spin,double dt){
   
  if(!Double.isFinite(commandedRate)||!Double.isFinite(spin)||!Double.isFinite(dt)||dt<=0)return 0;
  return (commandedRate-spin)*(-Math.expm1(-8*dt));
 }
  

 public static double delta(double error,double spin,double feedForward,double authority,double responsiveness,double dt,boolean supported,boolean yaw){
  if(!Double.isFinite(error)||!Double.isFinite(spin)||!Double.isFinite(feedForward)||!Double.isFinite(dt)||!Double.isFinite(authority)||!Double.isFinite(responsiveness)||dt<=0||authority<=0)return 0;
  double a=clamp(authority,0,1), r=clamp(responsiveness,.25,2);
  double damping=(yaw?8.0:-Math.log(.75)/.025)*Math.sqrt(r);
  double desired=clamp(error*4.0+feedForward,yaw?-4.5:-3.0,yaw?4.5:3.0);
  return (desired-spin)*(-Math.expm1(-damping*dt))*a;
 }
}
