package aerowalker.legs;

public final class GaitLaw {
 private GaitLaw(){}
 public static int supportMinimum(int legs,String style){if(legs<=1)return 0;if(legs<=3)return legs-1;if(style.equals("wave"))return legs-1;return (legs+1)/2;}
 private static final String[] STYLES = {"auto", "humanoid", "digitigrade", "spider", "wave", "bipedal", "crab", "quadruped", "tripod", "crawl", "trot", "gallop"};
 public static String[] styles() { return STYLES.clone(); }
 public static String style(int i) { return i == 1 ? "bipedal" : i >= 0 && i < STYLES.length ? STYLES[i] : STYLES[0]; }
 public static int styleIndex(String s) {
  if ("humanoid".equals(s)) return 5;
  for (int i = 0; i < STYLES.length; i++) {
   if (STYLES[i].equals(s)) return i;
  }
  return 0;
 }
 public static String resolved(String s,int count){return s.equals("humanoid")?"bipedal":!s.equals("auto")?s:count==2?"bipedal":count==4?"quadruped":count==6?"tripod":count>=8?"spider":"wave";}
 public static double stride(double reach,double factor,String style){double scale=switch(style){case "humanoid","bipedal"->.38;case "digitigrade"->.29;case "crab"->.30;case "spider","tripod","trot"->.36;case "crawl"->.30;case "gallop"->.40;default->.31;};return clamp(reach*scale*factor,.18,Math.max(.18,reach*.54));}
 public static boolean grouped(String s){return s.equals("tripod")||s.equals("quadruped")||s.equals("spider")||s.equals("crab");}
 public static int group(int rank,int sideRank){return Math.floorMod(rank+sideRank,2);}
 public static double minStep(double stride){return Math.max(.12,stride*.35);}
 public static int swingTicks(String style,double frequency){int base=switch(style){case "humanoid","bipedal"->13;case "digitigrade"->14;case "spider","tripod"->10;case "quadruped","crab"->12;default->16;};return (int)clamp(Math.round(base/frequency),5,28);}

 public static int gear(int gear){return Math.max(0,Math.min(4,gear));}
 public static double plannerStrideScale(int gear){return 1;}
 public static double plannerCadenceScale(int gear){return .82+.35*gear(gear);}

 public static double stanceLead(double speed,double reach,int gear){if(!Double.isFinite(speed+reach)||speed<=0||reach<=0)return 0;return Math.min(Math.min(.55,reach*.12),speed*(.075+.014*gear(gear)));}
 public static double gearStride(double reach,double factor,String style,int gear){return clamp(stride(reach,factor,style)*(.78+.22*gear(gear)),.18,Math.max(.18,reach*.60));}
 public static int gearSwing(String style,double cycle,int gear){return Math.max(4,(int)Math.round(swingTicks(style,cycle)/( .76+.24*gear(gear))));}
 public static double travelCapacity(double stride,int ticks,int feet,int swings){return speedLimit(stride,ticks,feet)*Math.min(1,2d*Math.max(1,swings)/Math.max(1,feet));}
 public static double yawLimit(double radius,double capacity,double speed){return clamp((capacity-Math.min(capacity,Math.max(0,speed))*.55)/Math.max(1,radius),.08,1.15);}
 public static double jointStep(boolean physical,int gear){return (physical?.11:.18)*(1+.32*Math.max(0,gear(gear)-1));}
 public static double cadenceFactor(String style){return switch(style){case "digitigrade"->1.12;case "spider"->1.18;case "wave"->.80;case "humanoid","bipedal"->1.04;case "crab"->.90;case "quadruped"->1.08;case "tripod"->1.20;case "crawl"->.85;case "trot"->1.12;case "gallop"->1.25;default->1;};}
 public static double liftFactor(String style){return switch(style){case "humanoid","bipedal"->1;case "digitigrade"->1.25;case "crab"->.75;case "spider"->1.1;case "crawl"->.85;case "gallop"->1.15;default->1;};}
 public static double contactSpeed(double capacity,double requested,double tracking,int supports,int minimum){if(!Double.isFinite(capacity+requested+tracking)||supports<Math.max(1,minimum))return 0;return Math.max(0,Math.min(capacity,requested))*clamp(tracking,.45,1);}
 public static double speedLimit(double distance,int ticks,int legs){return ticks<=0?0:Math.max(0,distance)*20/ticks*(legs==1?.55:1.0);}
 public static double smooth(double t){t=Math.max(0,Math.min(1,t));return t*t*t*(10+t*(-15+6*t));}
 public static double threshold(double stride,boolean moving){return Math.max(.16,stride*(moving?.78:.55));}
 public static boolean contact(double gap,double speed,boolean previous){return Double.isFinite(gap)&&gap>=-.22&&gap<=(previous?.24:.13)&&Math.abs(speed)<(previous?.27:.15);}
 public static boolean actualContact(double gap,double verticalPerTick,boolean planted){return Double.isFinite(gap+verticalPerTick)&&gap>=-.16&&gap<=(planted?.18:.10)&&Math.abs(verticalPerTick)<(planted?.25:.12);}
 public static boolean landed(int samples,double horizontalError,double verticalError){return samples>=2&&Double.isFinite(horizontalError+verticalError)&&horizontalError<=.24&&Math.abs(verticalError)<=.16;}
 public static int stanceDwell(int gear){return Math.max(2,5-gear(gear));}
 public static double wrap(double a){return Math.atan2(Math.sin(a),Math.cos(a));}
 public static double clamp(double a,double lo,double hi){return Math.max(lo,Math.min(hi,a));}
}
