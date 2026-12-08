package aerowalker.legs;
import aerowalker.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class MachineSettings {
 public static final String KEY="AerowalkerMachine38";
 public static final int GYRO=1, REDSTONE=2, WINCH=3, OFFSETTER=4, FOOT=5;
 public static final String[] ACTIONS={"Disabled","Forward","Reverse","Turn left","Turn right","Flight height","Jump","Gallop","Crab walk","Raise hull","Lower hull","Crab walk left","Crab walk right"};
 public static int kind(BlockEntity be){if(be instanceof aerowalker.engine.content.LegJointBlockEntity&&be.getBlockState().getBlock() instanceof DynamicFootBlock)return FOOT;if(OffsetterSettings.isOffsetter(be))return OFFSETTER;if(be instanceof StabilizerEntity)return GYRO;if(be instanceof ControllerEntity)return REDSTONE;if(be instanceof aerowalker.linkage.ChainWinchBlock.Winch)return WINCH;return 0;}
 public static int[] defaults(int kind){return switch(kind){case GYRO->new int[]{100,100,100};case REDSTONE->new int[]{1,2,3,4,5,6,15,15,15,15,15,15};case WINCH->new int[]{0,100,50,600};case OFFSETTER->new int[]{0,0,0};case FOOT->new int[]{0};default->new int[0];};}
 public static int[] values(BlockEntity be){int k=kind(be);var d=defaults(k);if(be==null)return d;var t=be.getPersistentData().getCompound(KEY);for(int i=0;i<d.length;i++){String key="v"+i;if(t.contains(key))d[i]=t.getInt(key);}if(k==OFFSETTER)for(int i=0;i<d.length;i++)d[i]=OffsetRotation.clamp(d[i]);if(k==REDSTONE&&!t.getBoolean("crabAxes"))for(int i=0;i<6;i++)if(d[i]==11)d[i]=0;return valid(k,d)?d:defaults(k);}
 public static boolean valid(int k,int[] v){if(v.length!=defaults(k).length||k==0)return false;if(k==FOOT)return v[0]==0||v[0]==1;if(k==OFFSETTER){for(int n:v)if(n< -OffsetRotation.LIMIT||n>OffsetRotation.LIMIT)return false;}else if(k==GYRO){for(int n:v)if(n<25||n>200)return false;}else if(k==REDSTONE){for(int i=0;i<6;i++)if(v[i]<0||v[i]>=ACTIONS.length||v[i+6]<1||v[i+6]>15)return false;}else if(k==WINCH){if(v[0]<0||v[0]>1||v[1]<0||v[1]>200||v[2]<50||v[3]>600||v[2]>v[3])return false;}return true;}
 public static void save(BlockEntity be,int[] v){if(!valid(kind(be),v))return;var tag=new CompoundTag();for(int i=0;i<v.length;i++)tag.putInt("v"+i,v[i]);if(kind(be)==REDSTONE)tag.putBoolean("crabAxes",true);be.getPersistentData().put(KEY,tag);be.setChanged();if(be.getLevel()!=null)be.getLevel().sendBlockUpdated(be.getBlockPos(),be.getBlockState(),be.getBlockState(),3);if(be instanceof StabilizerEntity e&&e.hasNetwork()){var network=e.getOrCreateNetwork();network.updateStressFor(e,e.calculateStressApplied());network.updateStress();}}
 public record Values(BlockPos pos,int kind,int[] data){
  static Values read(RegistryFriendlyByteBuf b){BlockPos p=b.readBlockPos();int k=b.readVarInt(),n=b.readVarInt();if(n<0||n>12)throw new IllegalArgumentException("Invalid settings count");int[] a=new int[n];for(int i=0;i<n;i++)a[i]=b.readVarInt();return new Values(p,k,a);}
  void write(RegistryFriendlyByteBuf b){b.writeBlockPos(pos);b.writeVarInt(kind);b.writeVarInt(data.length);for(int i:data)b.writeVarInt(i);}
 }
 public record Open(Values values) implements CustomPacketPayload {
  public static final Type<Open> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(ControlsMod.ID,"open_machine_tuner"));
  public static final StreamCodec<RegistryFriendlyByteBuf,Open> CODEC=StreamCodec.of((b,v)->v.values.write(b),b->new Open(Values.read(b)));
  public Type<Open> type(){return TYPE;}
 }
 public record Apply(Values values) implements CustomPacketPayload {
  public static final Type<Apply> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(ControlsMod.ID,"apply_machine_tuner"));
  public static final StreamCodec<RegistryFriendlyByteBuf,Apply> CODEC=StreamCodec.of((b,v)->v.values.write(b),b->new Apply(Values.read(b)));
  public Type<Apply> type(){return TYPE;}
 }
 public static void open(ServerPlayer player,BlockEntity be){PacketDistributor.sendToPlayer(player,new Open(new Values(be.getBlockPos(),kind(be),values(be))));}
 public static void register(RegisterPayloadHandlersEvent event){var r=event.registrar("1");r.playToClient(Open.TYPE,Open.CODEC,(p,c)->c.enqueueWork(()->aerowalker.client.MachineTunerScreen.open(p.values())));r.playToServer(Apply.TYPE,Apply.CODEC,MachineSettings::apply);}
 private static void apply(Apply p,IPayloadContext c){c.enqueueWork(()->{if(!(c.player() instanceof ServerPlayer sp))return;var v=p.values();if(!TuningPackets.allowed(sp,v.pos())||!valid(v.kind(),v.data()))return;var be=sp.level().getBlockEntity(v.pos());if(kind(be)!=v.kind())return;if(v.kind()==OFFSETTER&&be instanceof aerowalker.engine.content.LegJointBlockEntity offset){
 if(offset.child()!=null){var rotation=OffsetRotation.of(v.data()[0],v.data()[1],v.data()[2]);
  var parent=dev.ryanhcode.sable.Sable.HELPER.getContaining(sp.level(),offset.getBlockPos());
  boolean managed=parent!=null&&PhysicalLegs.isManaged(sp.level(),parent);
  if(!OffsetterSettings.retargetLive(offset,rotation)&&(managed||!StandaloneLimb.retargetOffset(offset,rotation))){sp.displayClientMessage(net.minecraft.network.chat.Component.literal("Offsetter child is not loaded or is returning to its original position."),true);return;}
 }
 }save(be,v.data());if(v.kind()==OFFSETTER&&be instanceof aerowalker.engine.content.LegJointBlockEntity joint){joint.sendData();if(joint.child()==null){var parent=dev.ryanhcode.sable.Sable.HELPER.getContaining(sp.level(),joint.getBlockPos());if(parent!=null&&PhysicalLegs.isManaged(sp.level(),parent))aerowalker.engine.walker.BuiltLegAssembler.markEdited();}}});}
}
