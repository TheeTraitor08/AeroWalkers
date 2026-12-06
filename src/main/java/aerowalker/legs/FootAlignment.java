package aerowalker.legs;
public final class FootAlignment {
 private FootAlignment() {}
 public static double[] limitedNormal(double x,double y,double z){
  if(!Double.isFinite(x+y+z)||y<=0)return new double[]{0,1,0};
  double h=Math.hypot(x,z), tilt=Math.min(Math.toRadians(10),Math.atan2(h,y));
  if(h<1e-9)return new double[]{0,1,0};
  return new double[]{x/h*Math.sin(tilt),Math.cos(tilt),z/h*Math.sin(tilt)};
 }
 public static double[] terrainNormal(double[][] samples){
  if(samples.length<2)return new double[]{0,1,0};

  double x=0,y=0,z=0;int n=0;
  for(double[] p:samples)if(Double.isFinite(p[0]+p[1]+p[2])){x+=p[0];y+=p[1];z+=p[2];n++;}
  if(n<2)return new double[]{0,1,0};x/=n;y/=n;z/=n;
  double xx=0,zz=0,xz=0,xy=0,zy=0;
  for(double[] p:samples)if(Double.isFinite(p[0]+p[1]+p[2])){double a=p[0]-x,b=p[1]-y,c=p[2]-z;xx+=a*a;zz+=c*c;xz+=a*c;xy+=a*b;zy+=c*b;}
  double det=xx*zz-xz*xz,trace=xx+zz;if(trace<1e-8)return new double[]{0,1,0};
  double sx,sz;
  if(det>trace*trace*1e-8){sx=(xy*zz-zy*xz)/det;sz=(zy*xx-xy*xz)/det;}
  else {double theta=.5*Math.atan2(2*xz,xx-zz),ux=Math.cos(theta),uz=Math.sin(theta);double variance=xx*ux*ux+2*xz*ux*uz+zz*uz*uz;if(variance<1e-8)return new double[]{0,1,0};double slope=(xy*ux+zy*uz)/variance;sx=slope*ux;sz=slope*uz;}


  if(!Double.isFinite(sx+sz)||Math.hypot(sx,sz)>Math.tan(Math.toRadians(35)))return new double[]{0,1,0};
  return limitedNormal(-sx,1,-sz);
 }
 public static double[] correction(double x,double y,double z){
  if(!Double.isFinite(x+y+z))return new double[]{1,0,0,0};
  double h=Math.hypot(x,z);if(h<1e-9)return new double[]{1,0,0,y<0?Math.toRadians(75):0};
  return new double[]{z/h,0,-x/h,Math.min(Math.toRadians(75),Math.atan2(h,y))};
 }
}
