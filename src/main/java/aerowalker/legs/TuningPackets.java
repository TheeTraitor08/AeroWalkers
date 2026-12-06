package aerowalker.legs;
import aerowalker.engine.content.*;
import aerowalker.ControlsMod;
import dev.ryanhcode.sable.Sable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class TuningPackets {
 public record Values(BlockPos pos,boolean joint,boolean physical,int stride,int lift,int cycle,int style,int min,int max,int rest,int[] curve,int armSpeed,aerowalker.animation.LegCurveProfile legCurves,ContactSuspension.Tuning suspension){
  public Values(BlockPos pos,boolean joint,boolean physical,int stride,int lift,int cycle,int style,int min,int max,int rest,int[] curve,int armSpeed,aerowalker.animation.LegCurveProfile legCurves){this(pos,joint,physical,stride,lift,cycle,style,min,max,rest,curve,armSpeed,legCurves,ContactSuspension.Tuning.defaults());}
  public Values(BlockPos pos,boolean joint,boolean physical,int stride,int lift,int cycle,int style,int min,int max,int rest,int[] curve,int armSpeed){this(pos,joint,physical,stride,lift,cycle,style,min,max,rest,curve,armSpeed,aerowalker.animation.LegCurveProfile.empty());}
  public Values(BlockPos pos,boolean joint,boolean physical,int stride,int lift,int cycle,int style,int min,int max,int rest,int[] curve){this(pos,joint,physical,stride,lift,cycle,style,min,max,rest,curve,100);}
  public Values(BlockPos pos,boolean joint,boolean physical,int stride,int lift,int cycle,int style,int min,int max,int rest){this(pos,joint,physical,stride,lift,cycle,style,min,max,rest,aerowalker.animation.AnimationProgram.defaultCurve());}
  static Values read(RegistryFriendlyByteBuf b){var pos=b.readBlockPos();boolean joint=b.readBoolean(),physical=b.readBoolean();int stride=b.readVarInt(),lift=b.readVarInt(),cycle=b.readVarInt(),style=b.readVarInt(),min=b.readVarInt(),max=b.readVarInt(),rest=b.readVarInt();int[] curve=new int[aerowalker.animation.AnimationProgram.NODES];for(int i=0;i<curve.length;i++)curve[i]=b.readVarInt();int arm=b.readVarInt(),mask=b.readVarInt(),observed=b.readVarInt();int[] data=new int[aerowalker.animation.LegCurveProfile.SIZE],defaults=data.clone();for(int i=0;i<data.length;i++)data[i]=b.readVarInt();for(int i=0;i<defaults.length;i++)defaults[i]=b.readVarInt();return new Values(pos,joint,physical,stride,lift,cycle,style,min,max,rest,curve,arm,new aerowalker.animation.LegCurveProfile(mask,data,defaults,observed),new ContactSuspension.Tuning(b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readBoolean()));}
  void write(RegistryFriendlyByteBuf b){b.writeBlockPos(pos);b.writeBoolean(joint);b.writeBoolean(physical);b.writeVarInt(stride);b.writeVarInt(lift);b.writeVarInt(cycle);b.writeVarInt(style);b.writeVarInt(min);b.writeVarInt(max);b.writeVarInt(rest);for(int i:curve)b.writeVarInt(i);b.writeVarInt(armSpeed);b.writeVarInt(legCurves.enabled());b.writeVarInt(legCurves.observed());for(int i:legCurves.values())b.writeVarInt(i);for(int i:legCurves.defaults())b.writeVarInt(i);b.writeVarInt(suspension.stiffness());b.writeVarInt(suspension.damping());b.writeVarInt(suspension.transfer());b.writeVarInt(suspension.landing());b.writeBoolean(suspension.contactDrive());}
  public boolean valid(){return suspension!=null&&suspension.valid()&&legCurves.valid()&&armSpeed>=25&&armSpeed<=400&&aerowalker.animation.AnimationProgram.validCurve(curve)&&stride>=50&&stride<=150&&lift>=50&&lift<=150&&cycle>=50&&cycle<=150&&style>=0&&style<GaitLaw.styles().length&&min>=-175&&max<=175&&min<=max&&rest>=-90&&rest<=90;}
 }
 public record Open(Values values) implements CustomPacketPayload {
  public static final Type<Open> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(ControlsMod.ID,"open_tuner"));
  public static final StreamCodec<RegistryFriendlyByteBuf,Open> CODEC=StreamCodec.of((b,v)->v.values.write(b),b->new Open(Values.read(b)));
  public Type<Open> type(){return TYPE;}
 }
 public record Apply(Values values) implements CustomPacketPayload {
  public static final Type<Apply> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(ControlsMod.ID,"apply_tuner"));
  public static final StreamCodec<RegistryFriendlyByteBuf,Apply> CODEC=StreamCodec.of((b,v)->v.values.write(b),b->new Apply(Values.read(b)));
  public Type<Apply> type(){return TYPE;}
 }
 public record ControlOpen(BlockPos pos,boolean redstone) implements CustomPacketPayload {
  public static final Type<ControlOpen> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(ControlsMod.ID,"open_control_tuner"));
  public static final StreamCodec<RegistryFriendlyByteBuf,ControlOpen> CODEC=StreamCodec.of((b,v)->{b.writeBlockPos(v.pos);b.writeBoolean(v.redstone);},b->new ControlOpen(b.readBlockPos(),b.readBoolean()));
  public Type<ControlOpen> type(){return TYPE;}
 }
 public record OpenLinks(BlockPos pos) implements CustomPacketPayload {
  public static final Type<OpenLinks> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(ControlsMod.ID,"open_pilot_links"));
  public static final StreamCodec<RegistryFriendlyByteBuf,OpenLinks> CODEC=StreamCodec.of((b,v)->b.writeBlockPos(v.pos),b->new OpenLinks(b.readBlockPos()));
  public Type<OpenLinks> type(){return TYPE;}
 }
 public static boolean target(BlockEntity be){return be instanceof WalkerCoreBlockEntity||be instanceof LegJointBlockEntity||be instanceof PilotControlsBlockEntity||MachineSettings.kind(be)!=0||be instanceof aerowalker.animation.SequencedAnimatorEntity;}
 private static void openLinks(OpenLinks request,IPayloadContext ctx){ctx.enqueueWork(()->{
  if(!(ctx.player() instanceof ServerPlayer p)||!allowed(p,request.pos()))return;
  if(p.level().getBlockEntity(request.pos()) instanceof PilotControlsBlockEntity pilot&&pilot.canPlayerUse(p))p.openMenu(pilot,b->b.writeBlockPos(request.pos()));
 });}
 public static void onUse(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event){
  if(!event.getItemStack().is(ControlsMod.LIMB_TUNER.get()))return;
  var be=event.getLevel().getBlockEntity(event.getPos());if(!target(be))return;
  event.setCanceled(true);event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
  if(event.getEntity() instanceof ServerPlayer p&&allowed(p,event.getPos()))open(p,be);
 }
 public static void register(RegisterPayloadHandlersEvent e){var reg=e.registrar("3");reg.playToClient(Open.TYPE,Open.CODEC,TuningPackets::client);reg.playToServer(Apply.TYPE,Apply.CODEC,TuningPackets::apply);reg.playToClient(ControlOpen.TYPE,ControlOpen.CODEC,(p,c)->c.enqueueWork(()->aerowalker.client.ControlTunerScreen.open(p.pos(),p.redstone())));reg.playToServer(OpenLinks.TYPE,OpenLinks.CODEC,TuningPackets::openLinks);}
 private static void client(Open p,IPayloadContext ctx){ctx.enqueueWork(()->aerowalker.client.LimbTunerScreen.open(p.values()));}
 public static boolean allowed(ServerPlayer p,BlockPos pos){return p.isHolding(ControlsMod.LIMB_TUNER.get())&&p.mayBuild()&&p.level().hasChunkAt(pos)&&p.level().mayInteract(p,pos)&&Sable.HELPER.distanceSquaredWithSubLevels(p.level(),p.position(),Vec3.atCenterOf(pos))<=100;}
 public static void open(ServerPlayer p,BlockEntity be){
  if(be instanceof aerowalker.animation.SequencedAnimatorEntity animator){aerowalker.animation.AnimatorPackets.open(p,animator);return;}
  if(MachineSettings.kind(be)!=0){MachineSettings.open(p,be);return;}
  if(be instanceof PilotControlsBlockEntity){PacketDistributor.sendToPlayer(p,new ControlOpen(be.getBlockPos(),be instanceof aerowalker.ControllerEntity));return;}
  Values v;if(be instanceof WalkerCoreBlockEntity c){var g=LegSettings.get(c);v=new Values(be.getBlockPos(),false,g.physical(),(int)Math.round(g.stride()*100),(int)Math.round(g.lift()*100),(int)Math.round(g.cycle()*100),GaitLaw.styleIndex(g.style()),-175,175,LegSettings.directionIndex(c),aerowalker.animation.AnimationProgram.defaultCurve(),LegSettings.armSpeed(c),aerowalker.animation.LegCurveProfile.empty(),LegSettings.suspension(c));}
  else if(be instanceof LegJointBlockEntity joint){var l=LegSettings.limits(joint);v=new Values(be.getBlockPos(),true,false,(int)Math.round(LegSettings.jointSpeed(joint)*100),(int)Math.round(LegSettings.jointResponse(joint)*100),100,joint.limbMode()==LimbMode.ARM?1:0,(int)Math.round(Math.toDegrees(l.min())),(int)Math.round(Math.toDegrees(l.max())),joint.restOffset(),aerowalker.animation.ArmAnimations.curve(joint),100,aerowalker.animation.LegAnimations.profile(joint));}
  else return;PacketDistributor.sendToPlayer(p,new Open(v));
 }
 private static void apply(Apply p,IPayloadContext ctx){ctx.enqueueWork(()->{
  if(!(ctx.player() instanceof ServerPlayer sp))return;var v=p.values();if(!v.valid()||!allowed(sp,v.pos()))return;var be=sp.level().getBlockEntity(v.pos());
  if(!v.joint()&&be instanceof WalkerCoreBlockEntity c){if(v.rest()<0||v.rest()>4)return;String style=GaitLaw.style(v.style());LegSettings.save(c,new LegSettings.Gait(false,v.stride()/100d,v.lift()/100d,v.cycle()/100d,style));LegSettings.direction(c,v.rest());LegSettings.armSpeed(c,v.armSpeed());LegSettings.suspension(c,v.suspension());}
  else if(v.joint()&&be instanceof LegJointBlockEntity joint&&!OffsetterSettings.isOffsetter(joint)&&!(joint.getBlockState().getBlock() instanceof DynamicFootBlock)){if(v.style()>1||(v.cycle()!=50&&v.cycle()!=100))return;joint.setLimbMode(v.style()==1?LimbMode.ARM:LimbMode.LEG);joint.setStill(false);aerowalker.animation.ArmAnimations.save(joint,v.curve());aerowalker.animation.LegAnimations.save(joint,v.legCurves());LegSettings.saveLimits(joint,v.min(),v.max());LegSettings.saveMotor(joint,v.stride()/100d,v.lift()/100d);int rest=Math.max(v.min(),Math.min(v.max(),v.rest()));int previous=joint.restOffset();joint.setRestOffset(rest);aerowalker.engine.walker.BuiltLegAssembler.markEdited();if(previous!=joint.restOffset())StandaloneLimb.tryAssemble(sp,joint,false);}
  else return;sp.displayClientMessage(Component.literal("Limb settings saved"),true);
 });}
}
