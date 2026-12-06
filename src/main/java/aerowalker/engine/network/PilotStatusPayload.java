package aerowalker.engine.network;

import aerowalker.engine.client.PilotInput;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record PilotStatusPayload(boolean found, boolean powered, int rpm, boolean jetJump, boolean calcifer, float speed, float jetHeat) implements CustomPacketPayload {
   public static final CustomPacketPayload.Type<PilotStatusPayload> TYPE = new CustomPacketPayload.Type(ResourceLocation.fromNamespaceAndPath("aerowalker", "pilot_status"));
   public static final StreamCodec<ByteBuf, PilotStatusPayload> STREAM_CODEC;
   public static final PilotStatusPayload NONE;

   public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
      return TYPE;
   }

   public static void handle(PilotStatusPayload msg, IPayloadContext ctx) {
      if (FMLEnvironment.dist.isClient()) {
         ctx.enqueueWork(() -> PilotInput.status(msg));
      }
   }

   static {
      STREAM_CODEC = StreamCodec.of((b,m)->{b.writeBoolean(m.found);b.writeBoolean(m.powered);b.writeInt(m.rpm);b.writeBoolean(m.jetJump);b.writeBoolean(m.calcifer);b.writeFloat(m.speed);b.writeFloat(m.jetHeat);}, b->new PilotStatusPayload(b.readBoolean(),b.readBoolean(),b.readInt(),b.readBoolean(),b.readBoolean(),b.readFloat(),b.readFloat()));
      NONE = new PilotStatusPayload(false, false, 0, false, false, 0f, 0f);
   }
}
