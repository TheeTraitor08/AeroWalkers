package aerowalker.legs;
 
public final class RedstoneDrive {
 private RedstoneDrive(){}
 public record Axes(double steer,double strafe,double sideKey,boolean crab){}
 public static Axes axes(double steer,boolean legacyCrab,double left,double right){
  double strafe=right-left;
  if(legacyCrab){strafe-=steer;steer=0;}
  strafe=Math.max(-1,Math.min(1,strafe));
  return new Axes(steer,strafe,steer!=0?steer:-strafe,steer==0&&(strafe!=0||legacyCrab));
 }
}
