package games.brennan.dungeontotems.morph;

import games.brennan.dungeontotems.registry.TotemRegistries;
import net.minecraft.world.entity.LivingEntity;

/**
 * The first 4 seconds after a totem saves you into a new form: whatever you hit then doesn't fight back,
 * nor later for that hit. The save lands in the middle of the blow that would have killed you, so Thorns
 * answers that same blow after {@link Morphs#setForm} has calmed everyone, and would restart the fight.
 */
public final class PopGrace {

    private static final int GRACE_TICKS = 80;

    private PopGrace() {}

    /** A totem just saved {@code entity} into a form. */
    public static void start(LivingEntity entity) {
        entity.setData(TotemRegistries.POP_GRACE_UNTIL, entity.level().getGameTime() + GRACE_TICKS);
    }

    /** Whether {@code attacker} still remembers a hit from {@code target} that wasn't made in the grace. */
    static boolean holdsGrudge(LivingEntity attacker, LivingEntity target) {
        if (attacker.getLastHurtByMob() != target) return false;
        if (!target.hasData(TotemRegistries.POP_GRACE_UNTIL)) return true;
        // The mob dates the hit by its own age, the grace by game time.
        int ticksSinceHit = attacker.tickCount - attacker.getLastHurtByMobTimestamp();
        long hitAt = attacker.level().getGameTime() - ticksSinceHit;
        return hitAt >= target.getData(TotemRegistries.POP_GRACE_UNTIL);
    }
}
