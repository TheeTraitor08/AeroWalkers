package aerowalker.animation;
import java.util.Arrays;

public record LegCurveProfile(int enabled,int[] values,int[] defaults,int observed) {
 public static final int MODES=3,N=AnimationProgram.NODES,SIZE=MODES*N;
 public static LegCurveProfile empty(){return new LegCurveProfile(0,new int[SIZE],new int[SIZE],0);}
 public boolean valid(){if((enabled&~7)!=0||(observed&~7)!=0||values.length!=SIZE||defaults.length!=SIZE)return false;for(int x:values)if(x<-175||x>175)return false;for(int x:defaults)if(x<-175||x>175)return false;return true;}
 public boolean active(int mode){return (enabled&(1<<mode))!=0;}
 public int[] curve(int mode,boolean reference){return Arrays.copyOfRange(reference?defaults:values,mode*N,(mode+1)*N);}
 public LegCurveProfile update(int mask,int[] data){return new LegCurveProfile(mask,data.clone(),defaults.clone(),observed);}
 public static double cycle(double phase){return phase-Math.floor(phase);}
 public static int bin(double phase){return Math.floorMod((int)Math.round(cycle(phase)*N),N);}
}
