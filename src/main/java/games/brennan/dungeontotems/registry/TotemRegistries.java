package games.brennan.dungeontotems.registry;

import com.mojang.serialization.Codec;
import games.brennan.dungeontotems.DungeonTotems;
import games.brennan.dungeontotems.Curse;
import games.brennan.dungeontotems.TotemItem;
import games.brennan.dungeontotems.advancement.TotemAdvancements;
import games.brennan.dungeontotems.advancement.TotemTriggers;
import games.brennan.dungeontotems.effect.CurseEffect;
import games.brennan.dungeontotems.effect.CurseTriggerEffect;
import games.brennan.dungeontotems.effect.HeartbreakEffect;
import games.brennan.dungeontotems.recipe.HolySenityRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Every registry entry, tag and key the mod owns. */
public final class TotemRegistries {

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(DungeonTotems.MOD_ID);
    private static final DeferredRegister<MobEffect> EFFECTS =
        DeferredRegister.create(Registries.MOB_EFFECT, DungeonTotems.MOD_ID);
    private static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
        DeferredRegister.create(Registries.RECIPE_SERIALIZER, DungeonTotems.MOD_ID);
    /** Holy Senity's recipe: shaped, with one of each corner totem (see {@code recipe/HolySenityRecipe}). */
    public static final DeferredHolder<RecipeSerializer<?>, HolySenityRecipe.Serializer> HOLY_SENITY_RECIPE =
        RECIPE_SERIALIZERS.register("holy_senity", () -> HolySenityRecipe.Serializer.INSTANCE);
    private static final DeferredRegister<Potion> POTIONS =
        DeferredRegister.create(Registries.POTION, DungeonTotems.MOD_ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
        DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, DungeonTotems.MOD_ID);

    /** Three fewer hearts per level, never below half a heart (see {@link HeartbreakEffect}). */
    public static final DeferredHolder<MobEffect, MobEffect> HEARTBREAK = EFFECTS.register("heartbreak",
        () -> new HeartbreakEffect(0xB0213A));

    /** You are a random animal while it lasts (see {@code morph/}). Milk cures it; another totem's pop doesn't. */
    public static final DeferredHolder<MobEffect, MobEffect> MORPHED = EFFECTS.register("morphed",
        () -> new CurseEffect(MobEffectCategory.HARMFUL, 0x7A5CC8, true));

    /**
     * You are a zombie until you eat a golden apple while weakened, or die when it
     * runs out. Milk does not cure it. Other mods find it by id ({@code dungeontotems:zombified}).
     */
    public static final DeferredHolder<MobEffect, MobEffect> ZOMBIFIED = EFFECTS.register("zombified",
        () -> new CurseEffect(MobEffectCategory.HARMFUL, 0x3E6B2F, false));

    /** Instant: starts the Zombified curse, as a Totem of Zombification's save does (see {@link CurseTriggerEffect}). */
    public static final DeferredHolder<MobEffect, MobEffect> ZOMBIFICATION = EFFECTS.register("zombification",
        () -> new CurseTriggerEffect(() -> Curse.ZOMBIFIED, 0x3E6B2F));

    /** Instant: starts the Morphed curse, as a Totem of Morphing's save does (see {@link CurseTriggerEffect}). */
    public static final DeferredHolder<MobEffect, MobEffect> MORPHING = EFFECTS.register("morphing",
        () -> new CurseTriggerEffect(() -> Curse.MORPHING, 0x7A5CC8));

    /** Potion of Zombification (and its splash, lingering and arrow forms, which vanilla makes from it). Not brewable. */
    public static final DeferredHolder<Potion, Potion> ZOMBIFICATION_POTION = POTIONS.register("zombification",
        () -> new Potion("zombification", new MobEffectInstance(ZOMBIFICATION, 1)));

    /** Potion of Morphing, likewise. Not brewable. */
    public static final DeferredHolder<Potion, Potion> MORPHING_POTION = POTIONS.register("morphing",
        () -> new Potion("morphing", new MobEffectInstance(MORPHING, 1)));

    /** Hit something within the timer, or take damage until you do (see {@code curse/CurseTimers}). */
    public static final DeferredHolder<MobEffect, MobEffect> RAGE = EFFECTS.register("rage",
        () -> new CurseEffect(MobEffectCategory.HARMFUL, 0x8B0000, false));

    /** Give a gift within the timer, or take damage until you do (see {@code curse/CurseTimers}). */
    public static final DeferredHolder<MobEffect, MobEffect> LONELY = EFFECTS.register("lonely",
        () -> new CurseEffect(MobEffectCategory.HARMFUL, 0xE68C9C, false));

    /** Hurt anything and it costs you (see {@code curse/VowOfPeace}). Milk does not lift it. */
    public static final DeferredHolder<MobEffect, MobEffect> VOW_OF_PEACE = EFFECTS.register("vow_of_peace",
        () -> new CurseEffect(MobEffectCategory.HARMFUL, 0xE4E4EC, false));

    /** Eat anything but melon and it costs you (see {@code curse/RuleCurses}). */
    public static final DeferredHolder<MobEffect, MobEffect> MELON_DIET = EFFECTS.register("melon_diet",
        () -> new CurseEffect(MobEffectCategory.HARMFUL, 0x62A236, false));

    /** Open a chest, barrel or ender chest and it costs you (see {@code curse/RuleCurses}). */
    public static final DeferredHolder<MobEffect, MobEffect> RESTRAINED = EFFECTS.register("restrained",
        () -> new CurseEffect(MobEffectCategory.HARMFUL, 0x8A6A3A, false));

    /** You lose air even out of water, and drown on land (see {@code curse/Breathless}). */
    public static final DeferredHolder<MobEffect, MobEffect> BREATHLESS = EFFECTS.register("breathless",
        () -> new CurseEffect(MobEffectCategory.HARMFUL, 0x56B8FF, false));

    /** Phantoms come for you, by day as well as night (see {@code curse/InsomniaPhantoms}). */
    public static final DeferredHolder<MobEffect, MobEffect> INSOMNIA = EFFECTS.register("insomnia",
        () -> new CurseEffect(MobEffectCategory.HARMFUL, 0x2C3664, false));

    /** The entity type a player is shown and played as, by id; empty for their own body. */
    public static final Supplier<AttachmentType<String>> FORM = ATTACHMENTS.register("form",
        () -> AttachmentType.builder(() -> "").serialize(Codec.STRING).build());

    /** Game time each curse's after-save protection ends (by Curse name); see {@code curse/SavedCurseShield}. */
    public static final Supplier<AttachmentType<Map<String, Long>>> SAVED_UNTIL = ATTACHMENTS.register("saved_until",
        () -> AttachmentType.<Map<String, Long>>builder(() -> Map.of())
            .serialize(Codec.unboundedMap(Codec.STRING, Codec.LONG)).build());

    /** Game time until which your hits provoke nobody, after a totem changed your form; see {@code morph/PopGrace}. Not saved. */
    public static final Supplier<AttachmentType<Long>> POP_GRACE_UNTIL = ATTACHMENTS.register("pop_grace_until",
        () -> AttachmentType.builder(() -> 0L).build());

    /** Game time of your last hit, for Rage. */
    public static final Supplier<AttachmentType<Long>> LAST_HIT = ATTACHMENTS.register("last_hit",
        () -> AttachmentType.builder(() -> 0L).serialize(Codec.LONG).build());

    /** Game time of your last gift, for Lonely. */
    public static final Supplier<AttachmentType<Long>> LAST_GIFT = ATTACHMENTS.register("last_gift",
        () -> AttachmentType.builder(() -> 0L).serialize(Codec.LONG).build());

    /** Curses popped since you last died, still running (see {@code curse/CurseTrials}). */
    public static final Supplier<AttachmentType<List<String>>> CURSE_TRIALS = ATTACHMENTS.register("curse_trials",
        () -> AttachmentType.<List<String>>builder(() -> List.of()).serialize(Codec.STRING.listOf()).build());

    /**
     * What you had in your hotbar and offhand when you were Zombified, one of each; only those may go into
     * your locked pack (see {@code curse/ZombiePack}). Not kept through death, which ends the curse.
     */
    public static final Supplier<AttachmentType<List<ItemStack>>> ZOMBIE_CARRIED = ATTACHMENTS.register("zombie_carried",
        () -> AttachmentType.<List<ItemStack>>builder(() -> List.of()).serialize(ItemStack.CODEC.listOf()).build());

    public static final Map<Curse, DeferredItem<TotemItem>> TOTEMS = registerTotems();

    /** Mobs that hunt a Zombified player as they would anyone (sculk: the warden, Deeper Darker's mobs). */
    public static final TagKey<EntityType<?>> HUNTS_ZOMBIE_PLAYERS =
        TagKey.create(Registries.ENTITY_TYPE, DungeonTotems.id("hunts_zombie_players"));

    /** Mobs that leave a morphed player alone as monsters do, though not monsters (PlayerMob's echoes); see {@code MorphEvents}. */
    public static final TagKey<EntityType<?>> IGNORES_MORPHED =
        TagKey.create(Registries.ENTITY_TYPE, DungeonTotems.id("ignores_morphed"));

    /** Mobs Dungeon Totems save and curse as they do players (PlayerMob's player mobs); see {@code TotemUsers}. */
    public static final TagKey<EntityType<?>> USES_TOTEMS =
        TagKey.create(Registries.ENTITY_TYPE, DungeonTotems.id("uses_totems"));

    /** Forms that fly: always airborne, no walking or jumping (see {@code morph/MorphFlight}). */
    public static final TagKey<EntityType<?>> FLYING_FORMS =
        TagKey.create(Registries.ENTITY_TYPE, DungeonTotems.id("flying_forms"));

    public static final ResourceKey<DamageType> RAGE_FAILED =
        ResourceKey.create(Registries.DAMAGE_TYPE, DungeonTotems.id("rage_failed"));
    public static final ResourceKey<DamageType> LONELINESS =
        ResourceKey.create(Registries.DAMAGE_TYPE, DungeonTotems.id("loneliness"));
    public static final ResourceKey<DamageType> BROKEN_VOW =
        ResourceKey.create(Registries.DAMAGE_TYPE, DungeonTotems.id("broken_vow"));
    public static final ResourceKey<DamageType> BROKEN_DIET =
        ResourceKey.create(Registries.DAMAGE_TYPE, DungeonTotems.id("broken_diet"));
    public static final ResourceKey<DamageType> BROKEN_RESTRAINT =
        ResourceKey.create(Registries.DAMAGE_TYPE, DungeonTotems.id("broken_restraint"));
    public static final ResourceKey<DamageType> SUFFOCATION =
        ResourceKey.create(Registries.DAMAGE_TYPE, DungeonTotems.id("breathless"));
    /** A bee-form player who stung and didn't turn back in time. */
    public static final ResourceKey<DamageType> LOST_STINGER =
        ResourceKey.create(Registries.DAMAGE_TYPE, DungeonTotems.id("lost_stinger"));

    private TotemRegistries() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        EFFECTS.register(modBus);
        POTIONS.register(modBus);
        RECIPE_SERIALIZERS.register(modBus);
        ATTACHMENTS.register(modBus);
        TotemTriggers.register(modBus);
        TotemAdvancements.register(modBus);
        modBus.addListener(TotemRegistries::addToCreativeTab);
    }

    private static Map<Curse, DeferredItem<TotemItem>> registerTotems() {
        Map<Curse, DeferredItem<TotemItem>> totems = new EnumMap<>(Curse.class);
        for (Curse curse : Curse.values()) {
            totems.put(curse, ITEMS.register(curse.itemName(),
                () -> new TotemItem(curse, new Item.Properties().stacksTo(curse.maxStack())
                    .rarity(curse.isHoly() ? Rarity.EPIC : Rarity.UNCOMMON))));
        }
        return Map.copyOf(totems);
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() != CreativeModeTabs.COMBAT) return;
        for (Curse curse : Curse.values()) {
            event.accept(TOTEMS.get(curse));
        }
    }
}
