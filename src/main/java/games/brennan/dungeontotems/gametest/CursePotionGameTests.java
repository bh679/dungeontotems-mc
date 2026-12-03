package games.brennan.dungeontotems.gametest;

import games.brennan.dungeontotems.DungeonTotems;
import games.brennan.dungeontotems.TotemUsers;
import games.brennan.dungeontotems.morph.Morphs;
import games.brennan.dungeontotems.registry.TotemRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Potions of Zombification and Morphing ({@code effect/CurseTriggerEffect}): drunk, splashed (the
 * instant path, which lingering clouds share) and from a tipped arrow (a one-tick effect).
 * Run with {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(DungeonTotems.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CursePotionGameTests {

    private static final String EMPTY = "empty";
    private static final BlockPos AT = new BlockPos(1, 2, 1);
    private static final int ARROW_SETTLE_TICKS = 5;

    private CursePotionGameTests() {}

    @GameTest(template = EMPTY)
    public static void drinkingZombificationZombifies(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        player.getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
        drink(player, TotemRegistries.ZOMBIFICATION_POTION);
        MobEffectInstance curse = player.getEffect(TotemRegistries.ZOMBIFIED);
        check(helper, curse != null && curse.isInfiniteDuration(), "Zombified until cured");
        check(helper, Morphs.formOf(player).filter(t -> t == EntityType.ZOMBIE).isPresent(), "a zombie form");
        check(helper, player.getData(TotemRegistries.ZOMBIE_CARRIED).stream().anyMatch(s -> s.is(Items.IRON_SWORD)),
            "what they carried is remembered for the pack lock");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void drinkingMorphingMorphs(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        drink(player, TotemRegistries.MORPHING_POTION);
        check(helper, player.hasEffect(TotemRegistries.MORPHED), "Morphed");
        check(helper, Morphs.formOf(player).isPresent(), "an animal form");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void morphingDoesNothingToAZombie(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        drink(player, TotemRegistries.ZOMBIFICATION_POTION);
        drink(player, TotemRegistries.MORPHING_POTION);
        check(helper, !player.hasEffect(TotemRegistries.MORPHED), "a zombie is not morphed");
        check(helper, Morphs.formOf(player).filter(t -> t == EntityType.ZOMBIE).isPresent(), "still a zombie");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void zombificationOutranksMorphing(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        drink(player, TotemRegistries.MORPHING_POTION);
        drink(player, TotemRegistries.ZOMBIFICATION_POTION);
        check(helper, player.hasEffect(TotemRegistries.ZOMBIFIED), "Zombified");
        check(helper, Morphs.formOf(player).filter(t -> t == EntityType.ZOMBIE).isPresent(), "a zombie now");
        player.removeEffect(TotemRegistries.MORPHED);
        check(helper, Morphs.formOf(player).filter(t -> t == EntityType.ZOMBIE).isPresent(),
            "still a zombie when the morph ends");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void splashCursesAMobThatUsesTotems(GameTestHelper helper) {
        Mob mob = mob(helper, EntityType.ZOMBIE);
        splash(mob, TotemRegistries.MORPHING);
        check(helper, mob.hasEffect(TotemRegistries.MORPHED), "a mob that uses totems is Morphed");
        check(helper, Morphs.formOf(mob).isPresent(), "and takes a form");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void splashLeavesOtherMobsAlone(GameTestHelper helper) {
        Mob cow = mob(helper, EntityType.COW);
        splash(cow, TotemRegistries.ZOMBIFICATION);
        splash(cow, TotemRegistries.MORPHING);
        check(helper, cow.getActiveEffects().isEmpty(), "a cow takes no curse");
        check(helper, Morphs.formOf(cow).isEmpty(), "and no form");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void tippedArrowCursesOnItsTick(GameTestHelper helper) {
        Mob mob = mob(helper, EntityType.ZOMBIE);
        // What an Arrow of Morphing does on a hit: the instant effect for one tick.
        mob.addEffect(new MobEffectInstance(TotemRegistries.MORPHING, 1));
        helper.runAfterDelay(ARROW_SETTLE_TICKS, () -> {
            check(helper, mob.hasEffect(TotemRegistries.MORPHED), "the arrow's tick Morphs the mob");
            check(helper, !mob.hasEffect(TotemRegistries.MORPHING), "the trigger itself is gone");
            helper.succeed();
        });
    }

    private static void drink(ServerPlayer player, Holder<Potion> potion) {
        ItemStack stack = PotionContents.createItemStack(Items.POTION, potion);
        stack.finishUsingItem(player.level(), player);
    }

    /** What a splash potion or lingering cloud does to whatever it reaches. */
    private static void splash(LivingEntity target, Holder<MobEffect> effect) {
        effect.value().applyInstantenousEffect(null, null, target, 0, 1.0);
    }

    private static Mob mob(GameTestHelper helper, EntityType<? extends Mob> type) {
        TotemUsers.useForTests(EntityType.ZOMBIE);
        Mob mob = helper.spawn(type, AT);
        mob.setNoAi(true);
        return mob;
    }

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        Vec3 at = helper.absoluteVec(new Vec3(2.5, 1, 2.5));
        player.teleportTo(at.x, at.y, at.z);
        return player;
    }

    private static void check(GameTestHelper helper, boolean ok, String message) {
        if (!ok) helper.fail(message);
    }
}
