package aerowalker.engine.core;

import java.util.*;

public final class SupportPolygon {
    private SupportPolygon() {}
    public static List<double[]> hull(List<double[]> points){
        List<double[]> sorted=new ArrayList<>(points);
        sorted.sort(Comparator.<double[]>comparingDouble(p->p[0]).thenComparingDouble(p->p[1]));
        if(sorted.size()<3)return sorted;
        double[][] stack=new double[2*sorted.size()][];int n=0;
        for(double[] p:sorted){while(n>=2&&cross(stack[n-2],stack[n-1],p)<=0)n--;stack[n++]=p;}
        int lower=n+1;
        for(int i=sorted.size()-2;i>=0;i--){double[] p=sorted.get(i);while(n>=lower&&cross(stack[n-2],stack[n-1],p)<=0)n--;stack[n++]=p;}
        List<double[]> out=new ArrayList<>();for(int i=0;i<n-1;i++)out.add(stack[i]);return out;
    }
    public static double margin(List<double[]> points,double x,double z){
        List<double[]> h=hull(points);if(h.isEmpty())return Double.NEGATIVE_INFINITY;
        if(h.size()==1)return -Math.hypot(x-h.get(0)[0],z-h.get(0)[1]);
        if(h.size()==2)return -segmentDistance(h.get(0),h.get(1),x,z);
        boolean inside=true;double distance=Double.POSITIVE_INFINITY;double[] p={x,z};
        for(int i=0;i<h.size();i++){double[] a=h.get(i),b=h.get((i+1)%h.size());if(cross(a,b,p)<0)inside=false;distance=Math.min(distance,segmentDistance(a,b,x,z));}
        return inside?distance:-distance;
    }
    private static double cross(double[] a,double[] b,double[] p){return (b[0]-a[0])*(p[1]-a[1])-(b[1]-a[1])*(p[0]-a[0]);}
    private static double segmentDistance(double[] a,double[] b,double x,double z){double dx=b[0]-a[0],dz=b[1]-a[1],d=dx*dx+dz*dz;double t=d==0?0:Math.max(0,Math.min(1,((x-a[0])*dx+(z-a[1])*dz)/d));return Math.hypot(x-a[0]-t*dx,z-a[1]-t*dz);}
}
