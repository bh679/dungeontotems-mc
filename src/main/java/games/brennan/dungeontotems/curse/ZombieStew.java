package games.brennan.dungeontotems.curse;

import games.brennan.dungeontotems.DungeonTotems;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A Zombified player can eat suspicious stew ({@code #dungeontotems:zombie_effects_only}) for its effect, but it
 * doesn't feed them: hunger and saturation stay where they were the tick before the last bite.
 * {@link ZombieDiet#refuses} lets it through.
 */
@EventBusSubscriber(modid = DungeonTotems.MOD_ID)
public final class ZombieStew {

    public static final TagKey<Item> EFFECTS_ONLY = TagKey.create(Registries.ITEM, DungeonTotems.id("zombie_effects_only"));

    /** Hunger and saturation of each Zombified player part-way through a stew, taken every tick until it's eaten. */
    private static final Map<UUID, Fill> BEFORE = new ConcurrentHashMap<>();

    private record Fill(int food, float saturation) {}

    private ZombieStew() {}

    /** {@code stack} is something a zombie eats only for its effects. */
    public static boolean effectsOnly(ItemStack stack) {
        return stack.is(EFFECTS_ONLY);
    }

    /** Fired every tick of eating, the last one just before the stew is finished. */
    @SubscribeEvent
    public static void onEatingTick(LivingEntityUseItemEvent.Tick event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!ZombieDiet.isZombie(player) || !effectsOnly(event.getItem())) return;
        FoodData food = player.getFoodData();
        BEFORE.put(player.getUUID(), new Fill(food.getFoodLevel(), food.getSaturationLevel()));
    }

    /** The stew's effect has landed; its food is taken back. */
    @SubscribeEvent
    public static void onFinishEating(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Fill before = BEFORE.remove(player.getUUID());
        if (before == null || !ZombieDiet.isZombie(player) || !effectsOnly(event.getItem())) return;
        FoodData food = player.getFoodData();
        food.setFoodLevel(Math.min(food.getFoodLevel(), before.food()));
        food.setSaturation(Math.min(food.getSaturationLevel(), before.saturation()));
        // The client ate the stew too and filled its own bar; the server's level didn't change, so nothing else resends it.
        player.connection.send(new ClientboundSetHealthPacket(player.getHealth(), food.getFoodLevel(), food.getSaturationLevel()));
    }

    @SubscribeEvent
    public static void onStopEating(LivingEntityUseItemEvent.Stop event) {
        BEFORE.remove(event.getEntity().getUUID());
    }
}
