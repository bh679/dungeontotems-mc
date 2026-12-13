package games.brennan.dungeontotems.api;

import games.brennan.dungeontotems.TotemUsers;
import games.brennan.dungeontotems.Curse;
import games.brennan.dungeontotems.DungeonTotems;
import games.brennan.dungeontotems.curse.CurseTimers;
import games.brennan.dungeontotems.curse.Curses;
import games.brennan.dungeontotems.curse.RuleCurses;
import games.brennan.dungeontotems.registry.TotemRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;

/**
 * What other mods may plug into Dungeon Totems.
 *
 * <p>Dungeon Train sets the {@link RescueTarget} so the Void Totem lands you back on the train, and the
 * {@link MobRescueTarget} for the mobs that use totems ({@code #dungeontotems:uses_totems}). A mob mod
 * reports what its mobs do that a curse's rule cares about: {@link #gave}, {@link #openedContainer},
 * {@link #ate}, and asks which a rule forbids ({@link #forbidsEating}, {@link #forbidsOpeningContainers},
 * {@link #forbidsHurting}) so its mobs can keep them. {@link #curseAsSaved} puts a curse on a player or
 * one of those mobs, as if a totem had just saved them. {@link #setPhantomShelter} says when someone is under
 * cover from Insomnia's phantoms, which wait overhead until they step out (Dungeon Train: inside a carriage).
 * Changing a signature here is a MAJOR version bump; adding one is MINOR.</p>
 */
public final class DungeonTotemsApi {

    /** Where a Void Totem should put a player, in the player's current dimension. */
    @FunctionalInterface
    public interface RescueTarget {
        Optional<Vec3> find(ServerPlayer player);
    }

    /** Where a Void Totem should put a mob that uses totems, in its current dimension. */
    @FunctionalInterface
    public interface MobRescueTarget {
        Optional<Vec3> find(LivingEntity mob);
    }

    private static volatile RescueTarget rescueTarget = player -> Optional.empty();
    private static volatile MobRescueTarget mobRescueTarget = mob -> Optional.empty();
    private static volatile Predicate<LivingEntity> phantomShelter = DungeonTotemsApi::defaultSheltered;
    private static final AtomicBoolean SHELTER_FAILURE_LOGGED = new AtomicBoolean();

    private DungeonTotemsApi() {}

    /** Replaces the rescue target. With none set, the Void Totem uses the player's last safe ground. */
    public static void setRescueTarget(RescueTarget target) {
        rescueTarget = Objects.requireNonNull(target, "target");
    }

    /** Replaces the mobs' rescue target. With none set, the Void Totem uses the mob's last safe ground. */
    public static void setMobRescueTarget(MobRescueTarget target) {
        mobRescueTarget = Objects.requireNonNull(target, "target");
    }

    public static Optional<Vec3> rescueTarget(ServerPlayer player) {
        try {
            return rescueTarget.find(player);
        } catch (RuntimeException e) {
            games.brennan.dungeontotems.DungeonTotems.LOGGER.error("Void Totem rescue target failed", e);
            return Optional.empty();
        }
    }

    /** A player's target, or a mob's from the {@link MobRescueTarget}. */
    public static Optional<Vec3> rescueTarget(LivingEntity entity) {
        if (entity instanceof ServerPlayer player) return rescueTarget(player);
        try {
            return mobRescueTarget.find(entity);
        } catch (RuntimeException e) {
            games.brennan.dungeontotems.DungeonTotems.LOGGER.error("Void Totem mob rescue target failed", e);
            return Optional.empty();
        }
    }

    /**
     * Replaces the test for "under cover from Insomnia's phantoms". Phantoms called by an Insomnia curse wait
     * overhead while it holds, and swoop once their quarry has been in the open for a moment. With none set,
     * {@link #defaultSheltered} is used; a replacement may call it for the cases it does not decide.
     */
    public static void setPhantomShelter(Predicate<LivingEntity> sheltered) {
        phantomShelter = Objects.requireNonNull(sheltered, "sheltered");
    }

    /** Whether {@code entity} is under cover from Insomnia's phantoms. A failing test answers false. */
    public static boolean shelteredFromPhantoms(LivingEntity entity) {
        try {
            return phantomShelter.test(entity);
        } catch (RuntimeException e) {
            if (SHELTER_FAILURE_LOGGED.compareAndSet(false, true)) {
                DungeonTotems.LOGGER.error("Phantom shelter test failed (logged once)", e);
            }
            return false;
        }
    }

    /** The default shelter: no sky above the eyes, in a dimension that has a sky. */
    public static boolean defaultSheltered(LivingEntity entity) {
        var level = entity.level();
        return level.dimensionType().hasSkyLight() && !level.canSeeSky(BlockPos.containing(entity.getEyePosition()));
    }

    /** {@code mob} gave someone a gift: a Lonely (Generous) curse's timer starts again. */
    public static void gave(LivingEntity mob) {
        if (TotemUsers.isMob(mob) && mob.hasEffect(TotemRegistries.LONELY)) CurseTimers.gift(mob);
    }

    /** {@code mob} opened a chest, barrel or ender chest: that breaks Restraint's rule. */
    public static void openedContainer(LivingEntity mob) {
        if (TotemUsers.isMob(mob)) RuleCurses.openedContainer(mob);
    }

    /**
     * Whether a rule {@code entity} is under forbids eating {@code food} (the Melon Diet), so a mob mod
     * can have its mob keep the rule rather than break it.
     */
    public static boolean forbidsEating(LivingEntity entity, ItemStack food) {
        return RuleCurses.forbidsEating(entity, food);
    }

    /** Whether a rule {@code entity} is under forbids opening chests, barrels and ender chests (Restraint). */
    public static boolean forbidsOpeningContainers(LivingEntity entity) {
        return RuleCurses.forbidsOpeningContainers(entity);
    }

    /** Whether a rule {@code entity} is under forbids hurting anything (the Vow of Peace). */
    public static boolean forbidsHurting(LivingEntity entity) {
        return RuleCurses.forbidsHurting(entity);
    }

    /**
     * Puts {@code curse} on {@code entity} for {@code ticks}, as a totem save leaves it: the curse's own
     * damage (a broken rule, a missed Rage or Lonely timer) stops at half a heart for that time
     * ({@code SavedCurseShield}). {@code curse} is the curse's key, as in advancements: {@code pacifism},
     * {@code melon_diet}, {@code rage}... The level is the curse's after-save level, or a higher one
     * already on the entity. Server side, players and mobs that use totems only.
     *
     * @return false, and nothing is applied, for an unknown key, a narrow totem (no curse), a
     *     non-positive {@code ticks}, the client side, or an entity that does not use totems
     */
    public static boolean curseAsSaved(LivingEntity entity, String curse, int ticks) {
        if (entity == null || entity.level().isClientSide() || !TotemUsers.uses(entity) || ticks <= 0) return false;
        Curse found = curseByKey(curse);
        if (found == null || found.effect() == null) {
            DungeonTotems.LOGGER.warn("curseAsSaved: no curse with key '{}'", curse);
            return false;
        }
        var current = entity.getEffect(found.effect());
        int amplifier = Math.max(found.afterSaveAmplifier(), current == null ? 0 : current.getAmplifier());
        Curses.markSaved(entity, found, Curses.apply(entity, found, amplifier, ticks));
        return true;
    }

    private static Curse curseByKey(String key) {
        if (key == null) return null;
        try {
            return Curse.valueOf(key.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * {@code mob} ate {@code food}: the Melon Diet's rule, and Zombified's golden-apple cure. Only for eating that does not go through {@code startUsingItem}:
     * that is already seen (its {@code LivingEntityUseItemEvent.Finish}).
     */
    public static void ate(LivingEntity mob, ItemStack food) {
        if (!TotemUsers.isMob(mob)) return;
        RuleCurses.ate(mob, food);
        games.brennan.dungeontotems.curse.DeadlineCurses.ate(mob, food);
    }
}
