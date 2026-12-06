package aerowalker.linkage;

import java.io.PrintStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

public final class AirConvoy {
   private static final Class<?> C = load();
   private static final Map<String, Field> fields = new ConcurrentHashMap<>();
   private static final Map<String, Method> methods = new ConcurrentHashMap<>();
   private static final Set<String> warnings = new HashSet<>();
   private static final Map<Object, Long> attempts = new WeakHashMap<>();
   private static final double DRAWBAR = 1.96;
   private static final Map<Key, Joint> joints = new HashMap<>();
   private static final Map<Object, Double> pitchTargets = new WeakHashMap<>();

   private static Class<?> load() {
      try {
         return Class.forName("aerowalker.linkage.Convoys");
      } catch (ClassNotFoundException var1) {
         throw new IllegalStateException(var1);
      }
   }

   static Object field(Object var0, String var1) throws Exception {
      return f(var0, var1).get(var0);
   }

   static Field f(Object var0, String var1) throws Exception {
      String var10000 = var0.getClass().getName();
      String var2 = var10000 + "#" + var1;
      Field var3 = (Field)fields.get(var2);
      if (var3 != null) {
         return var3;
      } else {
         for(Class var4 = var0.getClass(); var4 != null; var4 = var4.getSuperclass()) {
            try {
               var3 = var4.getDeclaredField(var1);
               var3.setAccessible(true);
               fields.put(var2, var3);
               return var3;
            } catch (NoSuchFieldException ignored) { }
         }

         throw new NoSuchFieldException(var2);
      }
   }

   static Object call(Object var0, String var1, Object... var2) throws Exception {
      Class var10000;
      if (var0 instanceof Class var4) {
         var10000 = var4;
      } else {
         var10000 = var0.getClass();
      }

      Class var3 = var10000;
      String var13 = var3.getName() + "#" + var1 + "/" + var2.length;

      for(Object var8 : var2) {
         var13 = var13 + "/" + (var8 == null ? "null" : var8.getClass().getName());
      }

      Method var14 = (Method)methods.get(var13);
      if (var14 == null) {
         label105:
         for(Class var15 = var3; var15 != null; var15 = var15.getSuperclass()) {
            label102:
            for(Method var10 : var15.getDeclaredMethods()) {
               if (var10.getName().equals(var1) && var10.getParameterCount() == var2.length) {
                  Class[] var11 = var10.getParameterTypes();

                  for(int var12 = 0; var12 < var11.length; ++var12) {
                     if (var2[var12] != null && !box(var11[var12]).isInstance(var2[var12])) {
                        continue label102;
                     }
                  }

                  var14 = var10;
                  break label105;
               }
            }
         }

         if (var14 == null) {
            for(Method var21 : var3.getMethods()) {
               if (var21.getName().equals(var1) && var21.getParameterCount() == var2.length) {
                  boolean var22 = true;

                  for(int var23 = 0; var23 < var2.length; ++var23) {
                     if (var2[var23] != null && !box(var21.getParameterTypes()[var23]).isInstance(var2[var23])) {
                        var22 = false;
                     }
                  }

                  if (var22) {
                     var14 = var21;
                     break;
                  }
               }
            }
         }

         if (var14 == null) {
            throw new NoSuchMethodException(var13);
         }

         var14.setAccessible(true);
         methods.put(var13, var14);
      }

      return var14.invoke(var0 instanceof Class ? null : var0, var2);
   }

   private static Class<?> box(Class<?> var0) {
      return var0 == Boolean.TYPE ? Boolean.class : (var0 == Integer.TYPE ? Integer.class : (var0 == Long.TYPE ? Long.class : (var0 == Double.TYPE ? Double.class : (var0 == Float.TYPE ? Float.class : var0))));
   }

   static double d(Object var0, String var1) throws Exception {
      return f(var0, var1).getDouble(var0);
   }

   static boolean b(Object var0, String var1) throws Exception {
      return f(var0, var1).getBoolean(var0);
   }

   static void set(Object var0, String var1, double var2) throws Exception {
      f(var0, var1).setDouble(var0, var2);
   }

   private static Object get(Object var0, Object var1) {
      return ((Map)var0).get(var1);
   }

   private static double clamp(double var0, double var2) {
      return Math.max(-var2, Math.min(var2, var0));
   }

   static Context context(Object var0) throws Exception {
      Object var1 = call(var0, "getLevel");
      if (var1 != null && Class.forName("net.minecraft.server.level.ServerLevel").isInstance(var1)) {
         Object var2 = call(C, "get", var1);
         Object var3 = call(var0, "walkerId");
         Object var4 = field(var2, "links");
         return new Context(var1, get(var4, var3), get(var4, get(field(var2, "outgoing"), var3)));
      } else {
         return null;
      }
   }

   static Object mount(Context var0, Object var1, String var2) throws Exception {
      return var1 == null ? null : call(C, "resolve", var0.level, field(var1, var2), b(var1, "physical"));
   }

   static Object core(Object var0) throws Exception {
      return var0 == null ? null : field(var0, "core");
   }

   private static boolean active(Object var0) throws Exception {
      return var0 != null && b(var0, "flying") && !b(var0, "jetsStopping") && (Boolean)call(var0, "isPowered");
   }

   private static boolean flying(Object var0) throws Exception {
      return var0 != null && b(var0, "flying");
   }

   static double[] vec(Object var0) throws Exception {
      return new double[]{d(var0, "x"), d(var0, "y"), d(var0, "z")};
   }

   private static double[] pos(Object var0) throws Exception {
      return vec(call(var0, "center"));
   }

   private static double[] anchor(Object var0, boolean var1) throws Exception {
      return vec(call(var0, "anchor", var1));
   }

   private static double[] sub(double[] var0, double[] var1) {
      return new double[]{var0[0] - var1[0], var0[1] - var1[1], var0[2] - var1[2]};
   }

   private static double[] direction(double[] var0) {
      double var1 = Math.hypot(var0[0], var0[2]);
      return var1 < 0.001 ? new double[]{(double)0.0F, (double)0.0F, (double)0.0F} : new double[]{var0[0] / var1, (double)0.0F, var0[2] / var1};
   }

   static void warn(Exception var0) {
      if (warnings.add(var0.toString())) {
         System.err.println("[AeroWalker Air] flight extension failed: " + var0);
         var0.printStackTrace();
      }

   }

   public static void beforeSteer(Object var0, Object var1) {
      try {
         Context var2 = context(var0);
         if (var2 == null) {
            return;
         }

         if (var2.incoming != null) {
            ensureLink(var2, var2.incoming);
         }

         if (var2.outgoing != null) {
            ensureLink(var2, var2.outgoing);
         }

         if (var2.incoming == null) {
            return;
         }

         Object var3 = root(var0);
         if (var3 == var0) {
            return;
         }

         boolean var4 = active(var3);
         boolean var5 = flying(var0);
         boolean var6 = b(var0, "jetsStopping");
         if (var4) {
            set(var0, "hoverHeight", d(var3, "hoverHeight"));
         }

         if (var4 && !var5 || !var4 && var5 && !var6 || var4 && var5 && var6) {
            long var7 = (Long)call(var2.level, "getGameTime");
            if (var7 - (Long)attempts.getOrDefault(var0, -100L) < 20L) {
               return;
            }

            attempts.put(var0, var7);
            if (var4 && (!(Boolean)call(var0, "isPowered") || b(var0, "parked"))) {
               return;
            }

            call(Class.forName("aerowalker.engine.walker.WalkerFlight"), "toggle", var0, var1, call(var0, "walking"), call(var0, "isPowered"));
         }
      } catch (Exception var9) {
         warn(var9);
      }

   }

   private static double len(double[] var0) {
      return Math.sqrt(var0[0] * var0[0] + var0[1] * var0[1] + var0[2] * var0[2]);
   }

   private static double[] add(double[] var0, double[] var1, double var2) {
      return new double[]{var0[0] + var1[0] * var2, var0[1] + var1[1] * var2, var0[2] + var1[2] * var2};
   }

   private static double dot(double[] var0, double[] var1) {
      return var0[0] * var1[0] + var0[1] * var1[1] + var0[2] * var1[2];
   }

   public static int reverseMask(Object var0) {
      int var10000;
      try {
         var10000 = b(var0, "flying") ? -1 : -3;
      } catch (Exception var2) {
         warn(var2);
         return ConvoyUpgrade.reverse(-3, var0);
      }

      return ConvoyUpgrade.reverse(var10000, var0);
   }

   private static Object jvec(double[] var0) throws Exception {
      return Class.forName("org.joml.Vector3d").getConstructor(Double.TYPE, Double.TYPE, Double.TYPE).newInstance(var0[0], var0[1], var0[2]);
   }

   private static Key key(Object var0) throws Exception {
      return new Key(field(var0, "ahead"), field(var0, "trailer"));
   }

   private static boolean valid(Joint var0) throws Exception {
      return var0 != null && (Boolean)call(var0.handle, "isValid");
   }

   private static void remove(Key var0) throws Exception {
      Joint var1 = (Joint)joints.remove(var0);
      if (valid(var1)) {
         call(var1.handle, "remove");
      }

   }

   public static void sweep(Object var0) {
      try {
         long var1 = (Long)call(var0, "getGameTime");

         for(Key var4 : new ArrayList<>(joints.keySet())) {
            Joint var5 = (Joint)joints.get(var4);
            if (var5.level == var0 && (var5.seen < var1 - 1L || !valid(var5))) {
               remove(var4);
            }
         }
      } catch (Exception var6) {
         warn(var6);
      }

   }

   static double[] localForward(Object var0) throws Exception {
      return GroundConvoyDrive.localForward(var0);
   }

   private static Object pivot(Object var0, boolean var1) throws Exception {
      double[] var2 = vec(call(var0, "localAnchor", var1));
      double var3 = Math.max(0.05, d(core(var0), "frameScale"));
      return jvec(add(var2, localForward(var0), (double)(var1 ? -1 : 1) * 1.96 / ((double)2.0F * var3)));
   }

   private static Object frame(Object var0) throws Exception {
      double[] var1 = localForward(var0);
      Object var2 = Class.forName("org.joml.Quaterniond").getConstructor().newInstance();
      return call(var2, "rotationY", Math.atan2(-var1[2], var1[0]));
   }

   private static Object pipeline(Object var0) throws Exception {
      Class var1 = Class.forName("dev.ryanhcode.sable.api.sublevel.SubLevelContainer");
      Class var2 = Class.forName("net.minecraft.server.level.ServerLevel");
      Object var3 = var1.getMethod("getContainer", var2).invoke((Object)null, var0);
      if (var3 == null) {
         throw new IllegalStateException("Missing server sublevel container");
      } else {
         return call(call(var3, "physicsSystem"), "getPipeline");
      }
   }

   private static boolean airLink(Object var0, Object var1) throws Exception {
      return flying(core(var0)) || flying(core(var1)) || flying(root(core(var0)));
   }

   private static void ensureLink(Context var0, Object var1) throws Exception {
      Object var2 = mount(var0, var1, "ahead");
      Object var3 = mount(var0, var1, "trailer");
      if (var2 != null && var3 != null) {
         if (b(var1, "physical") || airLink(var2, var3)) {
            ensureJoint(var2, var3, var1);
         }

      }
   }

   private static boolean ensureJoint(Object var0, Object var1, Object var2) throws Exception {
      return SolidChain.ready(var0, var1, var2);
   }

   public static void tension(Object var0, Object var1, Object var2, double var3, boolean var5, Object var6) {
   }

   static Object root(Object var0) throws Exception {
      Set var1 = Collections.newSetFromMap(new IdentityHashMap());

      Object var4;
      for(Object var2 = var0; var1.add(var2); var2 = var4) {
         Context var3 = context(var2);
         if (var3 == null || var3.incoming == null) {
            return var2;
         }

         var4 = core(mount(var3, var3.incoming, "ahead"));
         if (var4 == null) {
            return var2;
         }
      }

      return var0;
   }

   private static double wrap(double var0) {
      return Math.atan2(Math.sin(var0), Math.cos(var0));
   }

   private static double[] unit(double[] var0) {
      double var1 = len(var0);
      return var1 < 1.0E-6 ? new double[]{(double)0.0F, (double)0.0F, (double)0.0F} : add(new double[3], var0, (double)1.0F / var1);
   }

   private static double[] worldVelocity(Object var0) throws Exception {
      return vec(field(field(var0, "hull"), "latestLinearVelocity"));
   }

   private static double[] inFrame(Object var0, double[] var1) throws Exception {
      return vec(call(field(var0, "toSurface"), "transform", jvec(var1)));
   }

   private static double[] worldTarget(Object var0) throws Exception {
      return vec(call(field(var0, "toSurface"), "transformInverse", jvec(vec(field(var0, "targetVelocity")))));
   }

   private static double angle(double[] var0) {
      return Math.atan2(-var0[2], var0[0]);
   }

   private static double yawFor(Object var0, Object var1, double[] var2) throws Exception {
      return wrap(angle(inFrame(var0, var2)) - angle(localForward(var1)));
   }

   public static boolean attachedUpright(Object var0) throws Exception {
      Context var1 = context(var0);
      return flying(var0) || var1 != null && (var1.incoming != null && b(var1.incoming, "physical") || var1.outgoing != null && b(var1.outgoing, "physical")) || (Boolean)call(var0, "upright");
   }

   public static double renderLength(Object var0, Object var1, Object var2) throws Exception {
      return !b(var0, "physical") && !airLink(var1, var2) ? d(var0, "chainLength") : (double)2.0F;
   }

   private static double safeSpeed(Context var0) throws Exception {
      double var1 = (double)1.0F;
      Set var3 = Collections.newSetFromMap(new IdentityHashMap());
      Object var4 = var0.outgoing;

      while(true) {
         if (var4 != null && var3.add(var4)) {
            Object var5 = mount(var0, var4, "ahead");
            Object var6 = mount(var0, var4, "trailer");
            if (var5 != null && var6 != null && active(core(var6))) {
               Joint var10000 = (Joint)joints.get(key(var4));
               if (true) {
                  double var7 = len(sub(anchor(var5, true), anchor(var6, false)));
                  double var9 = dot(direction(vec(call(var5, "forward"))), direction(vec(call(var6, "forward"))));
                  if (var7 > 2.02) {
                     var1 = (double)0.0F;
                  } else if (var7 > 1.98) {
                     var1 = Math.min(var1, (double)0.25F);
                  }

                  var1 = Math.min(var1, Math.max(0.18, Math.min((double)1.0F, (var9 + 0.05) / 0.9)));
                  Context var11 = context(core(var6));
                  var4 = var11 == null ? null : var11.outgoing;
                  continue;
               }
            }

            return (double)0.0F;
         }

         return var1;
      }
   }

   private static void level(Object var0) throws Exception {
      set(var0, "flightPitch", (double)0.0F);
      set(var0, "flightRoll", (double)0.0F);
      set(var0, "leanPitch", (double)0.0F);
      set(var0, "leanRoll", (double)0.0F);
      set(var0, "motionRoll", (double)0.0F);
      set(var0, "leanPitchTarget", (double)0.0F);
      set(var0, "leanRollTarget", (double)0.0F);
      call(field(var0, "terrainNormal"), "set", (double)0.0F, (double)1.0F, (double)0.0F);
   }

   private static void movement(Object var0, double[] var1) throws Exception {
      double[] var2 = inFrame(var0, var1);
      double var3 = Math.max(0.05, d(var0, "frameScale"));
      call(field(var0, "targetVelocity"), "set", var2[0] / var3, (double)0.0F, var2[2] / var3);
   }

   public static void afterFlight(Object var0, Object var1) {
      GroundConvoyDrive.afterFlight(var0, var1);
   }

   static record Context(Object level, Object incoming, Object outgoing) {
   }

   private static record Key(Object ahead, Object trailer) {
   }

   private static record Joint(Object handle, Object level, Object a, Object z, long seen) {
   }
}
