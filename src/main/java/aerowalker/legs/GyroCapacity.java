package aerowalker.legs;
 
public final class GyroCapacity {
 private GyroCapacity(){}
 public static final double RATED_MASS=256.0, RATED_TORQUE=6000.0;
 public static double power(double rpm,double strength,double correction){
  if(!Double.isFinite(rpm)||!Double.isFinite(strength)||!Double.isFinite(correction))return 0;
  return Math.min(1,Math.abs(rpm)/256.0)*Math.max(0,strength)*Math.max(0,correction);
 }
 public static double ratedMass(double power){return RATED_MASS*Math.max(0,power);}
 public static double coverage(double power,double mass){return power<=0||!Double.isFinite(mass)||mass<=0?0:Math.min(1,ratedMass(power)/mass);}
 public static double torque(double power,double mass){if(power<=0||!Double.isFinite(mass)||mass<=0)return 0;return RATED_TORQUE*power*Math.sqrt(coverage(power,mass));}
 public static double limit(double value,double cap){return Math.max(-cap,Math.min(cap,value));}
 public static double assistImpulse(double requested,double power,double mass,double dt,double responsiveness){
  if(!Double.isFinite(requested)||!Double.isFinite(power)||!Double.isFinite(dt)||!Double.isFinite(responsiveness)||power<=0||dt<=0)return 0;
  double assist=Math.min(1,Math.max(0,power))*Math.sqrt(coverage(power,mass));
  double response=Math.min(1,Math.max(0,responsiveness));
  return limit(requested*assist*response,torque(power,mass)*Math.max(0,dt));
 }
}
