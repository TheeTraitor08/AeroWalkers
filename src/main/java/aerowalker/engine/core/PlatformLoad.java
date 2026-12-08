package aerowalker.engine.core;
import java.util.List;

 
public final class PlatformLoad {
 private PlatformLoad() {}
 public static final double RATED_MASS_PER_LEG=128.0;
 public static final double PEAK_LOAD_FACTOR=1.5;
 public static double liftLimit(double hullMass,double assemblyMass,double gravity,double dt,double contacts){
  if(!Double.isFinite(hullMass)||!Double.isFinite(assemblyMass)||!Double.isFinite(gravity)||!Double.isFinite(dt)||hullMass<=0||assemblyMass<=0||gravity<=0||dt<=0||!Double.isFinite(contacts)||contacts<=0)return 0;
   
  return hullMass*gravity*dt*Math.min(2.5,RATED_MASS_PER_LEG*PEAK_LOAD_FACTOR*contacts/Math.max(hullMass,assemblyMass));
 }
  
 public static double penetrationVelocity(double gap,double gravity,double dt){
  if(!Double.isFinite(gap)||!Double.isFinite(gravity)||!Double.isFinite(dt)||dt<=0)return Double.NEGATIVE_INFINITY;
   
  double fall=Math.max(0,gravity)*dt;
  return Math.min(fall,fall-(gap+.20)/dt);
 }
 public static double landingVelocity(double gap,double gravity,double dt){
  if(!Double.isFinite(gap)||!Double.isFinite(gravity)||!Double.isFinite(dt)||dt<=0)return Double.NEGATIVE_INFINITY;
  double fall=Math.max(0,gravity)*dt;
  return Math.min(fall,fall-(gap+.025)/dt);
 }
 public static int hingeUnits(int... stageCounts){
  int min=Integer.MAX_VALUE;for(int n:stageCounts)min=Math.min(min,Math.max(1,n));
  return stageCounts.length==0?1:min;
 }
 public static boolean overloaded(double mass,double installedUnits){
  return Double.isFinite(mass)&&Double.isFinite(installedUnits)&&installedUnits>0&&mass>=RATED_MASS_PER_LEG*PEAK_LOAD_FACTOR*installedUnits;
 }
  



 public static boolean travelBlocked(double mass,double installedUnits,double hullClearance){
  if(!Double.isFinite(mass)||mass<=0||!Double.isFinite(installedUnits)||installedUnits<=0)return true;
  double peak=RATED_MASS_PER_LEG*PEAK_LOAD_FACTOR*installedUnits;
  double tolerance=Math.max(1e-6,peak*1e-9);
  return mass>peak+tolerance || mass>=peak-tolerance && Double.isFinite(hullClearance)&&hullClearance<=.20;
 }
 public static double[] nearest(List<double[]> points,double x,double z){
  if(points.isEmpty()||!Double.isFinite(x)||!Double.isFinite(z))return null;
  List<double[]> h=SupportPolygon.hull(points);
  if(h.isEmpty())return null;
  if(h.size()==1)return h.getFirst().clone();
  if(h.size()>=3&&SupportPolygon.margin(h,x,z)>=0)return new double[]{x,z};
  double[] best=null;double d=Double.POSITIVE_INFINITY;
  for(int i=0;i<h.size();i++){
   double[] a=h.get(i),b=h.get((i+1)%h.size());
   double dx=b[0]-a[0],dz=b[1]-a[1],n=dx*dx+dz*dz;
   double t=n>1e-12?Math.max(0,Math.min(1,((x-a[0])*dx+(z-a[1])*dz)/n)):0;
   double px=a[0]+t*dx,pz=a[1]+t*dz,dist=Math.hypot(px-x,pz-z);
   if(dist<d){d=dist;best=new double[]{px,pz};}
  }
  return best;
 }
  
 public static double[] moment(double dx,double dz,double lift){return new double[]{-dz*lift,0,dx*lift};}
}
