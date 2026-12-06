package aerowalker.engine.walker;

import aerowalker.engine.WalkerEngine;
import java.util.ArrayDeque;
import java.util.Queue;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

@EventBusSubscriber(
   modid = "aerowalker"
)
public final class WalkerDeferred {
   private static final Queue<Runnable> LATER = new ArrayDeque<>();

   private WalkerDeferred() {
   }

   public static void later(Runnable work) {
      LATER.add(work);
   }

   @SubscribeEvent
   public static void onServerTick(ServerTickEvent.Post event) {
      for(int n = LATER.size(); n > 0; --n) {
         Runnable work = (Runnable)LATER.poll();
         if (work == null) {
            break;
         }

         try {
            work.run();
         } catch (RuntimeException var4) {
            Logger var10000 = WalkerEngine.LOGGER;
            String var10001 = "Walker rebuild failed";
         }
      }

   }
}
