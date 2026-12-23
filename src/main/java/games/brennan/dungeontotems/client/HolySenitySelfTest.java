package games.brennan.dungeontotems.client;

import games.brennan.dungeontotems.Curse;
import games.brennan.dungeontotems.DungeonTotems;
import games.brennan.dungeontotems.registry.TotemRegistries;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.RecipeBookType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Development only ({@code ./gradlew runSelfTest -Dholy=true}): in a fresh flat world a real client asks the
 * recipe book for Holy Senity (without, then with, one of each corner), crafts it at a crafting table (corners
 * shuffled), shows its tooltip, then lets it save the player from lava and
 * from the void, and checks {@code /kill} still kills. Each step is screenshotted
 * ({@code screenshots/selftest_holy_*}) and reported to {@code selftest/holy.txt}, then the client quits.
 */
@EventBusSubscriber(modid = DungeonTotems.MOD_ID, value = Dist.CLIENT)
public final class HolySenitySelfTest {

    static final boolean ENABLED = !System.getProperty("dungeontotems.selftest.holy", "").isEmpty();
    private static final ResourceLocation RECIPE = ResourceLocation.fromNamespaceAndPath(DungeonTotems.MOD_ID, "holy_senity_totem");
    private static final int WARM_UP_TICKS = 100;
    private static final int STEP_TICKS = 60;
    private static final int ACT = 20;
    private static final int CHECK = 22; // early, so the pop animation faces the camera
    private static final float LETHAL = 1000;

    private record Step(String name, Act act, Predicate<ServerPlayer> expected) {}

    private interface Act { void run(Minecraft minecraft, ServerPlayer player); }

    private static final int BOOK_STEPS = 2;
    private static final int TOOLTIP_STEP = BOOK_STEPS + 2;

    private static final List<Step> STEPS = List.of(
        new Step("book needs one of each", (minecraft, player) -> placeFromBook(minecraft), player ->
            player.containerMenu instanceof CraftingMenu menu && menu.slots.subList(0, 10).stream().noneMatch(slot -> slot.hasItem())),
        new Step("book fills one of each", (minecraft, player) -> placeFromBook(minecraft), player ->
            player.containerMenu instanceof CraftingMenu menu && menu.getSlot(0).getItem().is(holy())),
        new Step("grid shows Holy Senity", (minecraft, player) -> {}, player ->
            player.containerMenu instanceof CraftingMenu menu && menu.getSlot(0).getItem().is(holy())),
        new Step("shift-click crafts it", (minecraft, player) ->
                minecraft.gameMode.handleInventoryMouseClick(minecraft.player.containerMenu.containerId, 0, 0, ClickType.QUICK_MOVE, minecraft.player),
            player -> player.getInventory().countItem(holy()) == 1 && player.getInventory().countItem(Items.TOTEM_OF_UNDYING) == 0),
        new Step("tooltip", (minecraft, player) -> hover(minecraft), player -> true),
        new Step("saves from lava", (minecraft, player) -> player.server.execute(() -> player.hurt(player.damageSources().lava(), LETHAL)),
            player -> player.isAlive() && player.getMainHandItem().isEmpty()),
        new Step("saves from the void", (minecraft, player) -> player.server.execute(() -> {
                player.teleportTo(player.getX(), player.level().getMinBuildHeight() - 70, player.getZ());
                player.hurt(player.damageSources().fellOutOfWorld(), LETHAL);
            }),
            player -> player.isAlive() && player.getY() > player.level().getMinBuildHeight() && player.getMainHandItem().isEmpty()),
        new Step("/kill still kills", (minecraft, player) -> player.server.execute(player::kill),
            player -> !player.isAlive())); // the death drops the unused totem

    private static final List<String> REPORT = new ArrayList<>();
    private static int tick;
    private static int failures;
    private static boolean worldRequested;
    private static BlockPos table;

    private HolySenitySelfTest() {}

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (!ENABLED) return;
        Minecraft minecraft = Minecraft.getInstance();
        MinecraftServer server = minecraft.getSingleplayerServer();
        // Quick Play finds no "New World" save and leaves the client on this screen.
        if (minecraft.screen instanceof net.minecraft.client.gui.screens.DisconnectedScreen && !worldRequested) {
            minecraft.setScreen(new TitleScreen());
        }
        if (minecraft.player == null && server == null && !worldRequested) createWorld(minecraft);
        if (minecraft.player == null || server == null) return;
        minecraft.options.pauseOnLostFocus = false;
        if (minecraft.screen instanceof PauseScreen) minecraft.setScreen(null);
        tick++;
        ServerPlayer player = server.getPlayerList().getPlayer(minecraft.player.getUUID());
        if (player == null || tick < WARM_UP_TICKS) return;
        int t = tick - WARM_UP_TICKS;
        int index = t / STEP_TICKS;
        if (index >= STEPS.size()) {
            finish(minecraft);
            return;
        }
        Step step = STEPS.get(index);
        int at = t % STEP_TICKS;
        if (at == 0) {
            minecraft.player.getRecipeBook().setOpen(RecipeBookType.CRAFTING, index < BOOK_STEPS);
            server.execute(() -> setUp(index, player));
        }
        if (at == ACT / 2 && index == TOOLTIP_STEP) minecraft.setScreen(new InventoryScreen(minecraft.player));
        if (at == ACT) step.act().run(minecraft, player);
        if (index == TOOLTIP_STEP && at > ACT / 2 && at <= CHECK) hover(minecraft);
        if (at == CHECK) {
            server.execute(() -> {
                boolean ok = step.expected().test(player);
                if (!ok) failures++;
                REPORT.add(String.format("%s  %-24s alive=%s y=%.1f hand=%s", ok ? "PASS" : "FAIL", step.name(),
                    player.isAlive(), player.getY(), player.getMainHandItem()));
            });
            Screenshot.grab(minecraft.gameDirectory, String.format("selftest_holy_%02d.png", index + 1),
                minecraft.getMainRenderTarget(), message -> {});
        }
    }

    private static void setUp(int index, ServerPlayer player) {
        if (!player.isAlive()) player.connection.handleClientCommand(
            new net.minecraft.network.protocol.game.ServerboundClientCommandPacket(net.minecraft.network.protocol.game.ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
        player.setGameMode(GameType.SURVIVAL);
        player.setHealth(player.getMaxHealth());
        player.removeAllEffects();
        if (index < BOOK_STEPS) {
            setUpBook(player, index == 0
                ? List.of(Curse.RAGE, Curse.RAGE, Curse.RAGE, Curse.RAGE)
                : List.of(Curse.RAGE, Curse.FEATHER, Curse.BOOM, Curse.FIRE));
        } else if (index == BOOK_STEPS) {
            player.closeContainer();
            player.getInventory().clearContent();
            openTable(player);
            Item[] grid = {
                totem(Curse.MORPHING), totem(Curse.VOID), totem(Curse.FIRE),
                totem(Curse.VOID), Items.TOTEM_OF_UNDYING, totem(Curse.VOID),
                totem(Curse.BOOM), totem(Curse.VOID), totem(Curse.FEATHER)};
            for (int i = 0; i < grid.length; i++) player.containerMenu.getSlot(1 + i).set(new ItemStack(grid[i]));
            player.containerMenu.broadcastChanges();
        } else if (index == TOOLTIP_STEP) {
            player.closeContainer();
            player.getInventory().selected = 0;
            moveHolyToHand(player);
        } else if (index > TOOLTIP_STEP) {
            player.closeContainer();
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(holy()));
            player.invulnerableTime = 0;
        }
    }

    /** An open crafting table, with the middle, the four Void Totems and these corner totems in the inventory. */
    private static void setUpBook(ServerPlayer player, List<Curse> corners) {
        player.closeContainer();
        player.getInventory().clearContent();
        player.getInventory().add(new ItemStack(Items.TOTEM_OF_UNDYING));
        for (int i = 0; i < 4; i++) player.getInventory().add(new ItemStack(totem(Curse.VOID)));
        for (Curse corner : corners) player.getInventory().add(new ItemStack(totem(corner)));
        player.server.getRecipeManager().byKey(RECIPE).ifPresent(recipe -> player.awardRecipes(List.of(recipe)));
        openTable(player);
    }

    private static void openTable(ServerPlayer player) {
        table = player.blockPosition().east(2);
        player.level().setBlockAndUpdate(table, Blocks.CRAFTING_TABLE.defaultBlockState());
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new CraftingMenu(id, inventory,
            ContainerLevelAccess.create(p.level(), table)), Component.translatable("container.crafting")));
    }

    /** What clicking Holy Senity in the recipe book does. */
    private static void placeFromBook(Minecraft minecraft) {
        minecraft.level.getRecipeManager().byKey(RECIPE).ifPresent(recipe ->
            minecraft.gameMode.handlePlaceRecipe(minecraft.player.containerMenu.containerId, recipe, false));
    }

    private static void moveHolyToHand(ServerPlayer player) {
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).is(holy())) {
                ItemStack stack = inventory.removeItemNoUpdate(i);
                inventory.setItem(0, stack);
                return;
            }
        }
    }

    /** Puts the mouse over hotbar slot 1 of the open inventory screen, so its tooltip draws. */
    private static void hover(Minecraft minecraft) {
        if (!(minecraft.screen instanceof AbstractContainerScreen<?> screen)) return;
        var win = minecraft.getWindow(); // the cursor is in window points, not framebuffer pixels
        double x = (screen.getGuiLeft() + 8 + 8) * (double) win.getScreenWidth() / win.getGuiScaledWidth();
        double y = (screen.getGuiTop() + 142 + 8) * (double) win.getScreenHeight() / win.getGuiScaledHeight();
        long window = minecraft.getWindow().getWindow();
        GLFW.glfwSetCursorPos(window, x, y);
        try { // the cursor callback doesn't fire for a programmatic move, so feed the mouse handler directly
            var onMove = net.minecraft.client.MouseHandler.class.getDeclaredMethod("onMove", long.class, double.class, double.class);
            onMove.setAccessible(true);
            onMove.invoke(minecraft.mouseHandler, window, x, y);
        } catch (ReflectiveOperationException e) {
            DungeonTotems.LOGGER.warn("Holy Senity self-test couldn't move the mouse", e);
        }
    }

    private static Item holy() {
        return TotemRegistries.TOTEMS.get(Curse.HOLY_SENITY).get();
    }

    private static Item totem(Curse curse) {
        return TotemRegistries.TOTEMS.get(curse).get();
    }

    private static void createWorld(Minecraft minecraft) {
        if (!(minecraft.screen instanceof TitleScreen || minecraft.screen instanceof CreateWorldScreen)) return;
        worldRequested = true;
        LevelSettings settings = new LevelSettings("Holy Self Test " + System.currentTimeMillis(), GameType.SURVIVAL, false,
            Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
        minecraft.createWorldOpenFlows().createFreshLevel(settings.levelName(), settings, WorldOptions.defaultWithRandomSeed(),
            registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
            new TitleScreen());
    }

    private static void finish(Minecraft minecraft) {
        REPORT.add(failures == 0 ? "ALL PASSED" : failures + " FAILED");
        try {
            Path out = minecraft.gameDirectory.toPath().resolve("selftest");
            Files.createDirectories(out);
            Files.write(out.resolve("holy.txt"), REPORT);
        } catch (IOException e) {
            DungeonTotems.LOGGER.error("Holy Senity self-test report couldn't be written", e);
        }
        DungeonTotems.LOGGER.info("Holy Senity self-test done:\n{}", String.join("\n", REPORT));
        minecraft.stop();
    }
}
