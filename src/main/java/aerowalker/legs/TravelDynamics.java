package aerowalker.legs;

public final class TravelDynamics {
    private TravelDynamics() {}
    public static final double WALK_CAP=14, LARGE_WALK_CAP=18, JET_CAP=25, SWIM_CAP=12;
    public static final double JET_ACCEL=7, SWIM_ACCEL=5;
    public static double gearFraction(int gear) {
        return switch(Math.max(0,Math.min(4,gear))) {case 0 -> .18; case 1 -> .32; case 2 -> .52; case 3 -> .76; default -> 1;};
    }
    public static double walkCap(double legLength,double standard,double large) {
        double size=Math.max(0,Math.min(1,(legLength-6)/12));
        return standard+(Math.max(standard,large)-standard)*size;
    }
    public static double speedCap(double top,int gear,boolean boost) {
        return Math.max(0,top)*Math.min(1,gearFraction(gear)*(boost?1.2:1));
    }
    public static double speedCap(boolean flight,int gear,boolean boost) {
        return speedCap(flight?JET_CAP:SWIM_CAP,gear,boost);
    }
    public static double velocityScale(double x,double z,double cap) {
        double speed=Math.hypot(x,z);
        return speed>cap && speed>0 ? Math.max(0,cap)/speed : 1;
    }
    public static double impulseScale(double ix,double iz,double mass,double dt,double accel,boolean braking) {
        if(braking) accel*=1.4;
        return velocityScale(ix,iz,Math.max(0,mass*accel*Math.min(.1,Math.max(0,dt))));
    }
    public static double impulseScale(double ix,double iz,double mass,double dt,boolean flight,boolean braking) {
        return impulseScale(ix,iz,mass,dt,flight?JET_ACCEL:SWIM_ACCEL,braking);
    }
    public static boolean shoreContact(double gap, double y, double waterline) {
        return Math.abs(gap)<=.16 && y>=waterline-.65;
    }
}
