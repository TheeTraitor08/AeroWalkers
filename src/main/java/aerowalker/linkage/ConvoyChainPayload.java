package aerowalker.linkage;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record ConvoyChainPayload(UUID ahead, UUID trailer, Vec3 rearMount, Vec3 frontMount, boolean wireless, List<Vec3> chainPoints) implements CustomPacketPayload {
   private static final CustomPacketPayload.Type<ConvoyChainPayload> TYPE = new CustomPacketPayload.Type(ResourceLocation.fromNamespaceAndPath("aerowalker", "convoy_chain"));
   public static Consumer<ConvoyChainPayload> clientReceiver = (packet) -> {
   };
   private static final StreamCodec<RegistryFriendlyByteBuf, ConvoyChainPayload> CODEC = new StreamCodec<RegistryFriendlyByteBuf, ConvoyChainPayload>() {
      public ConvoyChainPayload decode(RegistryFriendlyByteBuf buf) {
         UUID ahead = buf.readUUID();
         UUID trailer = buf.readUUID();
         Vec3 rear = ConvoyChainPayload.readPoint(buf);
         Vec3 front = ConvoyChainPayload.readPoint(buf);
         boolean wireless = buf.readBoolean();
         int count = buf.readUnsignedByte();
         if (count > 24) {
            throw new DecoderException("Invalid convoy chain point count");
         } else {
            List<Vec3> points = new ArrayList<>(count);

            for(int i = 0; i < count; ++i) {
               points.add(ConvoyChainPayload.readPoint(buf));
            }

            return new ConvoyChainPayload(ahead, trailer, rear, front, wireless, points);
         }
      }

      public void encode(RegistryFriendlyByteBuf buf, ConvoyChainPayload packet) {
         buf.writeUUID(packet.ahead);
         buf.writeUUID(packet.trailer);
         ConvoyChainPayload.writePoint(buf, packet.rearMount);
         ConvoyChainPayload.writePoint(buf, packet.frontMount);
         buf.writeBoolean(packet.wireless);
         buf.writeByte(packet.chainPoints.size());

         for(Vec3 point : packet.chainPoints) {
            ConvoyChainPayload.writePoint(buf, point);
         }

      }
   };

   private static Vec3 readPoint(RegistryFriendlyByteBuf buf) {
      return new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
   }

   private static void writePoint(RegistryFriendlyByteBuf buf, Vec3 point) {
      buf.writeDouble(point.x);
      buf.writeDouble(point.y);
      buf.writeDouble(point.z);
   }

   static void send(ServerLevel level, ServerSubLevel ahead, ServerSubLevel trailer, Vec3 rearMount, Vec3 frontMount, boolean wireless, List<Vec3> points) {
      HashSet<UUID> players = new HashSet<>(ahead.getTrackingPlayers());
      players.addAll(trailer.getTrackingPlayers());
      if (!players.isEmpty()) {
         ConvoyChainPayload packet = new ConvoyChainPayload(ahead.getUniqueId(), trailer.getUniqueId(), rearMount, frontMount, wireless, points);

         for(UUID id : players) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(id);
            if (player != null && player.level() == level) {
               PacketDistributor.sendToPlayer(player, packet, new CustomPacketPayload[0]);
            }
         }

      }
   }

   public CustomPacketPayload.Type<ConvoyChainPayload> type() {
      return TYPE;
   }

   public static void register(RegisterPayloadHandlersEvent event) {
      event.registrar("6").playToClient(TYPE, CODEC, (packet, context) -> clientReceiver.accept(packet));
   }
}
