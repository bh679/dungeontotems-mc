package games.brennan.dungeontotems.morph;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.Squid;
import net.minecraft.world.entity.GlowSquid;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NaturalPreyTest {

    private static final Predicate<ResourceLocation> NO_TAGS = tag -> false;

    private static NaturalPrey.Prey parse(String json) {
        return NaturalPrey.Prey.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }

    private static ResourceLocation mc(String path) {
        return ResourceLocation.withDefaultNamespace(path);
    }

    @Test
    void listedFormsAreHuntedOthersAreNot() {
        NaturalPrey.Prey piglin = parse("{\"forms\": [\"minecraft:hoglin\"]}");
        assertTrue(piglin.covers(mc("hoglin"), NO_TAGS));
        assertFalse(piglin.covers(mc("cow"), NO_TAGS));
    }

    @Test
    void everyFormButTheExceptions() {
        NaturalPrey.Prey zoglin = parse("{\"every\": true, \"except\": [\"minecraft:zoglin\", \"#minecraft:undead\"]}");
        assertTrue(zoglin.covers(mc("cow"), NO_TAGS));
        assertFalse(zoglin.covers(mc("zoglin"), NO_TAGS));
        Predicate<ResourceLocation> undead = tag -> tag.equals(mc("undead"));
        assertFalse(zoglin.covers(mc("zombie_horse"), undead));
    }

    @Test
    void tagsMatchThroughTheLookup() {
        NaturalPrey.Prey prey = parse("{\"forms\": [\"#minecraft:aquatic\"]}");
        assertTrue(prey.covers(mc("squid"), tag -> tag.equals(mc("aquatic"))));
        assertFalse(prey.covers(mc("squid"), NO_TAGS));
    }

    @Test
    void anEmptyEntryHuntsNothing() {
        assertFalse(parse("{}").covers(mc("cow"), NO_TAGS));
    }

    @Test
    void goalsMatchTheFormsClass() {
        assertTrue(NaturalPrey.huntsClass(IronGolem.class, IronGolem.class));
        assertTrue(NaturalPrey.huntsClass(Squid.class, GlowSquid.class));
        assertTrue(NaturalPrey.huntsClass(LivingEntity.class, Cow.class));
        assertFalse(NaturalPrey.huntsClass(AbstractVillager.class, Cow.class));
        assertFalse(NaturalPrey.huntsClass(AbstractIllager.class, IronGolem.class));
    }

    @Test
    void goalsThatHuntPlayersNeverCount() {
        assertFalse(NaturalPrey.huntsClass(Player.class, Cow.class));
    }

    @Test
    void everyShippedEntryParses() throws Exception {
        try (var in = NaturalPreyTest.class.getResourceAsStream("/data/dungeontotems/data_maps/entity_type/natural_prey.json")) {
            var values = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                .getAsJsonObject().getAsJsonObject("values");
            assertEquals(Set.of("minecraft:warden", "minecraft:zoglin", "minecraft:piglin", "minecraft:piglin_brute", "minecraft:spider",
                    "minecraft:cave_spider", "minecraft:vex"),
                values.keySet());
            values.entrySet().forEach(e -> NaturalPrey.Prey.CODEC.parse(JsonOps.INSTANCE, e.getValue()).getOrThrow());
            assertTrue(parse(values.get("minecraft:warden").toString()).covers(mc("cow"), NO_TAGS));
            assertFalse(parse(values.get("minecraft:warden").toString()).covers(mc("warden"), NO_TAGS));
        }
    }
}
