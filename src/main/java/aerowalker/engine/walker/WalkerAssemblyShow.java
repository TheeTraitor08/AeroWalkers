package aerowalker.engine.walker;

import aerowalker.engine.WalkerAdvancements;
import aerowalker.engine.network.AssemblyShowPayload;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

@EventBusSubscriber(modid="aerowalker")
public final class WalkerAssemblyShow {
    public static final int TICKS=40, TIMEOUT=600;
    private record Key(ServerLevel level, BlockPos pos) {}
    private record Show(Key key, UUID player, long start, List<List<BlockPos>> parts, List<Vec3> centres, int[] lit) {}
    private static final Map<Key,Show> SHOWS=new HashMap<>();
    private WalkerAssemblyShow() {}
    public static int startOf(int i,int n){return n<=1?0:i*32/(n-1);}
    private static void clearClient(ServerPlayer player){if(player!=null)PacketDistributor.sendToPlayer(player,new AssemblyShowPayload(List.of()));}
    private static Set<Set<BlockPos>> shape(List<? extends Collection<BlockPos>> parts){Set<Set<BlockPos>> result=new HashSet<>();for(var part:parts)result.add(Set.copyOf(part));return result;}
    public static boolean pending(ServerLevel level,BlockPos pos){return SHOWS.containsKey(new Key(level,pos));}
    public static @Nullable Component begin(ServerLevel level,BlockPos core,@Nullable ServerPlayer player){
        if(player==null||player.level()!=level||!player.mayBuild()||!level.mayInteract(player,core))return Component.literal("Cannot assemble here.");
        Key key=new Key(level,core.immutable()); Show old=SHOWS.get(key);
        if(old!=null){
            if(!old.player.equals(player.getUUID()))return Component.literal("Another player is previewing this walker.");
            if(player.isShiftKeyDown()){SHOWS.remove(key);clearClient(player);return Component.literal("Assembly cancelled.");}
            if(level.getGameTime()-old.start<TICKS)return Component.literal("Preview is still appearing.");
            var fresh=BuiltLegAssembler.preview(level,core);
            if(fresh.problem()!=null||!shape(fresh.parts()).equals(shape(old.parts))){SHOWS.remove(key);clearClient(player);return Component.literal("Build changed. Preview it again before assembling.");}
            SHOWS.remove(key);clearClient(player);
            Component result=WalkerAssembler.assemble(level,core);WalkerAdvancements.assembled(player,result);
            if(result.getContents() instanceof TranslatableContents msg && "aerowalker.assembly.success".equals(msg.getKey()))return null;
            return result;
        }
        if(player.isShiftKeyDown())return null;
        var preview=BuiltLegAssembler.preview(level,core);if(preview.problem()!=null)return preview.problem();
        List<List<BlockPos>> parts=new ArrayList<>();List<Vec3> centres=new ArrayList<>();
        for(Set<BlockPos> part:preview.parts()){
            parts.add(List.copyOf(part));double x=0,y=0,z=0;for(BlockPos p:part){x+=p.getX()+.5;y+=p.getY()+.5;z+=p.getZ()+.5;}
            centres.add(part.isEmpty()?Vec3.atCenterOf(core):new Vec3(x/part.size(),y/part.size(),z/part.size()));
        }
        if(parts.stream().mapToLong(List::size).sum()>65536)return Component.literal("Build exceeds the assembly preview limit.");

        SHOWS.entrySet().removeIf(e->e.getValue().player.equals(player.getUUID()));
        SHOWS.put(key,new Show(key,player.getUUID(),level.getGameTime(),parts,centres,new int[]{0}));
        PacketDistributor.sendToPlayer(player,new AssemblyShowPayload(parts));
        return Component.literal("Previewing Assembly: RightClick-Confirm Shift+RightClick-Cancel");
    }
    @SubscribeEvent public static void onServerTick(ServerTickEvent.Post event){
        for(var it=SHOWS.values().iterator();it.hasNext();){
            Show show=it.next();ServerLevel level=show.key.level;
            if(level.getServer()!=event.getServer())continue;
            long t=level.getGameTime()-show.start;ServerPlayer player=level.getServer().getPlayerList().getPlayer(show.player);
            if(t>=TIMEOUT||player==null||player.level()!=level||!level.isLoaded(show.key.pos)||!(level.getBlockEntity(show.key.pos) instanceof aerowalker.engine.content.WalkerCoreBlockEntity c)||c.isAssembled()){
                it.remove();clearClient(player);continue;
            }
            int n=show.centres.size();while(show.lit[0]<n&&startOf(show.lit[0],n)<=t){Vec3 at=show.centres.get(show.lit[0]++);level.playSound((Player)null,at.x,at.y,at.z,SoundEvents.NETHERITE_BLOCK_PLACE,SoundSource.BLOCKS,1,.8f);}
        }
    }
    public static void clear(){SHOWS.clear();}
}
