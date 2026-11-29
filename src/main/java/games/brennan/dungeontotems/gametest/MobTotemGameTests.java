package games.brennan.dungeontotems.gametest;

import games.brennan.dungeontotems.Curse;
import games.brennan.dungeontotems.DungeonTotems;
import games.brennan.dungeontotems.TotemUsers;
import games.brennan.dungeontotems.api.DungeonTotemsApi;
import games.brennan.dungeontotems.morph.Morphs;
import games.brennan.dungeontotems.registry.TotemRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Dungeon Totems on a mob that uses totems ({@link TotemUsers}): a zombie stands in for PlayerMob's
 * player mob through the test seam; a skeleton is a mob that doesn't use them.
 * Run with {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(DungeonTotems.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MobTotemGameTests {

    private static final String EMPTY = "empty";
    private static final float LETHAL = 1000.0F;
    private static final BlockPos AT = new BlockPos(1, 2, 1);

    private MobTotemGameTests() {}

    @GameTest(template = EMPTY)
    public static void mobIsSavedAndCursed(GameTestHelper helper) {
        Mob mob = holding(helper, EntityType.ZOMBIE, Curse.WEAKNESS);
        mob.hurt(mob.damageSources().generic(), LETHAL);
        check(helper, mob.isAlive(), "the mob should survive");
        check(helper, mob.getMainHandItem().isEmpty(), "the totem should be used up");
        check(helper, mob.hasEffect(MobEffects.ABSORPTION), "vanilla absorption (a zombie is undead: no Regeneration)");
        MobEffectInstance weakness = mob.getEffect(MobEffects.WEAKNESS);
        check(helper, weakness != null && weakness.getDuration() == Curse.WEAKNESS.afterSaveTicks(), "after-save Weakness");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void otherMobsIgnoreDungeonTotems(GameTestHelper helper) {
        Mob mob = holding(helper, EntityType.SKELETON, Curse.WEAKNESS);
        mob.hurt(mob.damageSources().generic(), LETHAL);
        check(helper, !mob.isAlive(), "a mob that doesn't use totems still dies");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void mobUsesTheVanillaTotemFirst(GameTestHelper helper) {
        Mob mob = holding(helper, EntityType.ZOMBIE, Curse.WEAKNESS);
        mob.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        mob.hurt(mob.damageSources().generic(), LETHAL);
        check(helper, mob.isAlive(), "the mob should survive");
        check(helper, mob.getOffhandItem().isEmpty(), "the vanilla totem should be used");
        check(helper, !mob.getMainHandItem().isEmpty(), "ours should be kept");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void narrowTotemOnlySavesItsOwnDeath(GameTestHelper helper) {
        Mob mob = holding(helper, EntityType.ZOMBIE, Curse.FEATHER);
        mob.hurt(mob.damageSources().generic(), LETHAL);
        check(helper, !mob.isAlive(), "a feather totem doesn't save from a hit");
        Mob faller = holding(helper, EntityType.ZOMBIE, Curse.FEATHER);
        faller.hurt(faller.damageSources().fall(), LETHAL);
        check(helper, faller.isAlive(), "a feather totem saves from a fall");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void mobFeelsAHeldCurse(GameTestHelper helper) {
        Mob mob = holding(helper, EntityType.ZOMBIE, Curse.SLOWNESS);
        helper.succeedWhen(() -> {
            MobEffectInstance slow = mob.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
            helper.assertTrue(slow != null && slow.isInfiniteDuration(), "held Slowness on the mob");
        });
    }

    @GameTest(template = EMPTY)
    public static void mobBreakingPacifismPopsTheTotem(GameTestHelper helper) {
        Mob mob = holding(helper, EntityType.ZOMBIE, Curse.PACIFISM);
        Pig pig = helper.spawn(EntityType.PIG, AT.east());
        pig.hurt(pig.damageSources().mobAttack(mob), 1.0F);
        check(helper, mob.getMainHandItem().isEmpty(), "hurting the pig pops the Totem of Pacifism");
        check(helper, mob.hasEffect(TotemRegistries.VOW_OF_PEACE), "and leaves the after-save vow");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void mobOpeningAChestBreaksRestraint(GameTestHelper helper) {
        Mob mob = holding(helper, EntityType.ZOMBIE, Curse.RESTRAINT);
        DungeonTotemsApi.openedContainer(mob);
        check(helper, mob.getMainHandItem().isEmpty(), "opening a chest pops the Totem of Restraint");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void mobEatingBreaksTheMelonDiet(GameTestHelper helper) {
        Mob mob = holding(helper, EntityType.ZOMBIE, Curse.MELON_DIET);
        DungeonTotemsApi.ate(mob, new ItemStack(Items.MELON_SLICE));
        check(helper, !mob.getMainHandItem().isEmpty(), "melon is allowed");
        DungeonTotemsApi.ate(mob, new ItemStack(Items.BREAD));
        check(helper, mob.getMainHandItem().isEmpty(), "bread pops the Totem of Melon Diet");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void mobMorphsAndTurnsZombie(GameTestHelper helper) {
        Mob morphing = holding(helper, EntityType.ZOMBIE, Curse.MORPHING);
        morphing.hurt(morphing.damageSources().generic(), LETHAL);
        check(helper, morphing.isAlive() && morphing.hasEffect(TotemRegistries.MORPHED), "morphed after the save");
        check(helper, Morphs.formOf(morphing).isPresent(), "the mob has a form");
        morphing.removeEffect(TotemRegistries.MORPHED);
        check(helper, Morphs.formOf(morphing).isEmpty(), "the form ends with the curse");

        Mob zombified = holding(helper, EntityType.ZOMBIE, Curse.ZOMBIFIED);
        zombified.hurt(zombified.damageSources().generic(), LETHAL);
        check(helper, Morphs.formOf(zombified).orElse(null) == EntityType.ZOMBIE, "a zombified mob looks like a zombie");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void zombifiedMobIsCuredByAGoldenApple(GameTestHelper helper) {
        Mob mob = holding(helper, EntityType.ZOMBIE, Curse.ZOMBIFIED);
        mob.hurt(mob.damageSources().generic(), LETHAL);
        check(helper, mob.hasEffect(TotemRegistries.ZOMBIFIED), "zombified after the save");
        DungeonTotemsApi.ate(mob, new ItemStack(Items.GOLDEN_APPLE));
        check(helper, mob.hasEffect(TotemRegistries.ZOMBIFIED), "no cure without Weakness");
        mob.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200));
        DungeonTotemsApi.ate(mob, new ItemStack(Items.GOLDEN_APPLE));
        check(helper, !mob.hasEffect(TotemRegistries.ZOMBIFIED), "Weakness, then a golden apple, cures it");
        check(helper, Morphs.formOf(mob).isEmpty(), "and it looks like itself again");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void rulesAMobIsUnderAreReported(GameTestHelper helper) {
        Mob dieting = holding(helper, EntityType.ZOMBIE, Curse.MELON_DIET);
        check(helper, DungeonTotemsApi.forbidsEating(dieting, new ItemStack(Items.BREAD)), "no bread on the diet");
        check(helper, !DungeonTotemsApi.forbidsEating(dieting, new ItemStack(Items.MELON_SLICE)), "melon is fine");
        Mob restrained = holding(helper, EntityType.ZOMBIE, Curse.RESTRAINT);
        check(helper, DungeonTotemsApi.forbidsOpeningContainers(restrained), "no chests under Restraint");
        Mob peaceful = holding(helper, EntityType.ZOMBIE, Curse.PACIFISM);
        check(helper, DungeonTotemsApi.forbidsHurting(peaceful), "no hurting under the Vow of Peace");
        check(helper, !DungeonTotemsApi.forbidsHurting(restrained), "Restraint allows a fight");
        helper.succeed();
    }

    private static Mob holding(GameTestHelper helper, EntityType<? extends Mob> type, Curse curse) {
        TotemUsers.useForTests(EntityType.ZOMBIE);
        Mob mob = helper.spawn(type, AT);
        mob.setNoAi(true);
        mob.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(TotemRegistries.TOTEMS.get(curse).get()));
        return mob;
    }

    private static void check(GameTestHelper helper, boolean condition, String message) {
        if (!condition) helper.fail(message);
    }
}
