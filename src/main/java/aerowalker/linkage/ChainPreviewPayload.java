package aerowalker.linkage;

import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record ChainPreviewPayload(UUID hull, Vec3 start, InteractionHand hand, boolean wireless) implements CustomPacketPayload {
   private static final CustomPacketPayload.Type<ChainPreviewPayload> TYPE = new CustomPacketPayload.Type(ResourceLocation.fromNamespaceAndPath("aerowalker", "chain_preview"));
   public static Consumer<ChainPreviewPayload> receiver = (packet) -> {
   };
   private static final StreamCodec<RegistryFriendlyByteBuf, ChainPreviewPayload> CODEC = StreamCodec.of((buffer, value) -> {
      buffer.writeBoolean(value.hull != null);
      if (value.hull != null) {
         buffer.writeUUID(value.hull);
         buffer.writeDouble(value.start.x);
         buffer.writeDouble(value.start.y);
         buffer.writeDouble(value.start.z);
         buffer.writeEnum(value.hand);
         buffer.writeBoolean(value.wireless);
      }
   }, (buffer) -> buffer.readBoolean() ? new ChainPreviewPayload(buffer.readUUID(), new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble()), (InteractionHand)buffer.readEnum(InteractionHand.class), buffer.readBoolean()) : clear());

   static ChainPreviewPayload clear() {
      return new ChainPreviewPayload((UUID)null, Vec3.ZERO, InteractionHand.MAIN_HAND, false);
   }

   public CustomPacketPayload.Type<ChainPreviewPayload> type() {
      return TYPE;
   }

   public static void register(RegisterPayloadHandlersEvent event) {
      event.registrar("3").playToClient(TYPE, CODEC, (packet, context) -> receiver.accept(packet));
   }
}
