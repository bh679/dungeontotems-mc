package games.brennan.dungeontotems.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.monster.Phantom;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The point a phantom circles ({@code Phantom#anchorPoint} is package-private), so an Insomnia phantom keeps over its quarry. */
@Mixin(Phantom.class)
public interface PhantomAccessor {

    @Accessor("anchorPoint")
    BlockPos dungeontotems$anchorPoint();

    @Accessor("anchorPoint")
    void dungeontotems$setAnchorPoint(BlockPos anchor);
}
