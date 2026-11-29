package games.brennan.dungeontotems.curse;

import games.brennan.dungeontotems.DungeonTotems;
import games.brennan.dungeontotems.TotemUsers;
import games.brennan.dungeontotems.voidtotem.VoidRescue;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * The per-tick curse work a player gets from {@code PlayerTickEvent}, for the mobs that use totems
 * ({@link TotemUsers}): held curses, Rage and Lonely's timers, a rule's doom, Breathless, Insomnia, the
 * Void Totem's safe ground and an undead form's sunburn. One cheap type check per entity tick; only tagged mobs go further.
 */
@EventBusSubscriber(modid = DungeonTotems.MOD_ID)
public final class MobCurseTicks {

    private MobCurseTicks() {}

    @SubscribeEvent
    public static void onTickStart(EntityTickEvent.Pre event) {
        if (TotemUsers.isMob(event.getEntity())) Breathless.tickStart((LivingEntity) event.getEntity());
    }

    @SubscribeEvent
    public static void onTickEnd(EntityTickEvent.Post event) {
        if (!TotemUsers.isMob(event.getEntity())) return;
        LivingEntity mob = (LivingEntity) event.getEntity();
        Breathless.tickEnd(mob);
        DeadlineCurses.tick(mob);
        if (!mob.isAlive()) return;
        HeldCurses.tick(mob);
        CurseTimers.tick(mob);
        InsomniaPhantoms.tick(mob);
        VoidRescue.track(mob);
        games.brennan.dungeontotems.morph.MorphEvents.undeadTick(mob);
    }
}
