package aerowalker.engine;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class WalkersClientConfig {
   public static final ModConfigSpec SPEC;
   public static final ModConfigSpec.BooleanValue REMEMBER_WALK_KEYS, IGNORE_OWN_LIMBS, COLOURED_ASSEMBLY;
   public static final ModConfigSpec.IntValue ASSEMBLY_HULL_RGB, ASSEMBLY_LIMB_RGB, ASSEMBLY_SINGLE_RGB;
   public static boolean ignoreOwnLimbs(){return !SPEC.isLoaded()||IGNORE_OWN_LIMBS.get();}
   public static int assemblyColor(int index){
      if(SPEC.isLoaded()&&!COLOURED_ASSEMBLY.get())return ASSEMBLY_SINGLE_RGB.get();
      if(index==0)return SPEC.isLoaded()?ASSEMBLY_HULL_RGB.get():0xE84B45;
      int base=SPEC.isLoaded()?ASSEMBLY_LIMB_RGB.get():0xF09A39;
      double shade=1-.12*((index-1)%4);
      return ((int)(((base>>16)&255)*shade)<<16)|((int)(((base>>8)&255)*shade)<<8)|(int)((base&255)*shade);
   }

   private WalkersClientConfig() {
   }

   public static boolean rememberWalkKeys() {
      return !SPEC.isLoaded() || (Boolean)REMEMBER_WALK_KEYS.get();
   }

   static {
      ModConfigSpec.Builder b = new ModConfigSpec.Builder();
      REMEMBER_WALK_KEYS = b.translation("aerowalker.config.remember_walk_keys").define("rememberWalkKeys", true);
      IGNORE_OWN_LIMBS=b.translation("aerowalker.config.camera_limbs").define("ignoreOwnLimbs",true);
      b.translation("aerowalker.config.preview").push("assemblyPreview");
      COLOURED_ASSEMBLY=b.translation("aerowalker.config.preview_colored").define("colouredAssembly",true);
      ASSEMBLY_HULL_RGB=b.translation("aerowalker.config.preview_hull").defineInRange("hullRGB",0xE84B45,0,0xFFFFFF);
      ASSEMBLY_LIMB_RGB=b.translation("aerowalker.config.preview_limb").defineInRange("limbRGB",0xF09A39,0,0xFFFFFF);
      ASSEMBLY_SINGLE_RGB=b.translation("aerowalker.config.preview_single").defineInRange("singleRGB",0x66666B,0,0xFFFFFF);
      b.pop();
      SPEC = b.build();
   }
}
