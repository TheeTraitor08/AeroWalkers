package aerowalker.legs;

public final class SupportLaw {
 private SupportLaw(){}
 public record Gains(double stiffness,double damping,double torque){}
 private static double finite(double v,double fallback){return Double.isFinite(v)?v:fallback;}
 public static Gains gains(double rpm,double gravity,double mass,double inertia,double reach,boolean stance){return calculate(rpm,gravity,mass,inertia,reach,stance,false);}
 public static Gains walkingGains(double rpm,double gravity,double mass,double inertia,double reach,boolean stance){return calculate(rpm,gravity,mass,inertia,reach,stance,true);}
 private static Gains calculate(double rpm,double gravity,double mass,double inertia,double reach,boolean stance,boolean hybrid){
  if(!Double.isFinite(rpm)||rpm<=0)return new Gains(0,0,0);
  double power=GaitLaw.clamp(rpm/64,hybrid&&stance?.65:.20,hybrid?1.25:2.5);
  double load=GaitLaw.clamp(finite(mass,1),1,100000)*GaitLaw.clamp(finite(gravity,20),1,80)*GaitLaw.clamp(finite(reach,1),.5,32);
  double moment=GaitLaw.clamp(finite(inertia,1),1,100000);

  double torque=GaitLaw.clamp((load*(hybrid?(stance?1.7:.60):(stance?3:1.5))+moment*(hybrid?2:12))*power,hybrid?1:120,hybrid?350000:2000000);
  double stiffness=GaitLaw.clamp((load*(hybrid?(stance?4.5:1.6):(stance?12:5))+moment*(hybrid?4:25))*power,hybrid?1:160,hybrid?600000:2000000);
  double damping=GaitLaw.clamp((hybrid?2.2:2.2)*Math.sqrt(stiffness*moment),10,1000000);
  return new Gains(stiffness,damping,torque);
 }

 public static Gains nativeGains(double rpm,double gravity,double supportedMass,double downstreamMass,double inertia,double reach,boolean loadBearing){
  if(!Double.isFinite(rpm)||rpm<=0)return new Gains(0,0,0);
  double g=GaitLaw.clamp(finite(gravity,20),0,80),r=GaitLaw.clamp(finite(reach,1),.5,32);
  double own=GaitLaw.clamp(finite(downstreamMass,1),1,1000000);
  double share=loadBearing?GaitLaw.clamp(finite(supportedMass,0),0,1000000):0;
  double moment=(own+share)*g*r;
  double effectiveI=GaitLaw.clamp(finite(inertia,1)+(own+share*.25)*r*r*.25,1,100000000);
  double torque=Math.min(20000000,Math.max(80,2.25*moment+effectiveI*2));
  double stiffness=Math.min(160000000,Math.max(200,moment/.075+effectiveI*12));
  double damping=Math.min(40000000,1.7*Math.sqrt(stiffness*effectiveI));
  return new Gains(stiffness,damping,torque);
 }
 public static double walkingTarget(double previous,double measured,double desired,double dt,double rpm,boolean stance){return walkingTarget(previous,measured,desired,dt,rpm,stance,1);}
 public static double walkingTarget(double previous,double measured,double desired,double dt,double rpm,boolean stance,int gear){
  if(!Double.isFinite(measured))return 0;if(!Double.isFinite(desired+rpm+dt)||rpm<=0)return measured;
  if(!Double.isFinite(previous))previous=measured;
  double scale=1+.30*Math.max(0,GaitLaw.gear(gear)-1);double maxRate=GaitLaw.clamp(rpm/8,2.5,stance?4.5:6.5)*scale,step=GaitLaw.clamp(dt,0,.05)*maxRate;
  double next=previous+GaitLaw.clamp(desired-previous,-step,step);
  return measured+GaitLaw.clamp(next-measured,stance?-.25:-.32,stance?.25:.32);
 }
 public static double motorTarget(double previous,double measured,double desired,double dt,double rpm,boolean continuous){
  if(!Double.isFinite(measured))return 0;
  if(!Double.isFinite(desired)||!Double.isFinite(rpm)||rpm<=0)return measured;
  if(!Double.isFinite(previous))previous=measured;
  double step=GaitLaw.clamp(finite(dt,0),0,.05)*GaitLaw.clamp(rpm/8,3.0,16);
  double error=continuous?GaitLaw.wrap(desired-previous):desired-previous;
  double next=previous+GaitLaw.clamp(error,-step,step);

  double lag=continuous?GaitLaw.wrap(next-measured):next-measured;
  next=measured+GaitLaw.clamp(lag,-.70,.70);
  return continuous?GaitLaw.wrap(next):next;
 }
}
