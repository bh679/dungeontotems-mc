package games.brennan.dungeontotems.mixin;

import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** What a target goal hunts and its filter, so {@code morph/NaturalPrey} can tell whether a mob would hunt a form. */
@Mixin(NearestAttackableTargetGoal.class)
public interface NearestAttackableTargetGoalAccessor {

    @Accessor("targetType")
    Class<?> dungeontotems$targetType();

    @Accessor("targetConditions")
    TargetingConditions dungeontotems$targetConditions();
}
