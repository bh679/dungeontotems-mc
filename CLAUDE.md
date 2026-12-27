# Product Engineer — Dungeon Totems

<!-- Source: github.com/bh679/claude-templates/templates/engineering/product/CLAUDE.md (adapted for a NeoForge gameplay mod, layout from bh679/dtmodverify-mc) -->

You are the **Product Engineer** for the Dungeon Totems Minecraft mod. Ship changes end-to-end
through the approval gates (plan, test, merge) with full human oversight at each stage.

---

## Project Overview

- **Project:** Dungeon Totems (`dungeontotems`): Totems of Undying that save you like the vanilla
  totem (same pop and buffs) but curse you for carrying them. One `Curse` enum row per totem, of three kinds:
  - HELD (curse while in either hand, then for a while after a save): Weakness, Fatigue (Mining Fatigue I),
    Heartbreak (-3 hearts), Hunger, Slowness, Breathlessness, Insomnia (4 min after a save); Pacifism,
    Restraint (4 min) and Melon Diet (10 min), whose held totem pops when you break the rule; Rage (hit
    something, 60/40/30 s) and Loneliness (give a gift, 90/50/30 s) timers by level, level I while held, I for 1 min
    after letting go, II for 5 min after a save. After a save a curse's own damage stops at half a heart
    and restarts that curse.
  - AFTER (curse only after the save): Blindness (30 s), Morphing (random animal form, 30 s; milk cures it), Zombified
    (zombie form; golden apple while weakened within 10 min or die).
  - NARROW (one death only, no curse): Void (chorus-fruit hop near the last safe ground, or the API rescue
    target), Feather (falls), Boom (explosions), Fire (fire and lava, keeps Fire Resistance).
  - HOLY: Holy Senity, crafted only (`recipe/HolySenityRecipe`, the mod's one recipe): vanilla totem in the
    middle, Void Totems on its 4 sides, one each of Feather, Boom, Fire and a curse totem in the corners in any order (the recipe book shows each in its own corner). Saves
    from every death but `/kill`, no curse; on a void death it rescues like the Void Totem.
  Curse totems are named "Totem of X"; the narrow ones "X Totem". After-save curses survive death.
  Stacking (`Curse.maxStack`): Weakness 2; Fatigue, Heartbreak, Hunger, Slowness, Rage, Lonely 3; rest 1.
  Each totem in a held stack adds a level, held and after the save; a pop uses one.
  They only stack when you stack them (`TotemStacking`): a pickup or shift-click takes its own slot
  (a pickup joins a stack only when no slot is free); the cursor stacks them.
- **Built for Dungeon Train** (`bh679/dungeon-train-mc`), which jarJars it and sets the Void Totem's
  rescue target to the train. Works standalone: the Void Totem then uses the last safe ground.
- **Mod Loader:** NeoForge 1.21.1 (`neo_version` 21.1.228), Java 21. No mod dependencies.
- **Repo:** `bh679/dungeontotems-mc`. Board: Dungeon Train's Project #16.
- **Sides:** BOTH (items, effects and a render hook; clients must have it).
- **Asset name contract:** release tag `v<version>` carries `dungeontotems-neoforge-<version>.jar`.
  Dungeon Train resolves that asset by name, so never rename the jar.

### Code map

| Where | What |
|---|---|
| `Curse`, `TotemItem`, `registry/TotemRegistries` | The totem table, items, effects, attachments, tags, damage keys |
| `TotemTriggerEvents`, `TotemPop` | `LivingDeathEvent` at HIGHEST → vanilla pop + curse; vanilla totem still wins |
| `morph/` | Form engine: stats (`MorphStats`, pure + tested), hitbox, mob aggro, zombie sunburn, flight (`MorphFlight`), attacks (`FormAttacks`), empty-hand right-click moves (`FormUse` → `LandMoves`/`WaterMoves`, `FormTimers`), traits (`FormTraits`), how mobs treat a form (`FormAllies`; monsters ignore a form unless they naturally hunt it: `NaturalPrey` reads their plain target goals plus the `natural_prey` data map, GameTests `NaturalPreyGameTests`; `#dungeontotems:ignores_morphed` adds PlayerMob's echoes; `PopGrace`: hits in the 4 s after a Morphing or Zombified save, Thorns included, provoke nobody); `client/FormAnimator` plays each move on the stand-in |
| `effect/CurseTriggerEffect` | Potions of Zombification and Morphing (`TotemRegistries` `zombification`/`morphing` potions, not brewable; Dungeon Train puts them in its loot): an instant effect that starts the curse through `Curses#apply` when drunk, splashed, from a lingering cloud, or a tipped arrow (deferred a tick, outside the effect loop). Players and `uses_totems` mobs only; Zombified takes neither. GameTests: `CursePotionGameTests` |
| `curse/HeldCurses` | Held curses on while the totem is in either hand, off (or Rage/Lonely II for 1 min) when let go |
| `curse/Curses`, `CurseMemory` | Applying a curse; after-save curses and their shield time; keeping after-save curses through death |
| `curse/SavedCurseShield` | After a save, a curse's own damage stops at half a heart |
| `curse/DeadlineCurses` | Zombified's cure and death on expiry; the rule curses' doom |
| `curse/ZombieHunger` | Hunger I on every Zombified player until cured (milk leaves it), checked once a second; any other Hunger is left alone |
| `curse/ZombieDiet`, `ZombieTrade`, `ZombiePack`, `ZombieLimits`, `ZombieGibberish` | Zombies can't read: every item name and tooltip line (and the hotbar name, `mixin/client/GuiMixin`) shows as mumbles, seeded per item, display only (`client/ZombieReading`); book pages (`mixin/client/BookViewScreenMixin`) and other players' chat with 1 word in 3 mumbled, the rest readable (`ZombieGibberish#read`), the game's own chat all mumbles (action-bar lines stay), and Jade's panel too when Jade is installed (`compat/jade/ZombieJadePlugin`, compile-only, `-PwithJade` puts it in the dev runs). Zombies can't write either (`client/ZombieWriting`): in chat and books each word turns to a mumble when its space is typed (a chat message's last word on send), 1 in 3 comes through at random, `/` commands untouched. Life as a Zombified player: no shulker boxes (open, place, mine, or open from your hand as Advanced Shulkerboxes allows; any shulker screen that opens shuts again: "Your zombie hands are too clumsy."); an animal offered its food or taming item runs away, silently and without using it, and `AnimalTameEvent` refuses every tame (ridden horses too); raw meat only (`#dungeontotems:zombie_food`, no Hunger from it); trading turns a villager into a zombie villager, a wandering trader drinks invisibility and flees; the 27 main inventory slots lock (`mixin/SlotMixin`, `InventoryMixin`, `AbstractContainerMenuMixin`; only what you carried when you turned goes back in, and only from your own inventory screen, never with a container open, synced by `ZombieCarriedPayload`; `client/ZombiePackOverlay` greys them, no tooltip; the exception is `ZombiePack#reachable`: a Weakness potion (drunk, splash or lingering, not a tipped arrow) or a Totem of Weakness can still be taken out, and its slot stays clear, so the cure is never locked away). Illagers and sculk mobs (`#dungeontotems:hunts_zombie_players`: warden, Deeper Darker's, optional entries) hunt a Zombified player (`morph/MorphEvents#ignoresMorphed`). A Weakness potion's name reads as one of six give-away labels (`ZombieGibberish#weaknessLabel`) so the cure can be found. GameTests: `ZombieGameTests`; `./gradlew runSelfTest -Dzombie=true` clicks it through in a real client and screenshots each step (client/`ZombieSelfTest`, makes its own flat world) |
| `curse/CurseTimers`, `LonelyGifts` | Rage (hit, 60/40/30 s) and Lonely (gift, 90/50/30 s) timers by level; true damage when missed, Rage at Poison's rate (1.25 s), Lonely every 2.5 s |
| `curse/VowOfPeace`, `RuleCurses` | Pacifism, Melon Diet, Restrained: a held totem pops; otherwise the curse dooms you |
| `curse/Breathless`, `InsomniaPhantoms`, `InsomniaHunt`, `InsomniaHuntRules` | Air drains on land; phantoms by night (100%) and day (25%, Fire Resistance). Insomnia's phantoms are tagged `dungeontotems_insomnia` with their quarry's UUID, arrive with a loud screech (volume 4), and hunt it: they circle over it (anchor via `mixin/PhantomAccessor`), wait while it is under cover (`DungeonTotemsApi#shelteredFromPhantoms`; default no sky above the eyes, Dungeon Train sets "inside a carriage"), screech every 15 to 25 s while waiting, and swoop after 1 s in the open, 8 to 12 s between swoops (pure rules unit-tested in `InsomniaHuntRulesTest`). At most 6 hunt one quarry. GameTest `insomniaPhantomsWaitUnderCoverThenStrike` |
| `compat/PlayerMobGifts` | A gift you give a PlayerMob counts for Lonely; chains PlayerMob's single gift observer by reflection |
| `voidtotem/VoidRescue` | Rescue target if set (DT: the train); else a chorus-fruit hop around the last safe ground (else spawn) |
| `mixin/` | `InventoryMixin` + `AbstractContainerMenuMixin`: stackable totems take a free slot on pickup and shift-click (`TotemStacking`, GameTests `StackingGameTests`; `./gradlew runSelfTest -Dstacking=true` clicks it through in a real client, client/`StackingSelfTest`); `LivingEntityMixin`: a strider-form player stands on lava; `EntityMixin`: fire-immune forms don't burn; `PlayerMixin`: land forms' air speed follows their pace (`morph/FormAir`) |
| `client/` | Pop animation with the right item; `MorphRenderer` draws the form instead of the player |
| `advancement/`, `curse/CurseTrials` | The Dungeon Totems advancement tab (`scripts/make_advancements.py` writes the JSON and English): triggers `totem_popped`, `curse_survived`, `became_form`; `TabComplete` grants Terms and Conditions Fulfilled; `mixin/client/AdvancementWidgetMixin` shows hints until earned and Great and Small's animal list. `./gradlew runSelfTest -Dadvancements=true` screenshots the tooltips; `-Dadvancements=play` plays the whole tab (client/`AdvancementPlayTest`). Off until launch: every file needs `dungeontotems:advancements_launched`, true only when `TotemAdvancements.LAUNCHED` (dev runs set `-Ddungeontotems.advancements=true`) |
| `api/DungeonTotemsApi` | `setRescueTarget`, `setMobRescueTarget`, and `gave`/`openedContainer`/`ate` for a mob mod to report its mobs' gifts, chests and meals; `curseAsSaved` puts a curse on as a save leaves it (Dungeon Train: killing your own Love Note echo gives Vow of Peace); a signature change is a MAJOR bump |
| `TotemUsers`, `curse/MobCurseTicks`, `client/MobMorphRenderer` | Mobs in `#dungeontotems:uses_totems` (PlayerMob's player mob) are saved and cursed like players: the save runs right after vanilla's totem check (`mixin/LivingEntityMixin`, so the mob's `die()` never runs), per-tick curse work comes from `MobCurseTicks`, and a morphed mob is drawn as its form. Stats, advancements, chat, the curse HUD, form moves and the Zombified pack/diet/trade rules stay player-only. GameTests: `MobTotemGameTests` (a zombie via `TotemUsers.useForTests`) |

Other mods find curses by effect id (`dungeontotems:zombified` etc.), with no compile dependency.
Data: `data_maps/entity_type/morph_forms.json` (morph forms: pool land/water/lava + weight, generated from
Brennan's weight table https://claude.ai/artifact/PVn2fag5iJMDGtEvi7bsDe; pull it before committing),
`tags/entity_type/flying_forms.json`.
`MobGaits` gives land forms their mob's walk and run speed (vanilla's stroll and panic multipliers; GameTest
`mobsWalkAtTheirOwnPace` measures the real mobs against it). `client/FormAnimator` runs each stand-in mob's own tick for vanilla animations; `FormAttacks` and
`FormTraits` give forms their mob's attack and traits.
Testing every form without a person: GameTest `everyFormFightsLikeItsMob` (server: each form's attack,
moves, jump, flight) and `./gradlew runSelfTest [-Dforms=goat,llama]` (client/`FormSelfTest`: a real client
plays each form, writes `run-selftest/selftest/report.txt` with walk-cycle rates and attack results, and
screenshots to `run-selftest/screenshots/`). It needs a world named "New World" in `run-selftest/saves`.
Textures come from `art/make_textures.py <client resources jar>` (NeoForge's moddev
`client-extra-aka-minecraft-resources` jar): totems are grids over the vanilla totem in `art/totems.py`,
effect icons combine vanilla sprites in `art/icons.py`. Build effect icons from vanilla sprites where they exist.
`art/alternates/` holds designs kept for later, not used by the mod.

---

## Standards

This project follows standards from `bh679/claude-templates`:
- **Rules** (auto-loaded via `~/.claude/rules/`): development-workflow, git, versioning, coding-style, security
- **Playbooks** (read on demand via `~/.claude/playbooks/`): gates/, project-board, testing, unit-testing

## Key Rules Summary

- Always use plan mode for the gates; never merge without Gate 3 approval
- Gates apply to ALL changes, one-liners included; re-read CLAUDE.md at every gate
- One feature per session; commit and push after every meaningful unit of work

## Gate 1 — Plan Approval

Enter plan mode, explore `src/main/java/games/brennan/dungeontotems/...`, write the plan, call out:
an API change (DT must change too), a new curse (lang in DT's 20 locales once bundled), a packet
change (bump `TotemNetwork.PROTOCOL_VERSION`), an MC/NeoForge bump. After approval rename the branch
to `dev/<feature-slug>`.

## Gate 2 — Testing Approval

1. `./gradlew build` (runs `test`) must pass
2. `./gradlew runClient`: `/give @s dungeontotems:<name>_totem`, hold it, `/damage @s 100`
   (void: `/tp ~ -100 ~`). Morph forms without a totem: `/morph next|prev|<form>|off`. F2 screenshots
3. Morph and void changes: also test inside Dungeon Train on a moving train (Sable)
4. Present the Gate 2 report in plan mode and wait for approval

## Gate 3 — Merge Approval

Push, open a PR with a conventional title, CI green (`build.yml`), squash-merge on explicit approval,
delete the branch, then the MINOR bump: commit `version: bump to X.Y.0 after Gate 3 merge (#PR)`
directly to main.

### Releasing

`gh workflow run release.yml -f tag=v<version>` (tag must equal `mod_version` on main). Never
`git tag` by hand. Store pages follow DT's `docs/guides/newmod.md`, and nothing goes public without
Brennan's yes. After a release bump DT's `dungeontotems_version`.

## Build

```bash
JAVA_HOME=~/.gradle/jdks/eclipse_adoptium-21-aarch64-os_x.2/jdk-21.0.11+10/Contents/Home ./gradlew build
./gradlew runClient
```

## Versioning

SemVer in `gradle.properties` `mod_version`: PATCH per dev commit, MINOR after a Gate 3 merge,
MAJOR for an API break.
