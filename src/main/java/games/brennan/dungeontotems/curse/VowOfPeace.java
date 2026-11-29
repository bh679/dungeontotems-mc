package games.brennan.dungeontotems.curse;

import games.brennan.dungeontotems.Curse;
import games.brennan.dungeontotems.DungeonTotems;
import games.brennan.dungeontotems.registry.TotemRegistries;
import games.brennan.dungeontotems.TotemUsers;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * The Vow of Peace: hurt anything and it costs you. Any damage the game credits to you counts: hits,
 * projectiles, thrown potions, TNT you lit. Holding the Totem of Pacifism, that totem pops; after it has
 * saved you, you drop to half a heart on your next tick ({@link SavedCurseShield}).
 */
@EventBusSubscriber(modid = DungeonTotems.MOD_ID)
public final class VowOfPeace {

    private VowOfPeace() {}

    @SubscribeEvent
    public static void onDamage(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0.0F) return;
        if (!(event.getSource().getEntity() instanceof LivingEntity attacker) || attacker == event.getEntity()) return;
        if (!TotemUsers.uses(attacker)) return;
        RuleCurses.broke(attacker, Curse.PACIFISM, TotemRegistries.BROKEN_VOW);
    }
}
