package aerowalker.legs;
import aerowalker.engine.core.LegGait;

public final class NativeGaitPolicy {
 private NativeGaitPolicy(){}
 private static double factor(double v){return Double.isFinite(v)?Math.max(.5,Math.min(1.5,v)):1;}
 private static double styleStride(double reach,String style){return "auto".equals(style)||reach<=0?1:GaitLaw.stride(reach,1,style)/GaitLaw.stride(reach,1,"auto");}
 public static LegGait tune(LegGait g,boolean biped,double stride,double lift,double cycle,String style){
  stride=factor(stride);lift=factor(lift);cycle=factor(cycle);
  if(stride==1&&lift==1&&cycle==1&&"auto".equals(style))return g;
  double s=g.stride()*stride*styleStride(g.reach(),style),h=g.stepHeight()*lift*GaitLaw.liftFactor(style);
  if(biped&&"digitigrade".equals(style)){h*=1.15;s*=.8;}
  return new LegGait(g.planar(),g.reach(),g.standHeight(),Math.min(s,Math.max(g.stride(),g.reach()*.85)),Math.min(h,Math.max(g.stepHeight(),g.reach()*.65)),g.speed()*cycle*GaitLaw.cadenceFactor(style));
 }
 public static double halfStride(double original,double stride,String style,double reach){
  double scale=factor(stride)*styleStride(reach,style);
  return Math.min(original*scale,Math.max(original,reach*.48));
 }
 public static double gyroScale(double powered,boolean supported,boolean attached){
  if(attached)return Math.min(2,Math.max(1,powered));
  if(!Double.isFinite(powered))powered=0;

  return Math.max(0,Math.min(2,(supported?1:0)+powered));
 }
}
