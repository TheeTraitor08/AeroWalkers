package aerowalker.mixin;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.system.ticket.PhysicsChunkTicketManager;
import aerowalker.linkage.ConvoyLoading;
import java.util.Collection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
@Mixin(value=PhysicsChunkTicketManager.class,remap=false)
public abstract class ConvoyChunkMixin {
 @Redirect(method="update",at=@At(value="INVOKE",target="Ldev/ryanhcode/sable/api/sublevel/ServerSubLevelContainer;collectForceLoadedSubLevels()Ljava/util/Collection;"))
 private Collection<ServerSubLevel> aw$keepConvoyLoaded(ServerSubLevelContainer container){return ConvoyLoading.loaded(container);}
}
