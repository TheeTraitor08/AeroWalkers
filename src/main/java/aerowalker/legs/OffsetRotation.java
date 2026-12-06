package aerowalker.legs;

public record OffsetRotation(double x,double y,double z,double w) {
 public static final int LIMIT=75;
 public static int clamp(int v){return Math.max(-LIMIT,Math.min(LIMIT,v));}
 public static OffsetRotation of(int x,int y,int z){
  double a=Math.toRadians(clamp(x))*.5,b=Math.toRadians(clamp(y))*.5,c=Math.toRadians(clamp(z))*.5;
  double sx=Math.sin(a),cx=Math.cos(a),sy=Math.sin(b),cy=Math.cos(b),sz=Math.sin(c),cz=Math.cos(c);
  double qx=cz*cy*sx-sz*sy*cx,qy=cz*sy*cx+sz*cy*sx,qz=sz*cy*cx-cz*sy*sx,qw=cz*cy*cx+sz*sy*sx;
  double norm=Math.sqrt(qx*qx+qy*qy+qz*qz+qw*qw),s=(qw<0?-1:1)/norm;
  var q=new OffsetRotation(qx*s,qy*s,qz*s,qw*s);
  double max=Math.toRadians(LIMIT);
  if(q.angle()<=max)return q;
  double[] axis=q.axis();double sn=Math.sin(max/2);
  return new OffsetRotation(axis[0]*sn,axis[1]*sn,axis[2]*sn,Math.cos(max/2));
 }
 public double angle(){return 2*Math.atan2(Math.sqrt(x*x+y*y+z*z),w);}
 public double[] axis(){double n=Math.sqrt(x*x+y*y+z*z);return n<1e-12?new double[]{1,0,0}:new double[]{x/n,y/n,z/n};}
}
