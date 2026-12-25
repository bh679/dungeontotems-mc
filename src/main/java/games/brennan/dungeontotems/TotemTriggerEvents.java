package games.brennan.dungeontotems;

import games.brennan.dungeontotems.curse.RuleCurses;
import games.brennan.dungeontotems.voidtotem.VoidRescue;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * Fires a held Dungeon Totem when a player, or a mob that uses totems ({@link TotemUsers}), would die.
 *
 * <p>Vanilla's totem runs first, inside {@code LivingEntity#hurt}, so a held vanilla totem always
 * wins and {@code die()} is never reached. For a player ours cancels the death at HIGHEST priority, as
 * the vanilla totem effectively does, so nothing downstream reports a death that didn't happen. A mob
 * is saved earlier, right after vanilla's own totem check ({@code mixin/LivingEntityMixin}), so its
 * {@code die()} (which a mod like PlayerMob may act on before the death event) never runs either; the
 * death event here only catches a mob killed without a hit.</p>
 */
@EventBusSubscriber(modid = DungeonTotems.MOD_ID)
public final class TotemTriggerEvents {

    private TotemTriggerEvents() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDeath(LivingDeathEvent event) {
        if (!TotemUsers.uses(event.getEntity())) return;
        if (tryPop(event.getEntity(), event.getSource())) event.setCanceled(true);
    }

    /**
     * Pops the first held Dungeon Totem (main hand first) that saves {@code entity} from {@code source}.
     * Returns whether one did.
     */
    public static boolean tryPop(LivingEntity entity, DamageSource source) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = entity.getItemInHand(hand);
            if (!(held.getItem() instanceof TotemItem totem)) continue;
            if (!saves(totem.curse(), source)) continue;

            TotemPop.pop(entity, held, totem.curse());
            if (rescuesFromVoid(totem.curse(), source)) VoidRescue.rescue(entity);
            return true;
        }
        return false;
    }

    /** The Void Totem, and Holy Senity on a fall out of the world, put you back on safe ground. */
    static boolean rescuesFromVoid(Curse curse, DamageSource source) {
        if (curse == Curse.VOID) return true;
        return curse.isHoly() && source.is(DamageTypes.FELL_OUT_OF_WORLD);
    }

    /** Whether a totem with this curse saves you from this death. */
    static boolean saves(Curse curse, DamageSource source) {
        if (curse.isHoly()) return !source.is(DamageTypes.GENERIC_KILL);
        if (curse.isNarrow()) return curse.narrowlySaves(source);
        // A broken rule kills past invulnerability, but any whole totem still answers for it.
        return RuleCurses.isRuleDamage(source) || !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }
}
