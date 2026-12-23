package games.brennan.dungeontotems.curse;

import games.brennan.dungeontotems.DungeonTotems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.EffectCures;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import javax.annotation.Nullable;

/**
 * A Zombified player has Hunger until they are cured. It is checked once a second rather than put on with the
 * curse, so it is there however Zombified arrived (a totem, a potion, a command, an old save), comes back after
 * a totem's save clears it or another Hunger ends, and goes however Zombified ends. Any other Hunger, the Totem of
 * Hunger's curse included, is left alone. Players only: mobs have no hunger bar.
 *
 * <p>Ours is told apart by its cures: milk leaves it, a totem clears it. A Totem of Hunger's curse is not cleared by
 * a totem ({@link Curses#curseOf}), and Hunger from food or a command is cured by milk.</p>
 */
@EventBusSubscriber(modid = DungeonTotems.MOD_ID)
public final class ZombieHunger {

    /** How often Zombified players are checked, in ticks. */
    public static final int CHECK_TICKS = 20;

    private static final int AMPLIFIER = 0;

    private ZombieHunger() {}

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive()) return;
        if (player.tickCount % CHECK_TICKS == 0) update(player);
    }

    /** Puts the hunger on a Zombified player who has none, and takes ours off anyone else. */
    static void update(ServerPlayer player) {
        MobEffectInstance current = player.getEffect(MobEffects.HUNGER);
        if (ZombieDiet.isZombie(player)) {
            if (current == null) player.addEffect(hunger());
        } else {
            lift(player);
        }
    }

    /** Takes off the hunger Zombified gave, and no other. */
    static void lift(LivingEntity player) {
        if (isOurs(player.getEffect(MobEffects.HUNGER))) player.removeEffect(MobEffects.HUNGER);
    }

    /** {@code hunger} is the one Zombified gives. */
    public static boolean isOurs(@Nullable MobEffectInstance hunger) {
        return hunger != null && hunger.isInfiniteDuration()
            && hunger.getCures().contains(EffectCures.PROTECTED_BY_TOTEM)
            && !hunger.getCures().contains(EffectCures.MILK);
    }

    private static MobEffectInstance hunger() {
        // Like a curse: an icon, no particles.
        MobEffectInstance hunger = new MobEffectInstance(MobEffects.HUNGER, MobEffectInstance.INFINITE_DURATION, AMPLIFIER, false, false, true);
        hunger.getCures().remove(EffectCures.MILK);
        return hunger;
    }
}
