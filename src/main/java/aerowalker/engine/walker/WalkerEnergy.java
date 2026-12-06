package aerowalker.engine.walker;

import aerowalker.engine.content.WalkerCoreBlockEntity;
import java.util.List;

public final class WalkerEnergy {
   public static final double BASE_IMPACT = (double)2.0F;
   public static final double REFERENCE_MASS = (double)64.0F;
   public static final double MIN_WEIGHT = (double)0.5F;
   public static final double MAX_WEIGHT = (double)6.0F;
   static final double STAND = (double)1.0F;
   static final double PARKED = (double)0.5F;
   static final double TURN = (double)0.5F;
   static final double JUMP = (double)1.0F;
   static final double SUCTION = (double)1.0F;
   static final double SUCTION_HOLD = (double)1.0F;
   static final double HOVER = (double)3.0F;
   static final double FLY = (double)1.5F;

   private WalkerEnergy() {
   }

   public static double weight(double mass) {
      return Math.max((double)0.5F, Math.min((double)6.0F, Math.sqrt(Math.max((double)0.0F, mass) / (double)64.0F)));
   }

   public static double load(WalkerCoreBlockEntity be, List<LegRuntime> legs, int asked, int topGear) {
      boolean sideways = (asked & 12) != 0;
      boolean crab = (asked & 262144) != 0;
      boolean move = (asked & 3) != 0 || crab && sideways;
      boolean turn = sideways && !crab || be.mouseTurnTicks > 0;
      double speed = WalkerBrain.GEAR_SPEED[Math.min(WalkerBrain.gearOf(asked), topGear)] * (move && (asked & 128) != 0 ? 1.7 : (double)1.0F);
      double drive = move ? speed : (turn ? (double)0.5F * speed : (double)0.0F);
      boolean jump = (asked & 64) != 0;
      double mode;
      if (be.parked) {
         mode = (double)0.5F;
      } else if ((!be.flying || be.jetsStopping) && (!jump || be.flying || !aerowalker.Propulsion.canFly(be) || !WalkerFuel.hasLava(be))) {
         double m = (double)1.0F + drive + (jump ? (double)1.0F : (double)0.0F);
         if (!be.flying && !be.suctionOff && WalkerClimb.canClimb(legs)) {
            m += (double)1.0F + (double)1.0F * Math.max((double)0.0F, Math.min((double)2.0F, (double)1.0F - be.surfaceUp.y));
         }

         mode = m;
      } else {
         mode = (double)3.0F + (double)1.5F * drive;
      }

      return weight(be.totalMass) * mode;
   }
}
