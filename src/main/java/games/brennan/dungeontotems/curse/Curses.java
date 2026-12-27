package games.brennan.dungeontotems.curse;

import games.brennan.dungeontotems.Curse;
import games.brennan.dungeontotems.morph.MorphForm;
import games.brennan.dungeontotems.morph.Morphs;
import games.brennan.dungeontotems.morph.PopGrace;
import games.brennan.dungeontotems.registry.TotemRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.common.EffectCures;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;

/**
 * Putting a curse on a player, or on a mob that uses totems ({@code TotemUsers}). A curse instance never carries the totem cure, so a later pop (which
 * clears effects a totem cures, like vanilla) leaves it alone. That missing cure is also how a curse is
 * told apart from, say, a Weakness potion. A curse put on by holding a totem lasts forever and
 * {@link HeldCurses} takes it off again; every other curse has a timer.
 */
public final class Curses {

    private Curses() {}

    /**
     * A stack of {@code count} totems of {@code curse} just saved you: its after-save curse for its full
     * time, at the after-save level that stack gives or any higher level already on you, and protection
     * from dying of it for that time. A curse with no after-save time (Breathlessness) ends with the save. A curse with no timer (Zombified) can't kill you and is never saved,
     * so it doesn't follow you through death.
     */
    public static void pop(LivingEntity player, Curse curse, int count) {
        if (curse.effect() == null) return;
        if (curse.afterSaveTicks() == 0) { // held only: the save ends it
            player.removeEffect(curse.effect());
            return;
        }
        MobEffectInstance current = player.getEffect(curse.effect());
        int amplifier = Math.max(curse.afterSaveAmplifier(count), current == null ? 0 : current.getAmplifier());
        int ticks = apply(player, curse, amplifier, curse.afterSaveTicks());
        if (ticks > 0) markSaved(player, curse, ticks);
        if (curse == Curse.MORPHING || curse == Curse.ZOMBIFIED) PopGrace.start(player);
    }

    /** {@code curse} can't kill you for the next {@code ticks} (see {@link SavedCurseShield}). */
    public static void markSaved(LivingEntity player, Curse curse, int ticks) {
        Map<String, Long> saved = new HashMap<>(player.getData(TotemRegistries.SAVED_UNTIL));
        saved.put(curse.name(), player.level().getGameTime() + ticks);
        player.setData(TotemRegistries.SAVED_UNTIL, Map.copyOf(saved));
    }

    /** Whether {@code curse} is still in the time after a save, when it can't kill you. */
    public static boolean isSaved(LivingEntity player, Curse curse) {
        Long until = player.getData(TotemRegistries.SAVED_UNTIL).get(curse.name());
        return until != null && until > player.level().getGameTime();
    }

    /**
     * Puts {@code curse} on the player at {@code amplifier} for {@code duration} ticks
     * ({@link MobEffectInstance#INFINITE_DURATION} while held), plus its form if it has one. A Rage or
     * Lonely timer starts afresh when the curse is new to you. A Morphing curse put on for its full
     * after-save time lasts the time of the form it lands on instead ({@link MorphForm#seconds}).
     * Returns the ticks it was put on for.
     */
    public static int apply(LivingEntity player, Curse curse, int amplifier, int duration) {
        if (curse.effect() == null) return duration;
        if (!player.hasEffect(curse.effect())) {
            CurseTimers.restart(player, curse);
            if (curse == Curse.ZOMBIFIED && player instanceof ServerPlayer sp) ZombiePack.remember(sp);
        }
        // force: replaces a running instance outright, so its level and timer are exactly these.
        player.forceAddEffect(timed(curse, duration, amplifier), null);
        if (curse == Curse.ZOMBIFIED) Morphs.setForm(player, EntityType.ZOMBIE);
        if (curse != Curse.MORPHING) return duration;
        EntityType<?> form = Morphs.startRandomMorph(player);
        if (form == null || duration != curse.afterSaveTicks()) return duration;
        int formTicks = Morphs.formData(form).map(MorphForm::ticks).orElse(duration);
        if (formTicks != duration) player.forceAddEffect(timed(curse, formTicks, amplifier), null);
        return formTicks;
    }

    private static MobEffectInstance timed(Curse curse, int duration, int amplifier) {
        // showIcon true, visible particles off: a curse is a status, not a potion cloud.
        MobEffectInstance instance = new MobEffectInstance(curse.effect(), duration, amplifier, false, false, true);
        instance.getCures().remove(EffectCures.PROTECTED_BY_TOTEM);
        return instance;
    }

    /** The curse this effect instance is, or null when it is not one (no curse, or a totem would clear it). */
    @Nullable
    public static Curse curseOf(MobEffectInstance instance) {
        if (instance.getCures().contains(EffectCures.PROTECTED_BY_TOTEM)) return null;
        return Curse.forEffect(instance.getEffect());
    }
}
