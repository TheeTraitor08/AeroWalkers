package aerowalker.power;

public final class BurnerFuelLaw {
 private BurnerFuelLaw(){}
 public static boolean lit(int burnTicks,int queued){return burnTicks>0||queued>0;}
 public static int insertCount(int offered,int requested,int queued,int limit,boolean same){return same?Math.max(0,Math.min(Math.min(offered,requested),Math.max(0,limit-queued))):0;}
 public static boolean canStoreRemainder(int stored,int incoming,int limit,boolean same){return incoming==0||(same&&incoming>0&&stored>=0&&(long)stored+incoming<=limit);}
}
