package aerowalker.power;
import aerowalker.ControlsMod;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import java.util.*;

public final class PowerNodeEntity extends BlockEntity implements BlockEntitySubLevelActor, com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation {
 public static final int RATE=256, GEN_RATE=40, MAX_FUEL=128000, WIRE_RANGE=12;
 private static final Set<PowerNodeEntity> LIVE=Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
 private long last=Long.MIN_VALUE, networkTick=Long.MIN_VALUE;
 private static final String QUEUE="FuelStack", ACTIVE="ActiveFuel", BYPRODUCT="FuelByproducts";
 private int lastSyncedEnergy=-1,lastSyncedBurn=-1;
 private ItemStack storedStack(String key){return level==null?ItemStack.EMPTY:ItemStack.parseOptional(level.registryAccess(),getPersistentData().getCompound(key));}
 private void storeStack(String key,ItemStack stack){if(stack.isEmpty())getPersistentData().remove(key);else getPersistentData().put(key,stack.saveOptional(level.registryAccess()));setChanged();}
 public ItemStack queuedFuel(){return storedStack(QUEUE);}
 public ItemStack byproducts(){return storedStack(BYPRODUCT);}
 public int insertFuel(ItemStack offered,int requested){
  if(level==null||level.isClientSide||kind()!=PowerNodeBlock.Kind.GENERATOR||fuelTicks(offered)<=0)return 0;
  ItemStack queued=queuedFuel();int n=BurnerFuelLaw.insertCount(offered.getCount(),requested,queued.getCount(),offered.getMaxStackSize(),queued.isEmpty()||ItemStack.isSameItemSameComponents(queued,offered));
  if(n<=0)return 0;
  if(queued.isEmpty())queued=offered.copyWithCount(n);else queued.grow(n);
  storeStack(QUEUE,queued);sync();return n;
 }
 public ItemStack takeStored(boolean fuel){String key=fuel?QUEUE:BYPRODUCT;ItemStack result=storedStack(key);if(!result.isEmpty()){storeStack(key,ItemStack.EMPTY);sync();}return result;}
 private boolean ignite(){
  ItemStack queue=queuedFuel();int n=fuelTicks(queue);if(n<=0)return false;
  ItemStack unit=queue.copyWithCount(1),remainder=fuelRemainder(unit),output=byproducts();
  if(!remainder.isEmpty()&&!BurnerFuelLaw.canStoreRemainder(output.getCount(),remainder.getCount(),remainder.getMaxStackSize(),output.isEmpty()||ItemStack.isSameItemSameComponents(output,remainder)))return false;
  if(!remainder.isEmpty()){if(output.isEmpty())output=remainder.copy();else output.grow(remainder.getCount());storeStack(BYPRODUCT,output);}
  queue.shrink(1);storeStack(QUEUE,queue);storeStack(ACTIVE,unit);burnTicks(n);getPersistentData().putInt("BurnTotal",n);sync();return true;
 }
 private static String duration(long ticks){long seconds=(Math.max(0,ticks)+19)/20;return (seconds>=3600?(seconds/3600)+"h ":"")+(seconds/60%60)+"m "+(seconds%60)+"s";}
 @Override public boolean addToGoggleTooltip(List<net.minecraft.network.chat.Component> tip,boolean sneak){
  if(kind()!=PowerNodeBlock.Kind.GENERATOR)return false;
  var fuel=storedStack(ACTIVE);var queue=queuedFuel();var output=byproducts();int ticks=burnTicks();boolean full=energy()+GEN_RATE>capacity();
  String active=ticks==0?"None":fuel.isEmpty()?"Unknown fuel":fuel.getHoverName().getString();
  boolean blocked=false;if(!queue.isEmpty()){var r=fuelRemainder(queue.copyWithCount(1));blocked=!r.isEmpty()&&!BurnerFuelLaw.canStoreRemainder(output.getCount(),r.getCount(),r.getMaxStackSize(),output.isEmpty()||ItemStack.isSameItemSameComponents(output,r));}
  tip.add(net.minecraft.network.chat.Component.literal("FE Burner").withStyle(net.minecraft.ChatFormatting.GOLD));
  tip.add(net.minecraft.network.chat.Component.literal("Status: "+(ticks>0?(full?"Burning - buffer full":"Burning"):blocked?"Collect byproducts":queue.isEmpty()?"Idle":"Ready")));
  tip.add(net.minecraft.network.chat.Component.literal("Fuel: "+active));
  tip.add(net.minecraft.network.chat.Component.literal("Queued: "+(queue.isEmpty()?"None":queue.getCount()+" x "+queue.getHoverName().getString())));
  tip.add(net.minecraft.network.chat.Component.literal("Current burn: "+duration(ticks)));
  tip.add(net.minecraft.network.chat.Component.literal("Total fuel runtime: "+duration((long)ticks+(long)fuelTicks(queue)*queue.getCount())));
  tip.add(net.minecraft.network.chat.Component.literal("Byproducts: "+(output.isEmpty()?"None":output.getCount()+" x "+output.getHoverName().getString())));
  tip.add(net.minecraft.network.chat.Component.literal("Energy: "+energy()+" / "+capacity()+" FE").withStyle(net.minecraft.ChatFormatting.AQUA));
  tip.add(net.minecraft.network.chat.Component.literal("Output: "+(ticks>0?Math.min(GEN_RATE,capacity()-energy()):0)+" FE/t"));return true;
 }
 public boolean canUse(net.minecraft.world.entity.player.Player p){return level!=null&&!isRemoved()&&p.level()==level&&level.getBlockEntity(worldPosition)==this&&Sable.HELPER.distanceSquaredWithSubLevels(level,p.position(),Vec3.atCenterOf(worldPosition))<=64;}
 @Override public void onLoad(){super.onLoad();if(level!=null)LIVE.add(this);}

 private static final String ID="WireId", LINK="WireTarget", ENERGY="Energy", FUEL="BurnTicks";
 public PowerNodeEntity(BlockPos p,BlockState s){super(ControlsMod.POWER_BE.get(),p,s);}
 public PowerNodeBlock.Kind kind(){return ((PowerNodeBlock)getBlockState().getBlock()).kind;}
 public int capacity(){return switch(kind()){case GENERATOR,TRANSFORMER->32000;case CONNECTOR->RATE;};}
 public int energy(){return Math.max(0,Math.min(capacity(),getPersistentData().getInt(ENERGY)));}
 public int burnTicks(){return Math.max(0,Math.min(MAX_FUEL,getPersistentData().getInt(FUEL)));}
 private void energy(int value){getPersistentData().putInt(ENERGY,Math.max(0,Math.min(capacity(),value)));setChanged();}
 private void burnTicks(int n){getPersistentData().putInt(FUEL,Math.max(0,Math.min(MAX_FUEL,n)));setChanged();}
 public UUID id(){return getPersistentData().hasUUID(ID)?getPersistentData().getUUID(ID):null;}
 public Set<UUID> links(){Set<UUID> ids=new LinkedHashSet<>();var data=getPersistentData();if(data.hasUUID(LINK))ids.add(data.getUUID(LINK));for(var item:data.getList("WireLinks",10))if(item instanceof CompoundTag n&&n.hasUUID("Id"))ids.add(n.getUUID("Id"));return ids;}
 public UUID ensureId(){LIVE.add(this);UUID id=id();if(id==null){id=UUID.randomUUID();getPersistentData().putUUID(ID,id);sync();}return id;}
 private void saveLinks(Set<UUID> ids){ListTag list=new ListTag();for(UUID id:ids){CompoundTag n=new CompoundTag();n.putUUID("Id",id);list.add(n);}getPersistentData().remove(LINK);getPersistentData().put("WireLinks",list);sync();}
 public void link(UUID target){if(target==null)return;var ids=links();if(ids.add(target))saveLinks(ids);}
 public void unlinkAll(){UUID mine=id();saveLinks(Set.of());if(mine==null)return;synchronized(LIVE){for(var other:new ArrayList<>(LIVE))if(other!=null&&other.level==level&&other!=this){var ids=other.links();if(ids.remove(mine))other.saveLinks(ids);}}}
 private void sync(){setChanged();if(level!=null&&!level.isClientSide)level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),3);}
 @Override public CompoundTag getUpdateTag(HolderLookup.Provider p){return saveWithoutMetadata(p);}
 @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
 public void registerVisible(){LIVE.add(this);}
 public static PowerNodeEntity find(Level l,UUID id){if(id==null)return null;synchronized(LIVE){for(var e:LIVE){if(e!=null&&!e.isRemoved()&&e.level==l&&id.equals(e.id())&&l.getBlockEntity(e.worldPosition)==e&&e.kind()==PowerNodeBlock.Kind.CONNECTOR)return e;}}return null;}
 private static ItemStack fuelRemainder(ItemStack s){var remainder=s.getCraftingRemainingItem();if(!remainder.isEmpty())return remainder;var item=s.getItem().getCraftingRemainingItem();return item==null?ItemStack.EMPTY:new ItemStack(item);}
 public static int fuelTicks(ItemStack s){return s.isEmpty()?0:Math.min(MAX_FUEL,Math.max(0,dev.simulated_team.simulated.service.SimItemService.INSTANCE.getBurnTime(s)));}
 public IEnergyStorage storage(Direction face){if(kind()==PowerNodeBlock.Kind.CONNECTOR)return null;boolean bridge=kind()==PowerNodeBlock.Kind.TRANSFORMER;return new IEnergyStorage(){
  public int receiveEnergy(int max,boolean simulate){int n=bridge?Math.max(0,Math.min(Math.min(RATE,max),capacity()-energy())):0;if(!simulate&&n>0)energy(energy()+n);return n;}
  public int extractEnergy(int max,boolean simulate){if(!canExtract())return 0;int n=Math.max(0,Math.min(Math.min(RATE,max),energy()));if(!simulate&&n>0)energy(energy()-n);return n;}
  public int getEnergyStored(){return energy();}public int getMaxEnergyStored(){return capacity();}public boolean canReceive(){return bridge;}public boolean canExtract(){return bridge||face==Direction.UP||face==null;}
 };}
 public Direction facing(){return getBlockState().getValue(PowerNodeBlock.FACING);}
 public Vec3 terminal(){return Vec3.atCenterOf(worldPosition).add(Vec3.atLowerCornerOf(facing().getNormal()).scale(-.125));}
 public Vec3 worldTerminal(){var p=terminal();var sub=Sable.HELPER.getContaining(level,worldPosition);return sub==null?p:sub.logicalPose().transformPosition(p);}
 public IEnergyStorage mountedStorage(){if(level==null)return null;var pos=worldPosition.relative(facing().getOpposite());if(!level.hasChunkAt(pos)||level.getBlockEntity(pos) instanceof PowerNodeEntity other&&other.kind()==PowerNodeBlock.Kind.CONNECTOR)return null;var host=level.getBlockEntity(pos);if(host instanceof PowerNodeEntity n)return n.storage(facing());if(host instanceof aerowalker.engine.content.WalkerCoreBlockEntity core)return aerowalker.ElectricDrive.storage(core,facing());return level.getCapability(Capabilities.EnergyStorage.BLOCK,pos,facing());}
 private BlockPos hostPos(){return worldPosition.relative(facing().getOpposite());}
 private boolean isBridgeHost(){return level.getBlockEntity(hostPos()) instanceof PowerNodeEntity n&&n.kind()==PowerNodeBlock.Kind.TRANSFORMER;}
 private record Edge(UUID a,UUID b){static Edge of(PowerNodeEntity a,PowerNodeEntity b){return a.id().compareTo(b.id())<0?new Edge(a.id(),b.id()):new Edge(b.id(),a.id());}}
 private record Port(PowerNodeEntity node,IEnergyStorage storage,BlockPos host){}
 private void transferNetwork(long now){
  if(networkTick==now)return;Map<UUID,PowerNodeEntity> nodes=new HashMap<>();
  synchronized(LIVE){for(var n:new ArrayList<>(LIVE))if(n!=null&&!n.isRemoved()&&n.level==level&&n.kind()==PowerNodeBlock.Kind.CONNECTOR&&level.getBlockEntity(n.worldPosition)==n){n.ensureId();nodes.put(n.id(),n);}}
  nodes.put(ensureId(),this);Map<PowerNodeEntity,Set<PowerNodeEntity>> graph=new HashMap<>();for(var n:nodes.values())graph.put(n,new LinkedHashSet<>());
  for(var n:nodes.values())for(UUID id:n.links()){var other=nodes.get(id);if(other!=null&&other!=n&&n.worldTerminal().distanceToSqr(other.worldTerminal())<=WIRE_RANGE*WIRE_RANGE){graph.get(n).add(other);graph.get(other).add(n);if(!other.links().contains(n.id()))other.link(n.id());}}
  Map<BlockPos,PowerNodeEntity> bridge=new HashMap<>();for(var n:nodes.values())if(n.isBridgeHost()){var previous=bridge.putIfAbsent(n.hostPos(),n);if(previous!=null){graph.get(n).add(previous);graph.get(previous).add(n);}}
  Set<PowerNodeEntity> component=new LinkedHashSet<>();ArrayDeque<PowerNodeEntity> todo=new ArrayDeque<>();todo.add(this);component.add(this);while(!todo.isEmpty()){var n=todo.remove();for(var other:graph.get(n))if(component.add(other))todo.add(other);}
  List<Port> ports=new ArrayList<>();for(var n:component){n.networkTick=now;var storage=n.mountedStorage();if(storage!=null)ports.add(new Port(n,storage,n.hostPos()));}

  Map<Edge,Integer> remaining=new HashMap<>();Map<BlockPos,Integer> extracted=new HashMap<>(),received=new HashMap<>();
  List<PowerNodeEntity> order=new ArrayList<>(component);order.sort(Comparator.comparing(PowerNodeEntity::id));if(!order.isEmpty())Collections.rotate(order,(int)Math.floorMod(now,order.size()));
  ports.sort(Comparator.comparing((Port p)->p.node.id()));if(!ports.isEmpty())Collections.rotate(ports,(int)Math.floorMod(now,ports.size()));
  for(var n:order){var p=ports.stream().filter(x->x.node==n&&x.storage.canExtract()).findFirst().orElse(null);int budget=RATE;
   for(int pass=0;pass<2&&budget>0;pass++)for(var sink:ports){if(budget<=0)break;if(!sink.storage.canReceive()||sink.node==n||n.hostPos().equals(sink.host)||sink.storage.canExtract()!=(pass==1))continue;

    int balanceLimit=RATE;
    if(pass==1&&p!=null&&p.storage.canReceive()&&n.energy()==0){long a=p.storage.getMaxEnergyStored(),b=sink.storage.getMaxEnergyStored();if(a<=0||b<=0)continue;long difference=(long)p.storage.getEnergyStored()*b-(long)sink.storage.getEnergyStored()*a;balanceLimit=(int)Math.max(0,Math.min(RATE,difference/(a+b)));}
    int demand=Math.min(balanceLimit,Math.min(budget,RATE-received.getOrDefault(sink.host,0)));if(demand<=0)continue;demand=Math.max(0,Math.min(demand,sink.storage.receiveEnergy(demand,true)));if(demand<=0)continue;
    Map<PowerNodeEntity,PowerNodeEntity> prev=new HashMap<>();ArrayDeque<PowerNodeEntity> q=new ArrayDeque<>();q.add(n);prev.put(n,n);
    while(!q.isEmpty()&&!prev.containsKey(sink.node)){var at=q.remove();for(var next:graph.get(at))if(!prev.containsKey(next)&&remaining.getOrDefault(Edge.of(at,next),RATE)>0){prev.put(next,at);q.add(next);}}
    if(!prev.containsKey(sink.node))continue;List<Edge> path=new ArrayList<>();for(var at=sink.node;at!=n;){var before=prev.get(at);var edge=Edge.of(at,before);path.add(edge);demand=Math.min(demand,remaining.getOrDefault(edge,RATE));at=before;}
    int available=n.energy();if(available<demand&&p!=null){int limit=Math.min(demand-available,RATE-extracted.getOrDefault(p.host,0));if(limit>0){int got=Math.max(0,Math.min(limit,p.storage.extractEnergy(limit,false)));available+=got;extracted.merge(p.host,got,Integer::sum);}}
    int offer=Math.min(demand,available);if(offer<=0)continue;int sent=Math.max(0,Math.min(offer,sink.storage.receiveEnergy(offer,false)));n.energy(available-sent);budget-=sent;received.merge(sink.host,sent,Integer::sum);for(var edge:path)remaining.put(edge,remaining.getOrDefault(edge,RATE)-sent);
   }
  }
 }
 public void tick(){if(level==null||isRemoved())return;LIVE.add(this);if(level.isClientSide)return;long now=level.getGameTime();if(last==now)return;last=now;
  if(kind()==PowerNodeBlock.Kind.GENERATOR){
   if(burnTicks()==0)ignite();
   boolean burn=burnTicks()>0;
   if(burn){energy(energy()+GEN_RATE);burnTicks(burnTicks()-1);if(burnTicks()==0){storeStack(ACTIVE,ItemStack.EMPTY);sync();}}
   boolean lit=burnTicks()>0||(!queuedFuel().isEmpty()&&fuelTicks(queuedFuel())>0);
   var s=getBlockState();if(s.getValue(PowerNodeBlock.LIT)!=lit)level.setBlock(worldPosition,s.setValue(PowerNodeBlock.LIT,lit),3);
   if(now%20==0&&(lastSyncedEnergy!=energy()||lastSyncedBurn!=burnTicks())){lastSyncedEnergy=energy();lastSyncedBurn=burnTicks();sync();}
  }
  else if(kind()==PowerNodeBlock.Kind.CONNECTOR){ensureId();transferNetwork(now);}
 }
 @Override public void sable$tick(ServerSubLevel sub){tick();}
}
