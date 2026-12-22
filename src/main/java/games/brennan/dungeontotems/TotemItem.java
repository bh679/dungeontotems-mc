package games.brennan.dungeontotems;

import games.brennan.dungeontotems.curse.CurseTimers;
import games.brennan.dungeontotems.effect.HeartbreakEffect;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** A Dungeon Totem. It does nothing on use: {@link TotemTriggerEvents} fires it from your hand. */
public class TotemItem extends Item {

    private final Curse curse;

    public TotemItem(Curse curse, Properties properties) {
        super(properties);
        this.curse = curse;
    }

    public Curse curse() {
        return curse;
    }

    /**
     * "Held: ..." (held totems) then "Pop: ..." (left off when the save ends the curse), or what a narrow
     * totem saves you from. Each line shows what this stack does: its level, Heartbreak's hearts, and
     * Rage and Generous's held timer.
     */
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (curse.isHoly()) {
            tooltip.add(Component.translatable("item.dungeontotems." + curse.itemName() + ".curse").withStyle(ChatFormatting.GOLD));
            return;
        }
        if (curse.isNarrow()) {
            tooltip.add(Component.translatable("item.dungeontotems." + curse.itemName() + ".curse").withStyle(ChatFormatting.DARK_AQUA));
            return;
        }
        if (curse.isHeld()) tooltip.add(heldLine(curse, stack.getCount()).withStyle(ChatFormatting.RED));
        if (curse.afterSaveTicks() != 0) tooltip.add(savedLine(curse, stack.getCount()).withStyle(ChatFormatting.GOLD));
    }

    /** The "Held:" line for a stack of {@code count}: its level (timer curses add their timer). */
    public static MutableComponent heldLine(Curse curse, int count) {
        int amplifier = curse.heldAmplifier(count);
        Object[] args = curse.isTimed()
            ? new Object[] {level(amplifier), CurseTimers.seconds(curse, amplifier)}
            : levelArgs(curse, amplifier);
        return Component.translatable("item.dungeontotems." + curse.itemName() + ".held", args);
    }

    /** The "Pop:" line for a stack of {@code count}: the level it leaves after saving you. */
    public static MutableComponent savedLine(Curse curse, int count) {
        int amplifier = curse.afterSaveAmplifier(count);
        Object[] args = curse.isTimed() ? new Object[] {level(amplifier)} : levelArgs(curse, amplifier);
        return Component.translatable("item.dungeontotems." + curse.itemName() + ".saved", args);
    }

    /** Heartbreak: the hearts it takes; another stackable curse: its level; the rest: nothing. */
    private static Object[] levelArgs(Curse curse, int amplifier) {
        if (curse == Curse.HEARTBREAK) return new Object[] {heartsTaken(amplifier)};
        return curse.isStackable() ? new Object[] {level(amplifier)} : new Object[0];
    }

    /** Max hearts Heartbreak takes at {@code amplifier}, before its half-heart floor: 3, 6 or 9. */
    public static int heartsTaken(int amplifier) {
        return (int) (HeartbreakEffect.HEALTH_PER_LEVEL * (amplifier + 1) / 2.0);
    }

    /** "I", "II", "III": vanilla's level numerals. */
    private static Component level(int amplifier) {
        return Component.translatable("enchantment.level." + (amplifier + 1));
    }
}
