package aerowalker.linkage;

import aerowalker.FlightSupport;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public final class ConvoyUpgrade {
   private static final Map<Object, double[]> suspension = Collections.synchronizedMap(new WeakHashMap());

   private static boolean linked(AirConvoy.Context var0) {
      return var0 != null && (var0.incoming() != null || var0.outgoing() != null);
   }

   public static int gear(int var0, Object var1, int var2) {
      try {
         return linked(AirConvoy.context(var1)) ? var2 : var0;
      } catch (Exception var4) {
         AirConvoy.warn(var4);
         return var0;
      }
   }

   public static void inputs(Object var0, Object var1) {
      try {
         AirConvoy.Context var2 = AirConvoy.context(var0);
         if (!linked(var2) || var2.incoming() == null) {
            return;
         }

         Object var3 = AirConvoy.root(var0);
         if (var3 == var0 || !Boolean.TRUE.equals(AirConvoy.call(var0, "isPowered")) || AirConvoy.b(var0, "parked")) {
            return;
         }

         long var4 = ((Number)AirConvoy.call(var2.level(), "getGameTime")).longValue();
         int var6 = ((Number)AirConvoy.field(var3, var4 - ((Number)AirConvoy.field(var3, "lastInputTime")).longValue() <= 10L ? "input" : "latchedInput")).intValue();
         if (AirConvoy.b(var3, "parked") || !Boolean.TRUE.equals(AirConvoy.call(var3, "isPowered"))) {
            var6 = 0;
         }

         int var7 = ((Number)AirConvoy.field(var0, "input")).intValue();
         int var8 = var7 & -67457 | var6 & 67456;
         if (AirConvoy.b(var3, "swimming") || AirConvoy.b(var0, "swimming") || AirConvoy.b(var3, "flying")) {
            var8 = var8 & -4 | var6 & 3;
            if ((var6 & 3) == 0) {
               var8 &= -129;
            }
         }

         AirConvoy.call(var0, "receiveInput", var8, var4);
         if ((var6 & 3) != 0 && (AirConvoy.b(var3, "swimming") || AirConvoy.b(var0, "swimming"))) {
            double var9 = AirConvoy.d(var0, "throttle");
            double var11 = (var6 & 2) != 0 ? (double)-1.0F : (double)1.0F;
            if (Math.abs(var9) < 0.18) {
               AirConvoy.set(var0, "throttle", var11 * 0.18);
            }
         }
      } catch (Exception var13) {
         AirConvoy.warn(var13);
      }

   }

   public static void suspension(Object var0, Object var1, List<?> var2) {
      try {
         AirConvoy.Context var3 = AirConvoy.context(var0);
         if (!linked(var3) || !AirConvoy.b(var0, "flying") || AirConvoy.b(var0, "jetsStopping") || var2.size() < 2) {
            suspension.remove(var0);
            return;
         }

         Object var4 = AirConvoy.call(Class.forName("aerowalker.engine.walker.WalkerFrame"), "pose", AirConvoy.call(var1, "logicalPose"), AirConvoy.field(var0, "toSurface"), AirConvoy.d(var0, "frameScale"));
         Object var5 = AirConvoy.call(var0, "getBlockPos");
         Object var6 = AirConvoy.call(var0, "getLevel");
         Object var7 = AirConvoy.call(AirConvoy.call(var0, "getBlockState"), "getValue", Class.forName("aerowalker.engine.content.WalkerCoreBlock").getField("FACING").get((Object)null));
         Object var8 = AirConvoy.call(var7, "getNormal");
         double var9 = ((Number)AirConvoy.call(var8, "getX")).doubleValue();
         double var11 = ((Number)AirConvoy.call(var8, "getZ")).doubleValue();
         double var13 = (double)0.0F;
         double var15 = (double)0.0F;
         double var17 = (double)0.0F;
         double var19 = (double)0.0F;
         double var21 = (double)0.0F;
         double var23 = (double)0.0F;
         double var25 = Double.POSITIVE_INFINITY;
         double var27 = Double.NEGATIVE_INFINITY;
         double var29 = AirConvoy.d(var0, "jetPower");
         double var31 = FlightSupport.effectiveHover((WalkerCoreBlockEntity)var0) * var29 * var29 * ((double)3.0F - (double)2.0F * var29);
         ThreadLocal var33 = null;
         Object var34 = null;

         try {
            try {
               var33 = (ThreadLocal)Class.forName("aerowalker.jet.AmphibiousSupport").getField("FLIGHT_PROBE").get((Object)null);
               var34 = var33.get();
               var33.set(FlightSupport.waterSurface((WalkerCoreBlockEntity)var0));
            } catch (ClassNotFoundException var51) {
            }

            for(Object var36 : var2) {
               Object var37 = AirConvoy.field(var36, "built");
               if ("JET".equals(String.valueOf(AirConvoy.field(var37, "footKind")))) {
                  Object var38 = AirConvoy.call(var36, "hipLocal", var5);
                  double[] var39 = AirConvoy.vec(var38);
                  double var40 = var39[0] * var9 + var39[2] * var11;
                  Object var42 = AirConvoy.call(Class.forName("aerowalker.engine.walker.TerrainProbe"), "down", var6, AirConvoy.call(var4, "transformPosition", var38), ((Number)AirConvoy.call(AirConvoy.field(var37, "chain"), "reach")).doubleValue() + (double)96.0F, var1);
                  if (var42 != null) {
                     double var43 = AirConvoy.vec(AirConvoy.call(var42, "point"))[1];
                     double var45 = AirConvoy.vec(AirConvoy.field(var36, "anchor"))[1];
                     if (Double.isFinite(var43) && Double.isFinite(var45)) {
                        ++var13;
                        var15 += var40;
                        var17 += var43;
                        var19 += var40 * var40;
                        var21 += var40 * var43;
                        var23 += var43 + var31 - var45;
                        var25 = Math.min(var25, var40);
                        var27 = Math.max(var27, var40);
                     }
                  }
               }
            }
         } finally {
            if (var33 != null) {
               if (var34 == null) {
                  var33.remove();
               } else {
                  var33.set(var34);
               }
            }

         }

         double var54 = var13 * var19 - var15 * var15;
         if (var13 < (double)2.0F || var27 - var25 < (double)0.75F || var54 < 0.001) {
            return;
         }

         double var55 = (var13 * var21 - var15 * var17) / var54 / Math.max(0.05, AirConvoy.d(var0, "frameScale"));
         double var56 = Math.max((double)-0.75F, Math.min((double)0.75F, Math.atan(var55)));
         double[] var41 = (double[])suspension.computeIfAbsent(var0, (var1x) -> new double[]{(double)0.0F, dSafe(var0, "heightError")});
         var41[0] += Math.max(-0.05, Math.min(0.05, (var56 - var41[0]) * (double)0.25F));
         var41[1] += (Math.max((double)-8.0F, Math.min((double)8.0F, var23 / var13)) - var41[1]) * 0.35;
         AirConvoy.set(var0, "flightPitch", var41[0]);
         AirConvoy.set(var0, "heightError", var41[1]);
      } catch (Exception var53) {
         AirConvoy.warn(var53);
      }

   }

   private static double dSafe(Object var0, String var1) {
      try {
         return AirConvoy.d(var0, var1);
      } catch (Exception var3) {
         return (double)0.0F;
      }
   }

   public static void swimPrepare(Object var0, Object var1, Object var2) {
      try {
         AirConvoy.Context var3 = AirConvoy.context(var0);
         if (!linked(var3) || var3.incoming() == null || AirConvoy.b(var0, "flying") || AirConvoy.b(var0, "parked") || !Boolean.TRUE.equals(AirConvoy.call(var0, "isPowered"))) {
            return;
         }

         Object var4 = AirConvoy.root(var0);
         if (!AirConvoy.b(var4, "swimming")) {
            return;
         }

         Object var5 = AirConvoy.call(var0, "getLevel");
         Class var6 = Class.forName("aerowalker.engine.walker.WalkerSwim");
         double var7 = ((Number)AirConvoy.call(var6, "surface", var5, var2)).doubleValue();
         if (!Double.isFinite(var7)) {
            var7 = ((Number)AirConvoy.call(var6, "surface", var5, AirConvoy.call(var2, "subtract", (double)0.0F, (double)1.0F, (double)0.0F))).doubleValue();
         }

         if (!Double.isFinite(var7)) {
            var7 = ((Number)AirConvoy.call(var6, "surface", var5, AirConvoy.call(var2, "subtract", (double)0.0F, AirConvoy.d(var0, "standComHeight") + (double)0.5F, (double)0.0F))).doubleValue();
         }

         if (Double.isFinite(var7)) {
            AirConvoy.f(var0, "swimming").setBoolean(var0, true);
         }
      } catch (Exception var9) {
         AirConvoy.warn(var9);
      }

   }

   public static int reverse(int var0, Object var1) {
      try {
         return linked(AirConvoy.context(var1)) && AirConvoy.b(var1, "swimming") ? -1 : var0;
      } catch (Exception var3) {
         AirConvoy.warn(var3);
         return var0;
      }
   }

   public static boolean swimUpright(Object var0) {
      try {
         if (Boolean.TRUE.equals(AirConvoy.call(var0, "upright"))) {
            return true;
         } else {
            AirConvoy.Context var1 = AirConvoy.context(var0);
            return linked(var1) && !AirConvoy.b(var0, "flying") && AirConvoy.b(AirConvoy.root(var0), "swimming");
         }
      } catch (Exception var2) {
         AirConvoy.warn(var2);
         return false;
      }
   }
}
