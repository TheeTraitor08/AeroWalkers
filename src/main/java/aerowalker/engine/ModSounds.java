package aerowalker.engine;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = "aerowalker", bus = EventBusSubscriber.Bus.MOD)
public final class ModSounds {
    private static SoundEvent make(String name) {
        return SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("aerowalker", name));
    }

    public static final SoundEvent STEP = make("walker.step");
    public static final SoundEvent HEAVY_STEP = make("walker.heavy.step");
    public static final SoundEvent SPIKE_STEP = make("walker.spike.step");
    public static final SoundEvent LIFT = make("walker.lift");
    public static final SoundEvent SPIKE_LIFT = make("walker.spike.lift");

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.SOUND_EVENT, helper -> {
            for (SoundEvent s : new SoundEvent[]{STEP, HEAVY_STEP, SPIKE_STEP, LIFT, SPIKE_LIFT}) {
                helper.register(s.getLocation(), s);
            }
        });
    }

    private ModSounds() {}
}