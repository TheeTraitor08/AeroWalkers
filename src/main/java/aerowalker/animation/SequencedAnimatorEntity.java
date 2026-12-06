package aerowalker.animation;
import aerowalker.ControlsMod;
import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import java.util.*;

public final class SequencedAnimatorEntity extends BlockEntity implements BlockEntitySubLevelActor {
 public static final String DATA="AerowalkerSequence",LINKS="ArmLinks";
 private static final Set<SequencedAnimatorEntity> LIVE=Collections.newSetFromMap(new WeakHashMap<>());
 private final AnimationProgram.Player player=new AnimationProgram.Player();
 private long last=Long.MIN_VALUE;
 private int[] cached;
 public SequencedAnimatorEntity(BlockPos pos,BlockState state){super(ControlsMod.ANIMATOR_BE.get(),pos,state);}
 public int[] program(){if(cached==null){var p=getPersistentData().getIntArray(DATA);cached=AnimationProgram.readProgram(p);}return cached.clone();}
 public void setProgram(int[] p){if(!AnimationProgram.valid(p))return;cached=p.clone();getPersistentData().putIntArray(DATA,cached);player.reset();setChanged();}
 public UUID[] links(){return SequencedAnimatorItem.readLinks(getPersistentData().getCompound(LINKS));}
 public void links(UUID[] ids){getPersistentData().put(LINKS,SequencedAnimatorItem.writeLinks(ids));setChanged();}
 public void tick(){if(!(level instanceof ServerLevel l)||isRemoved())return;long now=l.getGameTime();if(last==now)return;last=now;LIVE.add(this);
  var ids=links();double[] actual=new double[4],rest=new double[4];for(int i=0;i<ids.length;i++)if(ids[i]!=null){actual[i]=ArmAnimations.actual(l,ids[i]);rest[i]=ArmAnimations.rest(l,ids[i]);}
  if(cached==null)program();player.tick(cached,l.hasNeighborSignal(worldPosition),actual,rest);
 }
 @Override public void sable$tick(ServerSubLevel sub){tick();}
 public static Double target(ServerLevel level,UUID id){SequencedAnimatorEntity winner=null;int channel=-1;long now=level.getGameTime();for(var e:LIVE){if(e==null||e.isRemoved()||e.level!=level||now-e.last>2||!e.player.active())continue;var ids=e.links();for(int i=0;i<ids.length;i++)if(id.equals(ids[i])&&e.player.controls(i)&&(winner==null||Long.compare(e.worldPosition.asLong(),winner.worldPosition.asLong())<0)){winner=e;channel=i;}}
  return winner==null?null:winner.player.angle(channel);
 }
}
