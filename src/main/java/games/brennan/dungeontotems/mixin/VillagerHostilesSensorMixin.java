package games.brennan.dungeontotems.mixin;

import games.brennan.dungeontotems.curse.ZombieFear;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.sensing.VillagerHostilesSensor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A Zombified player is a hostile to villagers ({@link ZombieFear}). Vanilla keys both its hostile test and its
 * distance by entity type, with no entry for players, so the whole match is answered here for them.
 */
@Mixin(VillagerHostilesSensor.class)
public abstract class VillagerHostilesSensorMixin {

    @Inject(method = "isMatchingEntity", at = @At("HEAD"), cancellable = true)
    private void dungeontotems$zombifiedPlayersAreHostile(LivingEntity villager, LivingEntity target,
                                                          CallbackInfoReturnable<Boolean> result) {
        if (ZombieFear.isScary(target)) result.setReturnValue(ZombieFear.scares(villager, target));
    }
}
