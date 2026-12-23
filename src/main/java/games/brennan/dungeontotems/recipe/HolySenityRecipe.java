package games.brennan.dungeontotems.recipe;

import com.mojang.serialization.MapCodec;
import games.brennan.dungeontotems.Curse;
import games.brennan.dungeontotems.TotemItem;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Holy Senity: a vanilla totem in the middle, Void Totems on its four sides, and in the corners a Feather, a
 * Boom, a Fire and one curse totem, in any order.
 *
 * <p>A shaped recipe with each corner totem in a corner of its own, so the recipe book and recipe viewers show,
 * ask for and fill in one of each. {@link #matches} also takes the corners in any other order.</p>
 */
public class HolySenityRecipe extends ShapedRecipe {

    /** The slots, in reading order, that take only what the recipe shows there. */
    private static final int[] MIDDLE_AND_SIDES = {1, 3, 4, 5, 7};

    public HolySenityRecipe(ShapedRecipe shaped) {
        super(shaped.getGroup(), shaped.category(), shaped.pattern, shaped.getResultItem(null), shaped.showNotification());
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        if (input.width() != 3 || input.height() != 3) return false;
        for (int slot : MIDDLE_AND_SIDES) {
            if (!getIngredients().get(slot).test(input.getItem(slot))) return false;
        }
        List<Curse> corners = new ArrayList<>(4);
        for (int[] at : new int[][] {{0, 0}, {2, 0}, {0, 2}, {2, 2}}) corners.add(curseOf(input.getItem(at[0], at[1])));
        return cornersMatch(corners);
    }

    /** One Feather, one Boom, one Fire and one curse totem (any order); null is a non-totem. */
    public static boolean cornersMatch(List<Curse> corners) {
        if (corners.size() != 4) return false;
        int feather = 0, boom = 0, fire = 0, cursed = 0;
        for (Curse curse : corners) {
            if (curse == null) return false;
            if (curse == Curse.FEATHER) feather++;
            else if (curse == Curse.BOOM) boom++;
            else if (curse == Curse.FIRE) fire++;
            else if (!curse.isCurseFree()) cursed++;
        }
        return feather == 1 && boom == 1 && fire == 1 && cursed == 1;
    }

    @Nullable
    private static Curse curseOf(ItemStack stack) {
        return stack.getItem() instanceof TotemItem totem ? totem.curse() : null;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return Serializer.INSTANCE;
    }

    /** Reads and sends it as a plain shaped recipe. */
    public static final class Serializer implements RecipeSerializer<HolySenityRecipe> {
        public static final Serializer INSTANCE = new Serializer();

        private static final MapCodec<HolySenityRecipe> CODEC =
            ShapedRecipe.Serializer.CODEC.xmap(HolySenityRecipe::new, recipe -> recipe);
        private static final StreamCodec<RegistryFriendlyByteBuf, HolySenityRecipe> STREAM_CODEC =
            ShapedRecipe.Serializer.STREAM_CODEC.map(HolySenityRecipe::new, recipe -> recipe);

        private Serializer() {}

        @Override
        public MapCodec<HolySenityRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, HolySenityRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
