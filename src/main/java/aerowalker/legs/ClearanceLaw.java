package aerowalker.legs;

public final class ClearanceLaw {
 private ClearanceLaw(){}
 public static double minimumGap(double offset,double crouch){
  if(!Double.isFinite(offset+crouch))return .45;
  return Math.max(.25,Math.min(1.35,.45+offset-Math.max(0,crouch)));
 }
 public static double floorAcceleration(double gravity,double gap,double target,double vy){
  if(!Double.isFinite(gravity+gap+target+vy)||gravity<=0)return 0;
  double down=Math.max(0,-vy), brake=Math.min(1.5,down*down/(2*Math.max(1,gravity*.55)));
  if(gap>target+brake+.10)return 0;
  double goal=Math.max(-1.0,Math.min(1.2,3*(target-gap)));
  return Math.max(0,Math.min(gravity*1.65,gravity+6*(goal-vy)));
 }
 public static double swimAcceleration(double gravity,double error,double vy){
  if(!Double.isFinite(gravity+error+vy)||gravity<=0)return 0;

  if(error<.08&&vy>=-.45)return 0;
  double goal=Math.max(-.6,Math.min(1.5,error*2));
  return Math.max(0,Math.min(gravity*1.65,gravity+5*(goal-vy)));
 }
 public static boolean reachableBank(double hipY,double floorY,double distance,double reach,double surface,double baseline){
  return Double.isFinite(hipY+floorY+distance+reach+surface+baseline)&&reach>0&&distance<=reach+.10&&floorY<=hipY+.15&&(floorY>=surface-.30||floorY>=baseline+.20);
 }
 public static boolean enoughContacts(int count,int legs){return legs>0&&count>=Math.max(1,(legs+1)/2);}
}
