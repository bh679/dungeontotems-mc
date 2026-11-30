package games.brennan.dungeontotems.curse;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Villagers are scared of a Zombified player as of a zombie: within {@link #SCARE_DISTANCE} blocks they
 * panic, run, call for an iron golem and hide at the bell, through vanilla's own villager brain
 * ({@code mixin/VillagerHostilesSensorMixin} makes {@code VillagerHostilesSensor} count you as a hostile).
 * Creative and spectator players don't scare them, as the pack lock skips them ({@link ZombiePack#isLocked}).
 */
public final class ZombieFear {

    /** Vanilla's distance for a zombie in {@code VillagerHostilesSensor}. */
    public static final float SCARE_DISTANCE = 8.0F;

    private ZombieFear() {}

    /** {@code target} is a Zombified player villagers run from, wherever they are. */
    public static boolean isScary(LivingEntity target) {
        return target instanceof Player player && ZombiePack.isLocked(player);
    }

    /** {@code target} is a Zombified player close enough to {@code villager} to scare it. */
    public static boolean scares(LivingEntity villager, LivingEntity target) {
        return isScary(target) && target.distanceToSqr(villager) <= SCARE_DISTANCE * SCARE_DISTANCE;
    }
}
