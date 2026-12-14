package games.brennan.dungeontotems.morph;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import games.brennan.dungeontotems.DungeonTotems;
import games.brennan.dungeontotems.mixin.NearestAttackableTargetGoalAccessor;
import games.brennan.dungeontotems.mixin.TargetingConditionsAccessor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.ExtraCodecs.TagOrElementLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Whether a monster would hunt a form anyway: a morphed player is left alone by monsters
 * ({@link MorphEvents#ignoresMorphed}) unless the monster naturally attacks that animal.
 *
 * <p>Two sources. A monster's own target goals: each {@code NearestAttackableTargetGoal} whose target class
 * the form's mob belongs to, with the goal's filter run against a stand-in of the form at the player's spot
 * (so a zombie hunts an iron golem but not an adult turtle, and the wither anything not undead). Covers modded
 * monsters built on vanilla ones. And the {@code dungeontotems:natural_prey} data map, for monsters whose hunting
 * is not a plain target goal (the warden, zoglins and piglins think with a brain; a vex copies its evoker; a
 * spider's goal only runs in the dark, when it would also pick a player).</p>
 */
@EventBusSubscriber(modid = DungeonTotems.MOD_ID)
public final class NaturalPrey {

    private static final Logger LOGGER = LogUtils.getLogger();

    /** Stand-ins of each form, one per level, built once; never added to the level. Server thread only. */
    private static final Map<Level, Map<EntityType<?>, Optional<LivingEntity>>> STAND_INS = new HashMap<>();

    private NaturalPrey() {}

    /**
     * The forms one monster hunts: {@code every} form, or those in {@code forms} (ids or {@code #tags}),
     * never those in {@code except}.
     */
    public record Prey(boolean every, List<TagOrElementLocation> forms, List<TagOrElementLocation> except) {

        public static final Codec<Prey> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("every", false).forGetter(Prey::every),
            ExtraCodecs.TAG_OR_ELEMENT_ID.listOf().optionalFieldOf("forms", List.of()).forGetter(Prey::forms),
            ExtraCodecs.TAG_OR_ELEMENT_ID.listOf().optionalFieldOf("except", List.of()).forGetter(Prey::except)
        ).apply(instance, Prey::new));

        /** True if this monster hunts {@code form}; {@code inTag} says whether the form is in a tag. */
        public boolean covers(ResourceLocation form, Predicate<ResourceLocation> inTag) {
            if (matchesAny(except, form, inTag)) return false;
            return every || matchesAny(forms, form, inTag);
        }

        private static boolean matchesAny(List<TagOrElementLocation> entries, ResourceLocation form,
                                          Predicate<ResourceLocation> inTag) {
            for (TagOrElementLocation entry : entries) {
                if (entry.tag() ? inTag.test(entry.id()) : entry.id().equals(form)) return true;
            }
            return false;
        }
    }

    public static final DataMapType<EntityType<?>, Prey> DATA_MAP =
        DataMapType.builder(DungeonTotems.id("natural_prey"), Registries.ENTITY_TYPE, Prey.CODEC).build();

    /** Mod-bus listener, added in {@link DungeonTotems}. */
    public static void register(RegisterDataMapTypesEvent event) {
        event.register(DATA_MAP);
    }

    /** A stand-in holds its level, so the cache would keep every closed world alive; drop them on unload. */
    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof Level level) STAND_INS.remove(level);
    }

    /** True if {@code attacker} would hunt a real {@code form} where {@code player} stands. */
    public static boolean hunts(LivingEntity attacker, LivingEntity player, EntityType<?> form) {
        Prey prey = attacker.getType().builtInRegistryHolder().getData(DATA_MAP);
        if (prey != null && prey.covers(BuiltInRegistries.ENTITY_TYPE.getKey(form),
                tag -> form.is(TagKey.create(Registries.ENTITY_TYPE, tag)))) {
            return true;
        }
        return attacker instanceof Mob mob && attacker instanceof Enemy && targetGoalsHunt(mob, player, form);
    }

    /**
     * True if a goal hunting {@code targetType} would pick a mob of {@code formClass}. Goals that hunt players
     * never count: the player is the one in disguise.
     */
    public static boolean huntsClass(Class<?> targetType, Class<?> formClass) {
        if (Player.class.isAssignableFrom(targetType)) return false;
        return targetType.isAssignableFrom(formClass);
    }

    private static boolean targetGoalsHunt(Mob mob, LivingEntity player, EntityType<?> form) {
        LivingEntity standIn = standIn(mob.level(), form);
        if (standIn == null) return false;
        standIn.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
        for (WrappedGoal wrapped : mob.targetSelector.getAvailableGoals()) {
            // Plain goals only: vanilla's subclasses gate canUse on things a stand-in can't answer (a Johnny
            // vindicator, a shulker's team, a spider's darkness), so those monsters go in the data map.
            if (wrapped.getGoal().getClass() != NearestAttackableTargetGoal.class) continue;
            NearestAttackableTargetGoal<?> goal = (NearestAttackableTargetGoal<?>) wrapped.getGoal();
            NearestAttackableTargetGoalAccessor access = (NearestAttackableTargetGoalAccessor) goal;
            if (!huntsClass(access.dungeontotems$targetType(), standIn.getClass())) continue;
            if (passesFilter(access.dungeontotems$targetConditions(), standIn)) return true;
        }
        return false;
    }

    /** The goal's own filter; one that fails on the stand-in counts as no (the form is left alone). */
    private static boolean passesFilter(@Nullable TargetingConditions conditions, LivingEntity standIn) {
        if (conditions == null) return true;
        Predicate<LivingEntity> selector = ((TargetingConditionsAccessor) conditions).dungeontotems$selector();
        if (selector == null) return true;
        try {
            return selector.test(standIn);
        } catch (Throwable t) {
            return false;
        }
    }

    @Nullable
    private static LivingEntity standIn(Level level, EntityType<?> form) {
        return STAND_INS.computeIfAbsent(level, l -> new HashMap<>())
            .computeIfAbsent(form, type -> create(level, type))
            .orElse(null);
    }

    private static Optional<LivingEntity> create(Level level, EntityType<?> form) {
        try {
            Entity entity = form.create(level);
            return entity instanceof LivingEntity living ? Optional.of(living) : Optional.empty();
        } catch (Throwable t) {
            LOGGER.warn("Couldn't build a stand-in {} for natural prey", BuiltInRegistries.ENTITY_TYPE.getKey(form), t);
            return Optional.empty();
        }
    }
}
