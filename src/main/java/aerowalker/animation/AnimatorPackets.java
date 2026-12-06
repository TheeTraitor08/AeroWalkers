package aerowalker.animation;
import aerowalker.ControlsMod;
import aerowalker.legs.TuningPackets;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
public final class AnimatorPackets {
 public record Values(BlockPos pos,int mask,int[] program){
  static Values read(RegistryFriendlyByteBuf b){var pos=b.readBlockPos();int mask=b.readUnsignedByte();int[] p=new int[1+AnimationProgram.STEPS*AnimationProgram.WIDTH];for(int i=0;i<p.length;i++)p[i]=b.readVarInt();return new Values(pos,mask,p);}
  void write(RegistryFriendlyByteBuf b){b.writeBlockPos(pos);b.writeByte(mask);for(int i:program)b.writeVarInt(i);}
 }
 public record Open(Values values) implements CustomPacketPayload{
  public static final Type<Open> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(ControlsMod.ID,"open_animator45"));
  public static final StreamCodec<RegistryFriendlyByteBuf,Open> CODEC=StreamCodec.of((b,v)->v.values.write(b),b->new Open(Values.read(b)));
  public Type<Open> type(){return TYPE;}
 }
 public record Apply(Values values) implements CustomPacketPayload{
  public static final Type<Apply> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(ControlsMod.ID,"apply_animator45"));
  public static final StreamCodec<RegistryFriendlyByteBuf,Apply> CODEC=StreamCodec.of((b,v)->v.values.write(b),b->new Apply(Values.read(b)));
  public Type<Apply> type(){return TYPE;}
 }
 public static void open(ServerPlayer p,SequencedAnimatorEntity e){int mask=0;var ids=e.links();for(int i=0;i<4;i++)if(ids[i]!=null)mask|=1<<i;PacketDistributor.sendToPlayer(p,new Open(new Values(e.getBlockPos(),mask,e.program())));}
 public static void register(RegisterPayloadHandlersEvent e){var r=e.registrar("1");r.playToClient(Open.TYPE,Open.CODEC,(p,c)->c.enqueueWork(()->aerowalker.client.AnimatorScreen.open(p.values())));r.playToServer(Apply.TYPE,Apply.CODEC,AnimatorPackets::apply);}
 private static void apply(Apply p,IPayloadContext c){c.enqueueWork(()->{if(!(c.player() instanceof ServerPlayer sp))return;var v=p.values();if(!TuningPackets.allowed(sp,v.pos())||!AnimationProgram.valid(v.program()))return;if(sp.level().getBlockEntity(v.pos()) instanceof SequencedAnimatorEntity e)e.setProgram(v.program());});}
}
