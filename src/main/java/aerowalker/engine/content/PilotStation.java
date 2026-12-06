package aerowalker.engine.content;

import com.simibubi.create.content.redstone.link.RedstoneLinkNetworkHandler;
import com.simibubi.create.content.redstone.link.RedstoneLinkNetworkHandler.Frequency;
import com.simibubi.create.content.redstone.link.controller.LinkedControllerServerHandler;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.IntFunction;
import net.createmod.catnip.data.Couple;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public interface PilotStation {
   @Nullable UUID linkedWalker();

   ItemStack frequency(int var1);

   int poweredKeys();

   void setPoweredKeys(int var1);

   default void showKeys(int keys) {
   }

   default void setFrequency(int slot, ItemStack stack) {
   }

   static int redstone(Level level, BlockPos at, UUID player, IntFunction<ItemStack> frequency, int keys, int poweredBefore) {
      List<Couple<RedstoneLinkNetworkHandler.Frequency>> held = new ArrayList<>();
      List<Couple<RedstoneLinkNetworkHandler.Frequency>> released = new ArrayList<>();
      int nowPowered = 0;

      for(int i = 0; i < PilotControlsBlockEntity.REDSTONE_KEYS.length; ++i) {
         Couple<RedstoneLinkNetworkHandler.Frequency> freq = Couple.create(Frequency.of((ItemStack)frequency.apply(2 * i)), Frequency.of((ItemStack)frequency.apply(2 * i + 1)));
         if (freq.getFirst() != Frequency.EMPTY || freq.getSecond() != Frequency.EMPTY) {
            int bit = PilotControlsBlockEntity.REDSTONE_KEYS[i];
            if ((keys & bit) != 0) {
               held.add(freq);
               nowPowered |= bit;
            } else if ((poweredBefore & bit) != 0) {
               released.add(freq);
            }
         }
      }

      if (!held.isEmpty()) {
         LinkedControllerServerHandler.receivePressed(level, at, player, held, true);
      }

      if (!released.isEmpty()) {
         LinkedControllerServerHandler.receivePressed(level, at, player, released, false);
      }

      return nowPowered;
   }
}
