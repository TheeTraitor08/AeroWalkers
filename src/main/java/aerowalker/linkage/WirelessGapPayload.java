package aerowalker.linkage;

import com.simibubi.create.AllItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record WirelessGapPayload(BlockPos mount, boolean increase) implements CustomPacketPayload {
   private static final CustomPacketPayload.Type<WirelessGapPayload> TYPE = new CustomPacketPayload.Type(ResourceLocation.fromNamespaceAndPath("aerowalker", "wireless_gap"));
   private static final StreamCodec<RegistryFriendlyByteBuf, WirelessGapPayload> CODEC = StreamCodec.of((buffer, value) -> {
      buffer.writeBlockPos(value.mount);
      buffer.writeBoolean(value.increase);
   }, (buffer) -> new WirelessGapPayload(buffer.readBlockPos(), buffer.readBoolean()));

   public static boolean holdsAdjuster(Player player) {
      return isAdjuster(player.getMainHandItem()) || isAdjuster(player.getOffhandItem());
   }

   private static boolean isAdjuster(ItemStack var0) {
      return AllItems.WRENCH.isIn(var0);
   }

   public boolean apply(ServerPlayer var1) {
      return false;
   }

   public CustomPacketPayload.Type<WirelessGapPayload> type() {
      return TYPE;
   }

   public static void register(RegisterPayloadHandlersEvent event) {
      event.registrar("3").playToServer(TYPE, CODEC, (packet, context) -> {
         Player patt0$temp = context.player();
         if (patt0$temp instanceof ServerPlayer player) {
            packet.apply(player);
         }

      });
   }
}
