package games.brennan.dungeontotems.effect;

import games.brennan.dungeontotems.Curse;
import games.brennan.dungeontotems.TotemUsers;
import games.brennan.dungeontotems.curse.Curses;
import games.brennan.dungeontotems.registry.TotemRegistries;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.InstantenousMobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/**
 * The effect a Potion of Zombification or Morphing carries: instant, like Healing, and it starts the
 * curse for real through {@link Curses#apply} (its form, its full time, the Zombified pack snapshot), as
 * the totem's save does, only without the save's shield time. Drunk, splashed or from a lingering cloud
 * it fires at once; a tipped arrow adds it for a tick, so it fires from {@link #applyEffectTick} on the
 * next server task, outside the entity's effect loop (adding a curse inside it would break that loop).
 *
 * <p>Only players and mobs that use totems ({@link TotemUsers#uses}) are cursed; anything else is left
 * as it is. Zombified outranks Morphed: a Zombified target takes neither potion, and Zombification
 * on a Morphed target makes it a zombie.</p>
 */
public class CurseTriggerEffect extends InstantenousMobEffect {

    private final Supplier<Curse> curse;

    public CurseTriggerEffect(Supplier<Curse> curse, int color) {
        super(MobEffectCategory.HARMFUL, color);
        this.curse = curse;
    }

    @Override
    public void applyInstantenousEffect(@Nullable Entity source, @Nullable Entity indirectSource,
                                        LivingEntity target, int amplifier, double health) {
        trigger(target, curse.get());
    }

    @Override
    public boolean applyEffectTick(LivingEntity target, int amplifier) {
        if (target.level() instanceof ServerLevel level) {
            var server = level.getServer();
            Curse which = curse.get();
            server.tell(new TickTask(server.getTickCount(), () -> trigger(target, which)));
        }
        return true;
    }

    /** Puts {@code curse} on {@code target} when it can take it; returns whether it did. */
    public static boolean trigger(LivingEntity target, Curse curse) {
        if (!canTake(target)) return false;
        Curses.apply(target, curse, 0, curse.afterSaveTicks());
        return true;
    }

    static boolean canTake(LivingEntity target) {
        if (!target.isAlive() || !TotemUsers.uses(target)) return false;
        return !target.hasEffect(TotemRegistries.ZOMBIFIED);
    }
}
