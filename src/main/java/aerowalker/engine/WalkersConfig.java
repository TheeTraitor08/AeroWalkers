package aerowalker.engine;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class WalkersConfig {
   public static final ModConfigSpec SPEC;
   public static final ModConfigSpec.BooleanValue JET_FLIGHT, JET_OVERHEAT;
   public static final ModConfigSpec.DoubleValue HEAT_SECONDS, COOL_SECONDS;
   public static boolean jetOverheat(){return !SPEC.isLoaded() || JET_OVERHEAT.get();}
   public static double heatSeconds(){return SPEC.isLoaded()?HEAT_SECONDS.get():10;}
   public static double coolSeconds(){return SPEC.isLoaded()?COOL_SECONDS.get():15;}
   public static final int DEFAULT_BLOCKS = 32768, DEFAULT_LIMBS = 64, DEFAULT_JOINTS = 64;
   public static final ModConfigSpec.IntValue MAX_BLOCKS, MAX_LIMBS, MAX_JOINTS;
   public static final ModConfigSpec.BooleanValue SAFE_ATTACHMENTS, IGNORE_NATURAL_LEAVES;
   public static boolean ignoreNaturalLeaves(){return !SPEC.isLoaded() || IGNORE_NATURAL_LEAVES.get();}
   public static final ModConfigSpec.DoubleValue WALK_SPEED, LARGE_WALK_SPEED, JET_SPEED, SWIM_SPEED, JET_ACCEL, SWIM_ACCEL, JUMP_HEIGHT, LIMB_LINEAR_SPEED, LIMB_ANGULAR_SPEED;
   public static double walkSpeed(){return SPEC.isLoaded()?WALK_SPEED.get():14;}
   public static double largeWalkSpeed(){return SPEC.isLoaded()?LARGE_WALK_SPEED.get():18;}
   public static double jetSpeed(){return SPEC.isLoaded()?JET_SPEED.get():25;}
   public static double swimSpeed(){return SPEC.isLoaded()?SWIM_SPEED.get():12;}
   public static double jetAccel(){return SPEC.isLoaded()?JET_ACCEL.get():7;}
   public static double swimAccel(){return SPEC.isLoaded()?SWIM_ACCEL.get():5;}
   public static double jumpHeight(){return SPEC.isLoaded()?JUMP_HEIGHT.get():2;}
   public static double limbLinearSpeed(){return SPEC.isLoaded()?LIMB_LINEAR_SPEED.get():40;}
   public static double limbAngularSpeed(){return SPEC.isLoaded()?LIMB_ANGULAR_SPEED.get():16;}


   public static int maxBlocks() { return SPEC.isLoaded() ? MAX_BLOCKS.get() : DEFAULT_BLOCKS; }
   public static int maxLimbs() { return SPEC.isLoaded() ? MAX_LIMBS.get() : DEFAULT_LIMBS; }
   public static int maxJoints() { return SPEC.isLoaded() ? MAX_JOINTS.get() : DEFAULT_JOINTS; }
   public static boolean safeAttachments() { return !SPEC.isLoaded() || SAFE_ATTACHMENTS.get(); }

   private WalkersConfig() {
   }

   public static boolean jetFlight() {
      return !SPEC.isLoaded() || (Boolean)JET_FLIGHT.get();
   }

   static {
      ModConfigSpec.Builder b = new ModConfigSpec.Builder();
      JET_FLIGHT = b.translation("aerowalker.config.jet_flight").define("jetFlight", true);
      b.translation("aerowalker.config.assembly").push("assembly");
      MAX_BLOCKS = b
          .translation("aerowalker.config.max_blocks").defineInRange("maxBlocks", DEFAULT_BLOCKS, 1, 262144);
      MAX_LIMBS = b
          .translation("aerowalker.config.max_limbs").defineInRange("maxLimbs", DEFAULT_LIMBS, 1, 256);
      MAX_JOINTS = b
          .translation("aerowalker.config.max_joints").defineInRange("maxJointsPerLimb", DEFAULT_JOINTS, 1, 128);
      SAFE_ATTACHMENTS = b
          .translation("aerowalker.config.safe_attachments").define("safeAttachments", true);
      b.pop();
      b.translation("aerowalker.config.movement").push("movement");
      IGNORE_NATURAL_LEAVES=b.translation("aerowalker.config.ignore_natural_leaves").comment("Ground walkers pass through naturally generated, non-persistent leaves. Logs and player-placed leaves remain solid.").define("ignoreNaturalLeaves",true);
      WALK_SPEED=b.translation("aerowalker.config.walk_speed").defineInRange("walkSpeed",14.0,1.0,80.0);
      LARGE_WALK_SPEED=b.translation("aerowalker.config.large_walk_speed").defineInRange("largeWalkSpeed",18.0,1.0,80.0);
      JET_SPEED=b.translation("aerowalker.config.jet_speed").defineInRange("jetSpeed",25.0,1.0,100.0);
      SWIM_SPEED=b.translation("aerowalker.config.swim_speed").defineInRange("swimSpeed",12.0,1.0,50.0);
      JET_ACCEL=b.translation("aerowalker.config.jet_accel").defineInRange("jetAcceleration",7.0,.5,40.0);
      SWIM_ACCEL=b.translation("aerowalker.config.swim_accel").defineInRange("swimAcceleration",5.0,.5,30.0);
      JUMP_HEIGHT=b.translation("aerowalker.config.jump_height").defineInRange("jumpHeightMultiplier",2.0,.1,5.0);
      LIMB_LINEAR_SPEED=b.translation("aerowalker.config.limb_linear").defineInRange("limbLinearSpeed",40.0,5.0,100.0);
      LIMB_ANGULAR_SPEED=b.translation("aerowalker.config.limb_angular").defineInRange("limbAngularSpeed",16.0,1.0,40.0);
      b.pop();
      b.translation("aerowalker.config.jet_heat").push("jetHeat");
      JET_OVERHEAT=b.translation("aerowalker.config.jet_overheat").define("enabled",true);
      HEAT_SECONDS=b.translation("aerowalker.config.heat_seconds").defineInRange("heatSeconds",10.0,1.0,120.0);
      COOL_SECONDS=b.translation("aerowalker.config.cool_seconds").defineInRange("coolSeconds",15.0,1.0,120.0);
      b.pop();
      SPEC = b.build();
   }
}
