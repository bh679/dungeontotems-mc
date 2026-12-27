package games.brennan.dungeontotems.gametest;

import games.brennan.dungeontotems.Curse;
import games.brennan.dungeontotems.DungeonTotems;
import games.brennan.dungeontotems.morph.MorphEvents;
import games.brennan.dungeontotems.morph.Morphs;
import games.brennan.dungeontotems.registry.TotemRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Monsters leave a morphed player alone unless they naturally hunt that animal ({@code morph/NaturalPrey}),
 * against real vanilla mobs. Run with {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(DungeonTotems.MOD_ID)
@PrefixGameTestTemplate(false)
public final class NaturalPreyGameTests {

    private static final String EMPTY = "empty";
    private static final float LETHAL = 1000.0F;
    private static final int SPAWN_INVULNERABLE_TICKS = 60;
    /** High enough that Thorns always hits back. */
    private static final int SURE_THORNS = 10;
    /** One second into the 4 second grace, and just past its end. */
    private static final int DURING_GRACE = 20;
    private static final int AFTER_GRACE = 85;

    private NaturalPreyGameTests() {}

    @GameTest(template = EMPTY)
    public static void monstersLeaveAnimalsAlone(GameTestHelper helper) {
        ServerPlayer player = morphed(helper, EntityType.COW);
        for (EntityType<? extends Mob> type : java.util.List.of(EntityType.ZOMBIE, EntityType.SKELETON,
                EntityType.SPIDER, EntityType.CREEPER, EntityType.DROWNED, EntityType.PILLAGER, EntityType.GUARDIAN)) {
            ignores(helper, type, player, true, "cow");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void monstersStillHuntWhatTheyHunt(GameTestHelper helper) {
        ServerPlayer golem = morphed(helper, EntityType.IRON_GOLEM);
        for (EntityType<? extends Mob> type : java.util.List.of(EntityType.ZOMBIE, EntityType.SKELETON,
                EntityType.SPIDER, EntityType.PILLAGER, EntityType.VEX)) {
            ignores(helper, type, golem, false, "iron golem");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void guardiansHuntSquidAndAxolotls(GameTestHelper helper) {
        for (EntityType<?> form : java.util.List.of(EntityType.SQUID, EntityType.GLOW_SQUID, EntityType.AXOLOTL)) {
            ServerPlayer player = morphed(helper, form);
            ignores(helper, EntityType.GUARDIAN, player, false, form.toShortString());
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void zombiesOnlyHuntBabyTurtles(GameTestHelper helper) {
        ServerPlayer turtle = morphed(helper, EntityType.TURTLE);
        ignores(helper, EntityType.ZOMBIE, turtle, true, "adult turtle");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void theWitherSparesOnlyTheUndead(GameTestHelper helper) {
        ignores(helper, EntityType.WITHER, morphed(helper, EntityType.COW), false, "cow");
        ignores(helper, EntityType.WITHER, morphed(helper, EntityType.ZOMBIE_HORSE), true, "zombie horse");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void brainMobsFollowTheTable(GameTestHelper helper) {
        ServerPlayer cow = morphed(helper, EntityType.COW);
        ignores(helper, EntityType.WARDEN, cow, false, "cow");
        ignores(helper, EntityType.ZOGLIN, cow, false, "cow");
        ignores(helper, EntityType.PIGLIN, cow, true, "cow");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void aJohnnyVindicatorsRageIsNotNatural(GameTestHelper helper) {
        ignores(helper, EntityType.VINDICATOR, morphed(helper, EntityType.COW), true, "cow");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void hitAMonsterAndItHitsBack(GameTestHelper helper) {
        ServerPlayer cow = morphed(helper, EntityType.COW);
        Mob zombie = helper.spawn(EntityType.ZOMBIE, 6, 1, 6);
        zombie.setLastHurtByMob(cow);
        check(helper, !MorphEvents.ignoresMorphed(zombie, cow), "a zombie the cow hit fights back");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void becomingAnAnimalEndsTheFight(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Mob zombie = helper.spawn(EntityType.ZOMBIE, 6, 1, 6);
        zombie.setLastHurtByMob(player);
        zombie.setTarget(player);
        Piglin piglin = helper.spawn(EntityType.PIGLIN, 6, 1, 3);
        piglin.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, player);
        Mob skeleton = helper.spawn(EntityType.SKELETON, 3, 1, 6);
        skeleton.setTarget(player);
        Morphs.setForm(player, EntityType.COW);
        check(helper, zombie.getTarget() == null, "a zombie the player hit before turning gives up");
        check(helper, zombie.getLastHurtByMob() == null, "the old grudge is forgotten");
        check(helper, !piglin.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET), "a piglin forgets its target");
        check(helper, skeleton.getTarget() == null, "a skeleton gives up");
        Morphs.setForm(player, EntityType.IRON_GOLEM);
        skeleton.setTarget(player);
        Morphs.setForm(player, EntityType.IRON_GOLEM);
        check(helper, skeleton.getTarget() == player, "a skeleton keeps after an iron golem");
        helper.succeed();
    }

    /** Thorns answers the very blow the totem saved you from, after the save has calmed the zombie. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void thornsOnTheKillingBlowDoesNotProvoke(GameTestHelper helper) {
        ServerPlayer player = holdingMorphing(helper);
        ItemStack chestplate = new ItemStack(Items.DIAMOND_CHESTPLATE);
        chestplate.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
            .getOrThrow(Enchantments.THORNS), SURE_THORNS);
        player.setItemSlot(EquipmentSlot.CHEST, chestplate);
        Mob zombie = helper.spawn(EntityType.ZOMBIE, 3, 1, 3);
        zombie.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(LETHAL);
        zombie.setTarget(player);
        zombie.doHurtTarget(player);
        if (Morphs.formOf(player).orElse(null) == EntityType.IRON_GOLEM) { // zombies hunt those anyway
            helper.succeed();
            return;
        }
        check(helper, player.isAlive() && Morphs.formOf(player).isPresent(), "the totem should save and morph the player");
        check(helper, zombie.getLastHurtByMob() == player, "Thorns should have hit the zombie back");
        leftAlone(helper, zombie, player, "right after the pop");
        helper.runAfterDelay(DURING_GRACE, () -> leftAlone(helper, zombie, player, "a second after the pop"));
        helper.runAfterDelay(AFTER_GRACE, () -> {
            leftAlone(helper, zombie, player, "once the grace ends");
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void hitsJustAfterAPopAreForgivenLaterOnesAreNot(GameTestHelper helper) {
        ServerPlayer player = holdingMorphing(helper);
        player.hurt(player.damageSources().generic(), LETHAL);
        Morphs.setForm(player, EntityType.COW); // whatever it rolled
        Mob early = helper.spawn(EntityType.ZOMBIE, 6, 1, 6);
        Mob late = helper.spawn(EntityType.ZOMBIE, 6, 1, 3);
        helper.runAfterDelay(DURING_GRACE, () -> {
            early.hurt(player.damageSources().playerAttack(player), 1.0F);
            check(helper, early.getLastHurtByMob() == player, "the early hit should land");
            leftAlone(helper, early, player, "hit a second after the pop");
        });
        helper.runAfterDelay(AFTER_GRACE, () -> {
            leftAlone(helper, early, player, "hit during the grace, now over");
            late.hurt(player.damageSources().playerAttack(player), 1.0F);
            check(helper, !MorphEvents.ignoresMorphed(late, player), "a zombie hit after the grace fights back");
            helper.succeed();
        });
    }

    private static void leftAlone(GameTestHelper helper, Mob mob, ServerPlayer player, String when) {
        check(helper, MorphEvents.ignoresMorphed(mob, player), "the zombie should hold no grudge " + when);
        check(helper, mob.getTarget() != player, "the zombie should not be after the player " + when);
    }

    private static ServerPlayer holdingMorphing(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        for (int i = 0; i < SPAWN_INVULNERABLE_TICKS; i++) player.tick(); // only counts down spawn protection
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(TotemRegistries.TOTEMS.get(Curse.MORPHING).get()));
        return player;
    }

    private static void ignores(GameTestHelper helper, EntityType<? extends Mob> type, ServerPlayer player,
                                boolean expected, String form) {
        Mob mob = helper.spawn(type, 7, 1, 7);
        boolean ignored = MorphEvents.ignoresMorphed(mob, player);
        mob.discard();
        check(helper, ignored == expected, type.toShortString() + (expected ? " should leave a " : " should still hunt a ") + form);
    }

    private static ServerPlayer morphed(GameTestHelper helper, EntityType<?> form) {
        ServerPlayer player = player(helper);
        Morphs.setForm(player, form);
        return player;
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
