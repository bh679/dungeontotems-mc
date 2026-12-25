package games.brennan.dungeontotems.mixin;

import games.brennan.dungeontotems.TotemTriggerEvents;
import games.brennan.dungeontotems.TotemUsers;
import games.brennan.dungeontotems.curse.RuleCurses;
import games.brennan.dungeontotems.morph.FormTraits;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A mob that uses totems ({@link TotemUsers}) is saved by a held Dungeon Totem where vanilla checks its
 * own totem, inside {@code hurt}, so it never reaches {@code die()}. Vanilla's totem is checked first and
 * wins. Players keep their death-event path ({@link TotemTriggerEvents#onDeath}).
 *
 * <p>A player in strider form stands on lava as a strider does ({@code Strider#canStandOnFluid}): lava's
 * surface holds them up and they walk on it with ground movement, not lava's drag.</p>
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {

    @Inject(method = "canStandOnFluid", at = @At("HEAD"), cancellable = true)
    private void dungeontotems$standOnLavaAsAStrider(FluidState fluid, CallbackInfoReturnable<Boolean> result) {
        if ((Object) this instanceof Player player && FormTraits.standsOn(player, fluid)) result.setReturnValue(true);
    }

    /**
     * A broken rule's damage ({@link RuleCurses#isRuleDamage}) kills past invulnerability, which is also
     * what makes vanilla refuse to pop a Totem of Undying. For that damage only, the totem pops.
     */
    @Redirect(method = "checkTotemDeathProtection", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/damagesource/DamageSource;is(Lnet/minecraft/tags/TagKey;)Z", ordinal = 0))
    private boolean dungeontotems$totemsAnswerForABrokenRule(DamageSource source, TagKey<DamageType> tag) {
        return source.is(tag) && !RuleCurses.isRuleDamage(source);
    }

    @Inject(method = "checkTotemDeathProtection", at = @At("RETURN"), cancellable = true)
    private void dungeontotems$mobUsesDungeonTotem(DamageSource source, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ()) return;
        LivingEntity self = (LivingEntity) (Object) this;
        if (TotemUsers.isMob(self) && TotemTriggerEvents.tryPop(self, source)) result.setReturnValue(true);
    }
}
