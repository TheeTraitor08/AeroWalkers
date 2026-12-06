package aerowalker.linkage;

public final class WinchLaw {
 public static double length(double requested,double lo,double hi){return Math.max(lo,Math.min(hi,Double.isFinite(requested)&&requested>0?requested:hi));}
 public static double tension(double distance,double length,double separation,double a,double b,double resistance,double dt){if(!Double.isFinite(distance+length+separation+a+b+resistance+dt)||distance<=length||a<=0||b<=0||dt<=0)return 0;double reduced=1/(1/a+1/b);double acceleration=Math.max(0,Math.min(12,18*(distance-length)+5*resistance*separation));return reduced*acceleration*Math.min(.05,dt);}
}
