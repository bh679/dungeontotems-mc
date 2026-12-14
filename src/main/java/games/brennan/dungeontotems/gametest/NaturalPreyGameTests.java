package games.brennan.dungeontotems.gametest;

import games.brennan.dungeontotems.DungeonTotems;
import games.brennan.dungeontotems.morph.MorphEvents;
import games.brennan.dungeontotems.morph.Morphs;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.piglin.Piglin;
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
