package aerowalker.engine.walker;

import aerowalker.Propulsion;
import aerowalker.engine.WalkersConfig;
import aerowalker.engine.content.WalkerCoreBlockEntity;

public final class JetHeat {
    private JetHeat() {}
    public static boolean blocked(WalkerCoreBlockEntity c) {return WalkersConfig.jetOverheat() && c.jetHeatLocked;}
    public static double rate(double hover,double speed,boolean ionOnly) {
        double h=ionOnly?.75:.50, s=ionOnly?.75:.40;
        return Math.max(0,Math.max((hover-h)/(1-h),(speed-s)/(1-s)));
    }
    public static void tick(WalkerCoreBlockEntity c,double speed) {
        if(!WalkersConfig.jetOverheat()){if(c.jetHeat!=0||c.jetHeatLocked){c.jetHeat=0;c.jetHeatLocked=false;c.setChanged();}return;}
        if(c.jetHeatLocked&&c.flying)WalkerFlight.stop(c,c.walking());
        double previous=c.jetHeat;boolean wasLocked=c.jetHeatLocked;
        var engines=Propulsion.engines(c).stream().filter(Propulsion::lift).toList();
        boolean ionOnly=!engines.isEmpty()&&engines.stream().allMatch(Propulsion.Engine::electric);
        double hover=c.hoverHeight/WalkerFlight.MAX_HOVER;
        double speedFraction=Math.max(0,speed)/WalkersConfig.jetSpeed();
        double rate=c.flying&&!c.jetsStopping&&!c.jetHeatLocked?rate(hover,speedFraction,ionOnly):0;
        if(rate>0)c.jetHeat=Math.min(1,c.jetHeat+Math.max(.2,Math.min(1,rate))/(20*WalkersConfig.heatSeconds()));
        else c.jetHeat=Math.max(0,c.jetHeat-1/(20*WalkersConfig.coolSeconds()));
        if(c.jetHeat>=1){c.jetHeatLocked=true;c.jetJump=false;c.jetJumpTicks=0;if(c.flying)WalkerFlight.stop(c,c.walking());}
        if(c.jetHeatLocked&&c.jetHeat<=.25)c.jetHeatLocked=false;
        if(previous!=c.jetHeat||wasLocked!=c.jetHeatLocked)c.setChanged();
    }
}
