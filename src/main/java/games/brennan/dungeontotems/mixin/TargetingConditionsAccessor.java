package games.brennan.dungeontotems.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import javax.annotation.Nullable;
import java.util.function.Predicate;

/** A target goal's own filter (a zombie only hunts baby turtles on land, a guardian squid and axolotls). */
@Mixin(TargetingConditions.class)
public interface TargetingConditionsAccessor {

    @Nullable
    @Accessor("selector")
    Predicate<LivingEntity> dungeontotems$selector();
}
