package games.brennan.dungeontotems.recipe;

import games.brennan.dungeontotems.Curse;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HolySenityRecipeTest {

    @Test
    void anyCurseTotemInAnyCornerOrder() {
        for (Curse curse : Curse.values()) {
            if (curse.isCurseFree()) continue;
            List<Curse> corners = new ArrayList<>(List.of(Curse.FEATHER, Curse.BOOM, Curse.FIRE, curse));
            for (int turn = 0; turn < 4; turn++) {
                Collections.rotate(corners, 1);
                assertTrue(HolySenityRecipe.cornersMatch(corners), corners.toString());
            }
            Collections.swap(corners, 0, 3);
            assertTrue(HolySenityRecipe.cornersMatch(corners), corners.toString());
        }
    }

    @Test
    void oneOfEachOrNothing() {
        assertFalse(HolySenityRecipe.cornersMatch(List.of(Curse.FEATHER, Curse.FEATHER, Curse.FIRE, Curse.RAGE)), "two feathers, no boom");
        assertFalse(HolySenityRecipe.cornersMatch(List.of(Curse.FEATHER, Curse.BOOM, Curse.RAGE, Curse.HUNGER)), "no fire");
        assertFalse(HolySenityRecipe.cornersMatch(List.of(Curse.FEATHER, Curse.BOOM, Curse.FIRE, Curse.VOID)), "a narrow totem is not a curse totem");
        assertFalse(HolySenityRecipe.cornersMatch(List.of(Curse.FEATHER, Curse.BOOM, Curse.FIRE, Curse.FIRE)), "two fires");
        assertFalse(HolySenityRecipe.cornersMatch(List.of(Curse.FEATHER, Curse.BOOM, Curse.FIRE, Curse.HOLY_SENITY)), "Holy Senity in the corner");
        assertFalse(HolySenityRecipe.cornersMatch(Arrays.asList(Curse.FEATHER, Curse.BOOM, Curse.FIRE, null)), "a non-totem");
        assertFalse(HolySenityRecipe.cornersMatch(List.of(Curse.FEATHER, Curse.BOOM, Curse.FIRE)), "three corners");
    }
}
