package aerowalker.legs;
public final class LimbRolePolicy {
 private LimbRolePolicy() {}
 public static int stableTicks(boolean activeArm,boolean requestedArm,int previous){return activeArm==requestedArm?0:Math.min(2,Math.max(0,previous)+1);}
 public static boolean maySwitch(boolean requestedArm,int stableTicks,boolean carrying){return stableTicks>=2&&(requestedArm||!carrying);}
}
