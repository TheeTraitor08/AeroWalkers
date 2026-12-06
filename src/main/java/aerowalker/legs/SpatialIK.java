package aerowalker.legs;

public final class SpatialIK {
 private SpatialIK(){}
 private static double[] sub(double[] a,double[] b){return new double[]{a[0]-b[0],a[1]-b[1],a[2]-b[2]};}
 private static double dot(double[] a,double[] b){return a[0]*b[0]+a[1]*b[1]+a[2]*b[2];}
 private static double[] cross(double[] a,double[] b){return new double[]{a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]};}
 private static double[] unit(double[] a){double n=Math.sqrt(dot(a,a));return n<1e-9?new double[]{1,0,0}:new double[]{a[0]/n,a[1]/n,a[2]/n};}
 private static double[] rotate(double[] p,double[] u,double a){double c=Math.cos(a),s=Math.sin(a),d=dot(p,u)*(1-c);double[] x=cross(u,p);return new double[]{p[0]*c+x[0]*s+u[0]*d,p[1]*c+x[1]*s+u[1]*d,p[2]*c+x[2]*s+u[2]*d};}
 private record FK(double[][] pivots,double[][] axes,double[] end){}
 private static FK forward(double[][] rest,double[][] axes,double[] end,double[] angles){int n=angles.length;double[][] p=new double[n][],u=new double[n][];for(int i=0;i<n;i++){p[i]=rest[i].clone();u[i]=unit(axes[i]);}double[] e=end.clone();for(int i=0;i<n;i++){double[] o=p[i],axis=u[i];double a=angles[i];for(int j=i+1;j<n;j++){double[] q=rotate(sub(p[j],o),axis,a);p[j]=new double[]{q[0]+o[0],q[1]+o[1],q[2]+o[2]};u[j]=rotate(u[j],axis,a);}double[] q=rotate(sub(e,o),axis,a);e=new double[]{q[0]+o[0],q[1]+o[1],q[2]+o[2]};}return new FK(p,u,e);}

 public static double[] radial(double[] root,double x,double z,double radius,double height,double yaw){double c=Math.cos(yaw),s=Math.sin(yaw);return new double[]{root[0]+radius*(c*x+s*z),root[1]+height,root[2]+radius*(c*z-s*x)};}
 public static double[] axisRadial(double[] root,double[] axis,double[] radial,double radius,double height,double yaw){double[] u=unit(axis),v=rotate(radial,u,yaw);return new double[]{root[0]+v[0]*radius+u[0]*height,root[1]+v[1]*radius+u[1]*height,root[2]+v[2]*radius+u[2]*height};}
 public static double[] endOffset(double[][] p,double[][] u,double[] f,double[] q,double[] offset){return forward(p,u,new double[]{f[0]+offset[0],f[1]+offset[1],f[2]+offset[2]},q).end;}
 public static double[] end(double[][] p,double[][] u,double[] f,double[] q){return forward(p,u,f,q).end;}
 public static double solve(double[][] p,double[][] u,double[] f,double[] target,double[] q,double[] lo,double[] hi,int passes){
  for(int k=0;k<passes;k++){for(int i=q.length-1;i>=0;i--){FK fk=forward(p,u,f,q);double[] a=sub(fk.end,fk.pivots[i]),b=sub(target,fk.pivots[i]),axis=fk.axes[i];double ax=dot(a,axis),bx=dot(b,axis);for(int j=0;j<3;j++){a[j]-=ax*axis[j];b[j]-=bx*axis[j];}if(dot(a,a)<1e-9||dot(b,b)<1e-9)continue;double delta=Math.atan2(dot(axis,cross(a,b)),dot(a,b));if(Double.isFinite(delta))q[i]=GaitLaw.clamp(q[i]+GaitLaw.clamp(delta,-.5,.5),lo[i],hi[i]);}double[] error=sub(end(p,u,f,q),target);if(dot(error,error)<.0004)break;}
  double[] error=sub(end(p,u,f,q),target);return Math.sqrt(dot(error,error));
 }

 public static double refine(double[][] p,double[][] u,double[] f,double[] target,double[] q,double[] lo,double[] hi,int passes){
  for(int k=0;k<passes;k++){
   FK fk=forward(p,u,f,q);double[] e=sub(target,fk.end);double error=dot(e,e);if(error<.000025)break;
   double[][] j=new double[q.length][3];double[][] a=new double[3][4];for(int i=0;i<3;i++){a[i][i]=.025;a[i][3]=e[i];}
   for(int n=0;n<q.length;n++){if(hi[n]-lo[n]<1e-8)continue;j[n]=cross(fk.axes[n],sub(fk.end,fk.pivots[n]));for(int i=0;i<3;i++)for(int h=0;h<3;h++)a[i][h]+=j[n][i]*j[n][h];}
   for(int i=0;i<3;i++){double pivot=a[i][i];if(Math.abs(pivot)<1e-12)return Math.sqrt(error);for(int h=i;h<4;h++)a[i][h]/=pivot;for(int n=0;n<3;n++)if(n!=i){double x=a[n][i];for(int h=i;h<4;h++)a[n][h]-=x*a[i][h];}}
   double[] step=new double[q.length],v={a[0][3],a[1][3],a[2][3]};for(int n=0;n<q.length;n++)step[n]=GaitLaw.clamp(dot(j[n],v),-.35,.35);
   boolean improved=false;for(double scale:new double[]{1,.5,.25,.125}){double[] t=q.clone();for(int n=0;n<t.length;n++)t[n]=GaitLaw.clamp(t[n]+step[n]*scale,lo[n],hi[n]);double[] d=sub(end(p,u,f,t),target);if(dot(d,d)<error-1e-10){System.arraycopy(t,0,q,0,t.length);improved=true;break;}}if(!improved)break;
  }
  double[] e=sub(end(p,u,f,q),target);return Math.sqrt(dot(e,e));
 }

 public static double solveRecover(double[][] p,double[][] u,double[] f,double[] target,double[] q,double[] lo,double[] hi,int passes){
  for(int i=0;i<q.length;i++)q[i]=GaitLaw.clamp(q[i],lo[i],hi[i]);double[] initial=q.clone();double best=refine(p,u,f,target,q,lo,hi,passes);if(best>.035)best=solve(p,u,f,target,q,lo,hi,passes);if(best<.035||q.length<2)return best;
  for(int sign:new int[]{1,-1}){double[] test=initial.clone();for(int j=0;j<test.length;j++)if(hi[j]-lo[j]>1e-6)test[j]=GaitLaw.clamp(test[j]+sign*.22*(j==0?1:(j%2==0?-.5:1)),lo[j],hi[j]);double e=refine(p,u,f,target,test,lo,hi,passes*2);if(e>.035)e=solve(p,u,f,target,test,lo,hi,passes*2);if(e+.008<best){best=e;System.arraycopy(test,0,q,0,q.length);}}return best;
 }

 public static final class Workspace {
  private final FK authored; private final double[] root,centre,radial; private final double radius;
  private Workspace(double[][] p,double[][] u,double[] f,double[] rest,double[] center){
   authored=forward(p,u,f,rest.length==p.length?rest:new double[p.length]);root=authored.pivots[0];centre=center;
   double[] far=sub(authored.end,root);far[1]=0;
   for(int i=1;i<p.length;i++){double[] d=sub(authored.pivots[i],root);d[1]=0;if(dot(d,d)>dot(far,far))far=d;}
   radius=Math.sqrt(dot(far,far));radial=radius>.18?unit(far):new double[]{0,0,0};
  }
  private double projection(double[] p){return dot(sub(p,root),radial);}
  private boolean sector(double[] p,double[] ref){
   if(centre==null)return true;
   for(int i:new int[]{0,2}){double offset=root[i]-centre[i],original=ref[i]-centre[i];if(Math.abs(offset)<.40||offset*original<=0||Math.abs(original)<.25)continue;
    double min=Math.max(.08,Math.min(Math.abs(offset)*.58,Math.abs(original)*.72));if((p[i]-centre[i])*Math.signum(offset)<min)return false;}
   return true;
  }
  public boolean target(double[] p){if(!Double.isFinite(p[0]+p[1]+p[2])||!sector(p,authored.end))return false;
   double along=projection(authored.end);return radius<=.18||along<.16||projection(p)>=Math.max(.04,along*.48);}
  public boolean pose(double[][] p,double[][] u,double[] f,double[] q){
   FK k=forward(p,u,f,q);if(!target(k.end))return false;
   for(int i=1;i<p.length;i++){double along=projection(authored.pivots[i]);if(along>.18&&projection(k.pivots[i])<Math.max(.02,along*.30))return false;if(!sector(k.pivots[i],authored.pivots[i]))return false;
    double[] a=authored.pivots[i-1],b=authored.pivots[i],c=i+1<p.length?authored.pivots[i+1]:authored.end;
    double original=dot(cross(sub(a,b),sub(c,b)),authored.axes[i]);
    double[] aa=k.pivots[i-1],bb=k.pivots[i],cc=i+1<p.length?k.pivots[i+1]:k.end;
    double turn=dot(cross(sub(aa,bb),sub(cc,bb)),k.axes[i]);
    if(Math.abs(original)>.12&&turn*original<-.025*Math.abs(original))return false;
   }return true;
  }
  public double[] neutral(){return authored.end.clone();}
  public double[] project(double[] requested){if(target(requested))return requested.clone();double[] base=neutral();if(!Double.isFinite(requested[0]+requested[1]+requested[2]))return base;
   double lo=0,hi=1;for(int k=0;k<20;k++){double mid=(lo+hi)*.5;double[] trial={base[0]+(requested[0]-base[0])*mid,base[1]+(requested[1]-base[1])*mid,base[2]+(requested[2]-base[2])*mid};if(target(trial))lo=mid;else hi=mid;}
   return new double[]{base[0]+(requested[0]-base[0])*lo,base[1]+(requested[1]-base[1])*lo,base[2]+(requested[2]-base[2])*lo};
  }
 }
 public static Workspace workspace(double[][] p,double[][] u,double[] f,double[] rest,double[] centre){return new Workspace(p,u,f,rest,centre);}
 public static boolean outside(double[][] p,double[] rest,double[] point){if(p.length==0)return false;double[] d=sub(rest,p[0]);d[1]=0;double n=Math.sqrt(dot(d,d));return n<.18||dot(sub(point,p[0]),d)/n>=n*.48;}
 public static double solveWalking(double[][] p,double[][] u,double[] f,double[] target,double[] q,double[] lo,double[] hi,double[] rest,int passes){return solveWalking(p,u,f,target,q,lo,hi,rest,passes,workspace(p,u,f,rest,null));}
 public static double solveWalking(double[][] p,double[][] u,double[] f,double[] target,double[] q,double[] lo,double[] hi,double[] rest,int passes,Workspace area){
  if(!area.target(target))return Double.POSITIVE_INFINITY;
  double best=Double.POSITIVE_INFINITY,score=Double.POSITIVE_INFINITY;double[] winner=null;
  double[] seed=rest.length==q.length?rest.clone():new double[q.length];
  for(double[] initial:new double[][]{q.clone(),seed.clone()}){
   double[] trial=initial.clone();double e=solveRecover(p,u,f,target,trial,lo,hi,passes);
   if(!Double.isFinite(e)||!area.pose(p,u,f,trial))continue;
   double cost=e;for(int i=0;i<trial.length;i++){double d=trial[i]-seed[i],w=trial[i]-q[i];cost+=.008*d*d+.004*w*w;}
   if(cost<score){best=e;score=cost;winner=trial;}
  }
  if(winner==null||best>.12){
   for(double[] initial:new double[][]{q.clone(),seed.clone()}){
    double[] trial=initial.clone();double e=constrained(p,u,f,target,trial,lo,hi,area,passes);
    if(Double.isFinite(e)&&e<best){best=e;winner=trial;}
   }
  }
  if(winner!=null)System.arraycopy(winner,0,q,0,q.length);return best;
 }

 private static double constrained(double[][] p,double[][] u,double[] f,double[] target,double[] q,double[] lo,double[] hi,Workspace area,int passes){
  for(int i=0;i<q.length;i++)q[i]=GaitLaw.clamp(q[i],lo[i],hi[i]);
  if(!area.pose(p,u,f,q))return Double.POSITIVE_INFINITY;
  double[] d=sub(end(p,u,f,q),target);double cost=dot(d,d);
  for(int pass=0;pass<passes&&cost>.0001;pass++){
   boolean improved=false;
   for(int i=q.length-1;i>=0;i--){
    FK k=forward(p,u,f,q);double[] a=sub(k.end,k.pivots[i]),b=sub(target,k.pivots[i]),axis=k.axes[i];double ax=dot(a,axis),bx=dot(b,axis);
    for(int j=0;j<3;j++){a[j]-=ax*axis[j];b[j]-=bx*axis[j];}
    if(dot(a,a)<1e-10||dot(b,b)<1e-10)continue;
    double step=GaitLaw.clamp(Math.atan2(dot(axis,cross(a,b)),dot(a,b)),-.35,.35),old=q[i];
    for(double scale:new double[]{1,.5,.25,.125}){
     q[i]=GaitLaw.clamp(old+step*scale,lo[i],hi[i]);if(!area.pose(p,u,f,q)){q[i]=old;continue;}
     d=sub(end(p,u,f,q),target);double e=dot(d,d);if(e<cost-1e-10){cost=e;improved=true;break;}q[i]=old;
    }
   }
   if(!improved)break;
  }return Math.sqrt(cost);
 }

 public static double[] advance(double[][] p,double[][] u,double[] f,double[] old,double[] goal,double[] lo,double[] hi,Workspace area,double step){
  double max=0;for(int i=0;i<old.length;i++)max=Math.max(max,Math.abs(goal[i]-old[i]));double scale=Math.min(1,step/Math.max(1e-9,max));boolean valid=area.pose(p,u,f,old);
  for(int attempt=0;attempt<8;attempt++,scale*=.5){double[] next=old.clone();for(int i=0;i<next.length;i++)next[i]=GaitLaw.clamp(old[i]+(goal[i]-old[i])*scale,lo[i],hi[i]);if(!valid||area.pose(p,u,f,next))return next;}
  return old.clone();
 }
}
