package games.brennan.dungeontotems.morph;

import games.brennan.dungeontotems.DungeonTotems;
import games.brennan.dungeontotems.TotemUsers;
import games.brennan.dungeontotems.net.MorphSyncPayload;
import games.brennan.dungeontotems.registry.TotemRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import games.brennan.dungeontotems.net.TotemNetwork;

import java.util.Set;

/** Hitbox, mob reactions, zombie sunburn, and keeping the form in step with its curse. */
@EventBusSubscriber(modid = DungeonTotems.MOD_ID)
public final class MorphEvents {

    private static final int ZOMBIE_CHECK_EVERY_TICKS = 20;
    private static final double GOLEM_RADIUS = 16.0;
    private static final int SUNBURN_SECONDS = 8;
    private static final Set<EntityType<?>> UNDEAD_FORMS =
        Set.of(EntityType.ZOMBIE, EntityType.SKELETON_HORSE, EntityType.ZOMBIE_HORSE);

    private MorphEvents() {}

    /** The form's hitbox and eye height, except while sleeping or dying. */
    @SubscribeEvent
    public static void onSize(EntityEvent.Size event) {
        if (!(event.getEntity() instanceof LivingEntity player) || !player.hasData(TotemRegistries.FORM)) return;
        if (event.getPose() == Pose.SLEEPING || event.getPose() == Pose.DYING) return;
        Morphs.formOf(player).ifPresent(type -> event.setNewSize(type.getDimensions()));
    }

    /**
     * Monsters (and {@code #dungeontotems:ignores_morphed}: PlayerMob's echoes) leave a morphed player alone,
     * unless the player hit them (not in the first seconds after a pop: {@link PopGrace}) or they naturally hunt that animal ({@link NaturalPrey}: a zombie still goes
     * for an iron golem, a guardian for a squid). Illagers (pillagers, vindicators, evokers) and sculk mobs
     * ({@code #dungeontotems:hunts_zombie_players}: the warden, Deeper Darker's) still hunt a Zombified player.
     */
    @SubscribeEvent
    public static void onTarget(LivingChangeTargetEvent event) {
        if (!(event.getNewAboutToBeSetTarget() instanceof LivingEntity player) || !player.hasData(TotemRegistries.FORM)) return;
        if (ignoresMorphed(event.getEntity(), player)) event.setCanceled(true);
    }

    public static boolean ignoresMorphed(LivingEntity attacker, LivingEntity player) {
        EntityType<?> form = Morphs.formOf(player).orElse(null);
        if (form == null) return false;
        if (!(attacker instanceof Enemy) && !attacker.getType().is(TotemRegistries.IGNORES_MORPHED)) return false;
        boolean hunter = attacker instanceof AbstractIllager || attacker.getType().is(TotemRegistries.HUNTS_ZOMBIE_PLAYERS);
        if (hunter && player.hasEffect(TotemRegistries.ZOMBIFIED)) return false;
        if (PopGrace.holdsGrudge(attacker, player)) return false;
        return !NaturalPrey.hunts(attacker, player, form);
    }

    @SubscribeEvent
    public static void onEffectExpired(MobEffectEvent.Expired event) {
        MobEffectInstance instance = event.getEffectInstance();
        if (instance != null && TotemUsers.uses(event.getEntity()) && isFormCurse(instance)) {
            Morphs.onCurseEnded(event.getEntity(), instance.getEffect());
        }
    }

    @SubscribeEvent
    public static void onEffectRemoved(MobEffectEvent.Remove event) {
        MobEffectInstance instance = event.getEffectInstance();
        if (instance != null && TotemUsers.uses(event.getEntity()) && isFormCurse(instance)) {
            Morphs.onCurseEnded(event.getEntity(), instance.getEffect());
        }
    }

    private static boolean isFormCurse(MobEffectInstance instance) {
        return instance.is(TotemRegistries.MORPHED) || instance.is(TotemRegistries.ZOMBIFIED);
    }

    /** Modifiers are transient, so a relog re-applies them; a form whose curse is gone is dropped. */
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (Morphs.formOf(player).isEmpty()) return;
        boolean cursed = player.hasEffect(TotemRegistries.MORPHED) || player.hasEffect(TotemRegistries.ZOMBIFIED);
        Morphs.setForm(player, cursed ? Morphs.formOf(player).get() : null);
    }

    /** A mob that uses totems, loaded back in: the same as a player's relog. */
    @SubscribeEvent
    public static void onJoinLevel(EntityJoinLevelEvent event) {
        if (!TotemUsers.isMob(event.getEntity())) return;
        LivingEntity mob = (LivingEntity) event.getEntity();
        if (!mob.hasData(TotemRegistries.FORM) || Morphs.formOf(mob).isEmpty()) return;
        boolean cursed = mob.hasEffect(TotemRegistries.MORPHED) || mob.hasEffect(TotemRegistries.ZOMBIFIED);
        Morphs.setForm(mob, cursed ? Morphs.formOf(mob).get() : null);
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (!(event.getTarget() instanceof LivingEntity target) || !target.hasData(TotemRegistries.FORM)) return;
        if (!(event.getEntity() instanceof ServerPlayer tracker)) return;
        Morphs.formOf(target).ifPresent(type -> TotemNetwork.sendTo(tracker,
            new MorphSyncPayload(target.getId(), target.getData(TotemRegistries.FORM))));
    }

    /**
     * Undead forms (zombie, skeleton horse, zombie horse) burn in daylight; a zombified player is also
     * hunted by the golems that hunt zombies.
     */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) undeadTick(player);
    }

    /** Sunburn and golems, for a player or a mob that uses totems ({@code MobCurseTicks}). */
    public static void undeadTick(LivingEntity player) {
        if (player.tickCount % ZOMBIE_CHECK_EVERY_TICKS != 0) return;
        EntityType<?> form = Morphs.formOf(player).orElse(null);
        if (form == null || !UNDEAD_FORMS.contains(form)) return;
        if (burnsInSun(player)) player.igniteForSeconds(SUNBURN_SECONDS);
        if (form != EntityType.ZOMBIE) return;
        AABB area = player.getBoundingBox().inflate(GOLEM_RADIUS);
        for (IronGolem golem : player.level().getEntitiesOfClass(IronGolem.class, area, g -> g.getTarget() == null)) {
            golem.setTarget(player);
        }
        for (SnowGolem golem : player.level().getEntitiesOfClass(SnowGolem.class, area, g -> g.getTarget() == null)) {
            golem.setTarget(player);
        }
    }

    /** Vanilla {@code Mob#isSunBurnTick}, minus the random roll (we check once a second). */
    private static boolean burnsInSun(LivingEntity player) {
        if (!player.level().isDay() || player.isSpectator()) return false;
        if (player instanceof Player p && p.isCreative()) return false;
        if (!player.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) return false;
        if (player.isInWaterRainOrBubble() || player.isInPowderSnow || player.wasInPowderSnow) return false;
        if (player.getLightLevelDependentMagicValue() <= 0.5F) return false;
        BlockPos eyes = BlockPos.containing(player.getX(), player.getEyeY(), player.getZ());
        return player.level().canSeeSky(eyes);
    }

}
