package aerowalker.linkage;

public final class ConvoySteeringLaw {
 private ConvoySteeringLaw(){}
 public static double wrap(double a){return Math.atan2(Math.sin(a),Math.cos(a));}
 public static double clamp(double a,double limit){return Math.max(-limit,Math.min(limit,a));}
 public static double target(double own,double ahead,double hitch,boolean reverse){
  double offset=reverse?0:clamp(wrap(hitch-ahead),Math.toRadians(55));
  double desired=ahead+offset*.80;
  return own+clamp(wrap(desired-own)*.42,.12);
 }
}
