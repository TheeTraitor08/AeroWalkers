package aerowalker.engine.client;

import aerowalker.engine.walker.WalkerAssemblyShow;
import com.simibubi.create.AllSpecialTextures;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.createmod.catnip.outliner.Outliner;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.client.event.ClientTickEvent;

public final class AssemblyShowClient {
   private static final List<Show> SHOWS = new ArrayList<>();

   private AssemblyShowClient() {
   }

   public static void show(List<List<BlockPos>> parts) {
      for(Show old:SHOWS)for(Object slot:old.slots)Outliner.getInstance().remove(slot);
      SHOWS.clear();if(parts.isEmpty())return;
      Object[] slots = new Object[parts.size()];

      for(int i = 0; i < slots.length; ++i) {
         slots[i] = new Object();
      }

      SHOWS.add(new Show(parts, slots, new int[]{0}));
   }

   public static void onClientTick(ClientTickEvent.Post event) {
      if (!SHOWS.isEmpty()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level == null) {
            SHOWS.clear();
         } else if (!mc.isPaused()) {
            Iterator<Show> it = SHOWS.iterator();

            while(it.hasNext()) {
               Show show = (Show)it.next();
               int t = show.ticks[0]++;
               if (t >= WalkerAssemblyShow.TIMEOUT) {
                  for(Object slot : show.slots) {
                     Outliner.getInstance().remove(slot);
                  }

                  it.remove();
               } else {
                  int n = show.parts.size();

                  for(int i = 0; i < n; ++i) {
                     int start = WalkerAssemblyShow.startOf(i, n);
                     if (start > t) {
                        break;
                     }

                     if (start < t) {
                        Outliner.getInstance().keep(show.slots[i]);
                     } else {
                        Outliner.getInstance().showCluster(show.slots[i], (Iterable)show.parts.get(i)).colored(aerowalker.engine.WalkersClientConfig.assemblyColor(i)).lineWidth(0.0625F).withFaceTexture(AllSpecialTextures.SELECTION);
                     }
                  }
               }
            }

         }
      }
   }

   private static record Show(List<List<BlockPos>> parts, Object[] slots, int[] ticks) {
   }
}
