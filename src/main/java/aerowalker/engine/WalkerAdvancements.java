package aerowalker.engine;

import aerowalker.engine.content.WalkerCoreBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public final class WalkerAdvancements {
   public static final String ROOT = "root";
   public static final String FIRST_STEP = "first_step";
   public static final String LIFTOFF = "liftoff";
   public static final String UP_THE_WALL = "up_the_wall";
   public static final String COLOSSUS = "colossus";
   public static final int COLOSSUS_BLOCKS = 1000;

   private WalkerAdvancements() {
   }

   public static void award(ServerPlayer player, String name) {
      AdvancementHolder advancement = player.server.getAdvancements().get(ResourceLocation.fromNamespaceAndPath("aerowalker", name));
      if (advancement != null && !player.getAdvancements().getOrStartProgress(advancement).isDone()) {
         player.getAdvancements().award(advancement, "done");
      }

   }

   public static void piloting(ServerPlayer pilot, WalkerCoreBlockEntity core, int keys) {
      for(String name : earned(core, keys)) {
         award(pilot, name);
      }

   }

   public static List<String> earned(WalkerCoreBlockEntity core, int keys) {
      List<String> out = new ArrayList<>(1);
      if (core.isPowered() && !core.parked) {
         boolean walking = !core.flying && core.stanceCount > 0 && Math.hypot(core.targetVelocity.x, core.targetVelocity.z) > (double)0.5F;
         if ((keys & 3) != 0 && walking) {
            out.add("first_step");
         }

         if (core.flying && !core.jetsStopping && core.jetPower >= 0.99) {
            out.add("liftoff");
         }

         if (core.climbing && core.surfaceUp.y < (double)0.5F) {
            out.add("up_the_wall");
         }

         return out;
      } else {
         return out;
      }
   }

   public static void assembled(ServerPlayer player, Component result) {
      if (isColossus(result)) {
         award(player, "colossus");
      }

   }

   public static boolean isColossus(Component result) {
      ComponentContents var3 = result.getContents();
      boolean var10000;
      if (var3 instanceof TranslatableContents message) {
         if ("aerowalker.assembly.success".equals(message.getKey()) && message.getArgs().length > 1) {
            Object var4 = message.getArgs()[1];
            if (var4 instanceof Number) {
               Number blocks = (Number)var4;
               if (blocks.intValue() >= 1000) {
                  var10000 = true;
                  return var10000;
               }
            }
         }
      }

      var10000 = false;
      return var10000;
   }
}
