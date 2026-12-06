package aerowalker.engine.network;

import aerowalker.engine.client.AssemblyShowClient;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record AssemblyShowPayload(List<List<BlockPos>> parts) implements CustomPacketPayload {
   public static final CustomPacketPayload.Type<AssemblyShowPayload> TYPE = new CustomPacketPayload.Type(ResourceLocation.fromNamespaceAndPath("aerowalker", "assembly_show"));
   public static final StreamCodec<ByteBuf, AssemblyShowPayload> STREAM_CODEC;

   public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
      return TYPE;
   }

   public static void handle(AssemblyShowPayload msg, IPayloadContext ctx) {
      if (FMLEnvironment.dist.isClient()) {
         ctx.enqueueWork(() -> AssemblyShowClient.show(msg.parts()));
      }
   }

   static {
      STREAM_CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()).apply(ByteBufCodecs.list()), AssemblyShowPayload::parts, AssemblyShowPayload::new);
   }
}
