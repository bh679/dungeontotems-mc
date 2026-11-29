package games.brennan.dungeontotems;

import games.brennan.dungeontotems.registry.TotemRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Who Dungeon Totems save and curse: every player, and the mobs in {@code #dungeontotems:uses_totems}
 * (PlayerMob's player mobs). Any other mob holding a totem it picked up is left alone, as before.
 *
 * <p>A mob gets the same save and the same curses as a player. What only means something for a player
 * stays player-only: stats, advancements, chat, the curse HUD, and the Zombified pack and diet rules.</p>
 */
public final class TotemUsers {

    /** Test seam: extra mob types treated as tagged, for GameTests without PlayerMob. */
    private static final java.util.Set<EntityType<?>> FOR_TESTS = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private TotemUsers() {}

    /** GameTests only: treat {@code type} as a mob that uses totems. */
    public static void useForTests(EntityType<?> type) {
        FOR_TESTS.add(type);
    }

    /** A player, or a mob that uses totems, on the server. */
    public static boolean uses(Entity entity) {
        return entity instanceof ServerPlayer || isMob(entity);
    }

    /** A non-player that uses totems, on the server. */
    public static boolean isMob(Entity entity) {
        return entity instanceof LivingEntity && !(entity instanceof Player)
            && !entity.level().isClientSide()
            && (entity.getType().is(TotemRegistries.USES_TOTEMS) || FOR_TESTS.contains(entity.getType()));
    }
}
