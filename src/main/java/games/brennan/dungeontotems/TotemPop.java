package games.brennan.dungeontotems;

import games.brennan.dungeontotems.curse.CurseTrials;
import games.brennan.dungeontotems.curse.Curses;
import games.brennan.dungeontotems.net.TotemPopPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.neoforge.common.EffectCures;
import games.brennan.dungeontotems.net.TotemNetwork;

/**
 * Vanilla's totem pop ({@code LivingEntity#checkTotemDeathProtection}) with our item in the
 * animation, then the totem's curse on top. A mob that uses totems ({@link TotemUsers}) pops the same
 * way; stats and advancements are a player's only.
 */
public final class TotemPop {

    private TotemPop() {}

    /** Uses one totem from {@code held} (its curse at the level of the whole stack), saves {@code entity} at 1 HP and applies the curse. */
    public static void pop(LivingEntity entity, ItemStack held, Curse curse) {
        // A stack's curse is as strong as the stack that saved you, before this one is used up.
        int count = held.getCount();
        ItemStack used = held.copyWithCount(1);
        held.shrink(1);

        if (entity instanceof ServerPlayer player) {
            player.awardStat(Stats.ITEM_USED.get(used.getItem()), 1);
            CriteriaTriggers.USED_TOTEM.trigger(player, used);
        }
        entity.gameEvent(GameEvent.ITEM_INTERACT_FINISH);

        entity.setHealth(1.0F);
        entity.removeEffectsCuredBy(EffectCures.PROTECTED_BY_TOTEM);
        entity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 900, 1));
        entity.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, 1));
        // A single-purpose totem (void, fall, explosion) gives no Fire Resistance; the Fire Totem does.
        if (curse.givesFireResistance()) entity.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 800, 0));
        applyCurse(entity, curse, count);
        if (entity instanceof ServerPlayer player) CurseTrials.onPop(player, curse);

        TotemNetwork.sendToTrackingAndSelf(entity, new TotemPopPayload(entity.getId(), used));
    }

    /**
     * You broke a held rule totem's rule: that totem takes your life and gives it back, popping just as
     * if you had died, and chat says why (a player's chat only).
     */
    public static void popFromRule(LivingEntity entity, ItemStack held, Curse curse) {
        pop(entity, held, curse);
        if (entity instanceof ServerPlayer player) {
            player.displayClientMessage(Component.translatable("message.dungeontotems." + curse.itemName() + ".broken")
                .withStyle(ChatFormatting.RED), false);
        }
    }

    /** Earlier curses survive the clear above (curses carry no totem cure), so this one stacks on them. */
    private static void applyCurse(LivingEntity entity, Curse curse, int count) {
        if (curse.effect() != null) Curses.pop(entity, curse, count);
    }
}
