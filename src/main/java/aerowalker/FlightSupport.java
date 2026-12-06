package aerowalker;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import aerowalker.engine.content.LegFootBlock;
import aerowalker.jet.AmphibiousSupport;
import aerowalker.linkage.ConvoyFuelBalance;
public final class FlightSupport {
 public static double localScale(WalkerCoreBlockEntity c){return Propulsion.scale(c);}
 public static double effectiveHover(WalkerCoreBlockEntity c){return c.hoverHeight*ConvoyFuelBalance.scale(c);}
 public static boolean waterSurface(WalkerCoreBlockEntity c){return Propulsion.waterSurface(c);}
}
