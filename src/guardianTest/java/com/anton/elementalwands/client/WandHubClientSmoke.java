package com.anton.elementalwands.client;

import java.nio.file.*;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import com.anton.elementalwands.client.screen.WandHubScreen;
import com.anton.elementalwands.data.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.navigation.GuiNavigationType;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.input.MouseInput;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

/**
 * Opens the actual native screen with fixture data; no world or user save opened.
 *
 * <p>With {@code -PhubBookmarkRecord}, after the checks pass, a drawn pointer moves over the page bookmarks in a hidden
 * 1920x1080 window and every frame is saved. The bookmarks ease by the game's clock, which is far quicker than a tick,
 * so the recording runs the clock itself: it steps a sixtieth of a second for each saved frame, however long the frame
 * took to draw and save, and the frames play back at 60 a second at the game's own speed.</p>
 */
public final class WandHubClientSmoke implements ClientModInitializer {
    private int ticks, index;
    private int restingMapX, hoveredMapX;
    private CompletableFuture<Integer> firstFont, largeFont;
    private final WizardAffinity[] affinities = {WizardAffinity.FIRE, WizardAffinity.STONE, WizardAffinity.NATURE, WizardAffinity.SPACE, WizardAffinity.WIND, WizardAffinity.NONE};

    private static final long FRAME_NANOS = 1_000_000_000L / 60;
    /** Pointer stops in seconds and paper pixels. Guide sits on its own by the footer. */
    private static final double[][] PATH = {
            {0, 70, 120}, {1, 70, 120},
            {1.8, -43, 95}, {3, -43, 95}, {3.6, -43, 118}, {4.6, -43, 118},
            {5.2, -43, 141}, {6.2, -43, 141}, {6.8, -43, 250}, {7.8, -43, 250},
            {9.6, -43, 72}, {10.4, -43, 72}, {11, -43, 250}, {11.6, -43, 250},
            {12.4, 70, 150}, {13.6, 70, 150}};
    private final boolean record = Boolean.getBoolean("hub.record");
    private final AtomicInteger saved = new AtomicInteger();
    private volatile long clock;
    private long clockStart;
    private int frames;
    private boolean recording, captured;
    private String recordingDirectory;
    /** The drawn pointer, in GUI pixels. */
    private double pointerX, pointerY;

    @Override public void onInitializeClient() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (record && screen instanceof WandHubScreen) ScreenEvents.afterRender(screen).register((s, g, mouseX, mouseY, delta) -> frame(client, g));
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.getOverlay() != null) return;
            try {
                if (++ticks == 1) {
                    // Keep desktop cursor events out of the fixture's scripted bookmark hovers.
                    GLFW.glfwHideWindow(client.getWindow().getHandle());
                    for (String name : new String[]{"parchment", "parchment_fire", "parchment_stone", "parchment_nature", "parchment_space", "parchment_wind", "paper_ink", "corner_fire", "corner_stone", "corner_nature", "corner_space", "corner_wind"}) {
                        var id = Identifier.of("elementalwands", "textures/gui/hub/"+name+".png");
                        try (var input = client.getResourceManager().getResourceOrThrow(id).getInputStream(); var image = NativeImage.read(input)) {
                            require(image.getWidth() == (name.startsWith("corner") ? 64 : 512), "Wrong texture dimensions");
                        }
                        client.getTextureManager().getTexture(id);
                    }
                    show(client, affinities[0]);
                }
                if (ticks == 20) firstFont = HubFontCheck.capture(client, (WandHubScreen) client.currentScreen);
                if (ticks % 25 == 0 && index < affinities.length) {
                    ScreenshotRecorder.saveScreenshot(client.runDirectory, "hub-"+affinities[index].name().toLowerCase()+".png", client.getFramebuffer(), 1, text -> {});
                    if (++index < affinities.length) show(client, affinities[index]);
                }
                if (ticks == 155) {
                    show(client, WizardAffinity.FIRE);
                    ClientPlayerData.setUnlockedSkills(0, "FIRE");
                    ClientPlayerData.setOwned(java.util.List.of("inferno_wave"));
                    ((WandHubScreen)client.currentScreen).refresh();
                    HubClicks.press(client, "Store");
                    HubClicks.press(client, "Meteor"); // A spell this wizard cannot afford.
                }
                if (ticks == 163) ScreenshotRecorder.saveScreenshot(client.runDirectory, "hub-locked.png", client.getFramebuffer(), 1, text -> {});
                if (ticks == 164) {
                    // In combat the page says why its buttons are off.
                    ClientPlayerData.setHubData(150, WandSpells.defaults(WizardAffinity.FIRE), false);
                    ((WandHubScreen)client.currentScreen).refresh();
                    require(client.currentScreen.children().stream().anyMatch(c -> c instanceof net.minecraft.client.gui.widget.ButtonWidget b
                            && b.getMessage().getString().equals("Switch") && !b.active), "Combat did not lock Switch");
                }
                if (ticks == 168) ScreenshotRecorder.saveScreenshot(client.runDirectory, "hub-combat-lock.png", client.getFramebuffer(), 1, text -> {});
                if (ticks == 170) { show(client, WizardAffinity.FIRE); HubClicks.press(client, "Controls"); }
                if (ticks == 172) {
                    // Every spell card and element card fits its panel in whole font pixels at the smallest type the
                    // hub draws (four paper units to five font pixels): a line for each fact, and at most four for a
                    // description, which says what the spell does and no more.
                    var font = client.textRenderer;
                    for (var spell : com.anton.elementalwands.data.WandSpells.ALL) {
                        require(font.getWidth(spell.timing()) <= 110 && font.getWidth(spell.reach()) <= 110, "Spell card fact too wide: " + spell.id());
                        require(font.wrapLines(net.minecraft.text.Text.literal(WandHubScreen.description(spell)), 110).size() <= 4,
                                "Spell description longer than four lines: " + spell.id());
                        require(!WandHubScreen.description(spell).contains("{"), "Spell description left a key unnamed: " + spell.id());
                    }
                    for (var affinity : WizardAffinity.values())
                        require(font.wrapLines(net.minecraft.text.Text.literal(WandHubScreen.style(affinity)), 110).size() <= 5,
                                "Element card longer than five lines: " + affinity);
                }
                if (ticks == 180) ScreenshotRecorder.saveScreenshot(client.runDirectory, "hub-controls.png", client.getFramebuffer(), 1, text -> {});
                if (ticks == 185) { show(client, WizardAffinity.NATURE); HubClicks.press(client, "Switch"); }
                if (ticks == 190) ScreenshotRecorder.saveScreenshot(client.runDirectory, "hub-elements.png", client.getFramebuffer(), 1, text -> {});
                if (ticks == 195) { show(client, WizardAffinity.SPACE); HubClicks.press(client, "Store"); }
                if (ticks == 205) ScreenshotRecorder.saveScreenshot(client.runDirectory, "hub-store-owned.png", client.getFramebuffer(), 1, text -> {});
                if (ticks == 210) { show(client, WizardAffinity.FIRE); HubClicks.press(client, "Store"); HubClicks.press(client, "Basic"); }
                if (ticks == 220) ScreenshotRecorder.saveScreenshot(client.runDirectory, "hub-category-basic.png", client.getFramebuffer(), 1, text -> {});
                if (ticks == 225) HubClicks.press(client, "Technique");
                if (ticks == 235) ScreenshotRecorder.saveScreenshot(client.runDirectory, "hub-category-technique.png", client.getFramebuffer(), 1, text -> {});
                if (ticks == 240) { show(client, WizardAffinity.NONE); client.setScreen(WandHubScreen.guide()); }
                if (ticks == 250) ScreenshotRecorder.saveScreenshot(client.runDirectory, "hub-guide-simple.png", client.getFramebuffer(), 1, text -> {});
                if (ticks == 260) HubClicks.press(client, "Choose your element");
                if (ticks == 270) {
                    show(client, WizardAffinity.FIRE);
                    ClientPlayerData.setHubData(150, WandSpells.defaults(WizardAffinity.FIRE), true);
                    ((WandHubScreen)client.currentScreen).refresh();
                    HubClicks.press(client, "Store");
                    HubClicks.press(client, "Flamethrower");
                }
                if (ticks == 280) ScreenshotRecorder.saveScreenshot(client.runDirectory, "hub-flamethrower-price.png", client.getFramebuffer(),1,text -> {});
                if (ticks == 285) {
                    ClientPlayerData.setOwned(WandSpells.forAffinity(WizardAffinity.FIRE).stream().map(WandSpells.Spell::id).toList());
                    ((WandHubScreen)client.currentScreen).refresh();
                }
                if (ticks == 295) ScreenshotRecorder.saveScreenshot(client.runDirectory,"hub-flamethrower-owned.png",client.getFramebuffer(),1,text -> {});
                if (ticks == 300) {
                    // The new techniques share page two with the last original spell.
                    HubClicks.press(client, ">");
                    require(HubClicks.buttons(client).containsAll(java.util.List.of("Flashover","Powder Trail","Hot Potato"))
                            && !HubClicks.buttons(client).contains("Fire Leap"), "Store's second page");
                    HubClicks.press(client, "Powder Trail");
                    HubClicks.press(client, "Hot Potato");
                    HubClicks.press(client, "<");
                    HubClicks.press(client, "Fire Leap");
                }
                if (ticks == 310) ScreenshotRecorder.saveScreenshot(client.runDirectory,"hub-fire-hop.png",client.getFramebuffer(),1,text -> {});
                if (ticks == 315) {
                    ClientPlayerData.setHubData(150,java.util.List.of("flamethrower","fire_hop","meteor"),true);
                    client.setScreen(new WandHubScreen());
                }
                if (ticks == 325) ScreenshotRecorder.saveScreenshot(client.runDirectory,"hub-fire-build.png",client.getFramebuffer(),1,text -> {});
                if (ticks == 330) client.setScreen(new net.minecraft.client.gui.screen.Screen(net.minecraft.text.Text.literal("Heat gauge component check")) {
                    @Override public void render(net.minecraft.client.gui.DrawContext ctx,int mx,int my,float delta) {
                        super.render(ctx,mx,my,delta);
                        ctx.getMatrices().pushMatrix();ctx.getMatrices().scale(2,2);
                        com.anton.elementalwands.client.overlay.WandHudOverlay.drawFireHeat(ctx,textRenderer,width/4,height/4-25,65,false);
                        com.anton.elementalwands.client.overlay.WandHudOverlay.drawFireHeat(ctx,textRenderer,width/4,height/4+15,100,true);
                        ctx.getMatrices().popMatrix();
                    }
                });
                if (ticks == 340) ScreenshotRecorder.saveScreenshot(client.runDirectory,"hub-fire-heat.png",client.getFramebuffer(),1,text -> {});
                if (ticks == 342) {
                    show(client, WizardAffinity.FIRE);
                    com.anton.elementalwands.client.screen.WandButtonAudioCheck.check(client);
                    HubClicks.press(client, "Store");
                    HubClicks.press(client, "Basic"); // Preserve the chosen store filter across a map visit.
                    com.anton.elementalwands.client.screen.TrailNote.show();
                    HubClicks.press(client, "Map");
                    require(!com.anton.elementalwands.client.screen.TrailNote.showing(), "Map bookmark left the note pinned");
                    var screen = (WandHubScreen) client.currentScreen;
                    var sheet = new net.minecraft.nbt.NbtCompound();
                    sheet.putString("lead", "hollow_graveyard");
                    var ink = new byte[128 * 128];
                    for (int z = 0; z < 100; z++) for (int dx = -10; dx <= 10; dx++)
                        ink[z * 128 + z / 2 + 16 + dx] = (dx < 0 ? net.minecraft.block.MapColor.WATER_BLUE
                                : net.minecraft.block.MapColor.PALE_GREEN).getRenderColorByte(net.minecraft.block.MapColor.Brightness.NORMAL);
                    sheet.putByteArray("ink", ink);
                    long here = net.minecraft.util.math.BlockPos.ORIGIN.asLong();
                    sheet.putLong("from", here);
                    sheet.putLong("you", here);
                    sheet.putFloat("angle", (float)(-Math.PI / 4));
                    sheet.putLongArray("guardian_church", new long[]{new net.minecraft.util.math.BlockPos(-55, 68, -88).asLong()});
                    var notes = new net.minecraft.nbt.NbtCompound();
                    var book = new net.minecraft.nbt.NbtCompound();
                    book.putInt("order", 0);
                    var church = new net.minecraft.nbt.NbtCompound();
                    church.putInt("order", 1);
                    church.putLong("place", sheet.getLongArray("guardian_church").orElseThrow()[0]);
                    notes.put("spell_book", book);
                    notes.put("guardian_church", church);
                    sheet.put("notes", notes);
                    Path surveyed = Path.of("..", "integrated-fixture-host", "BOSS_TRAIL_MAP.nbt");
                    if (Files.exists(surveyed)) sheet = net.minecraft.nbt.NbtIo.readCompressed(surveyed, net.minecraft.nbt.NbtSizeTracker.ofUnlimitedBytes());
                    screen.receiveSheet(sheet);
                    require(client.currentScreen.children().stream().anyMatch(widget -> widget instanceof net.minecraft.client.gui.widget.ButtonWidget b
                            && b.active && b.getMessage().getString().equals("Show directions")), "Map did not expose its reading");
                }
                if (ticks == 346) ScreenshotRecorder.saveScreenshot(client.runDirectory, "hub-travel-map.png", client.getFramebuffer(), 1, text -> {});
                if (ticks == 349) {
                    var screen = (WandHubScreen)client.currentScreen;
                    HubClicks.press(client, ">");
                    require(screen.children().stream().anyMatch(c -> c instanceof net.minecraft.client.gui.widget.ButtonWidget b
                            && b.active && b.getMessage().getString().equals("<")), "Could not browse to the spell book note");
                    HubClicks.press(client, "<");
                    var grab = point(client, 100, 134);
                    require(screen.mouseClicked(grab, false) && screen.mouseDragged(grab, 18, -12)
                            && screen.mouseReleased(grab), "Could not drag the map");
                    require(screen.mouseScrolled(grab.x(), grab.y(), 0, -1), "Could not zoom the map");
                    require(screen.children().stream().anyMatch(c -> c instanceof net.minecraft.client.gui.widget.ButtonWidget b
                            && b.active && b.getMessage().getString().equals("+")), "Zoom-in control stayed disabled");
                    HubClicks.press(client, "Here"); // Return to the player.
                    HubClicks.press(client, "Store");
                    var listed = client.currentScreen.children().stream().filter(widget -> widget instanceof net.minecraft.client.gui.widget.ButtonWidget)
                            .map(widget -> ((net.minecraft.client.gui.widget.ButtonWidget) widget).getMessage().getString()).toList();
                    require(listed.containsAll(java.util.List.of("Fireball", "Flamethrower")) && !listed.contains("Dragon's Pyre"),
                            "Map did not return to the filtered spell store: " + listed);
                }
                if (ticks == 350) {
                    show(client, WizardAffinity.NONE);client.setScreen(WandHubScreen.guide());HubClicks.press(client, "Choose your element");
                    require(client.currentScreen.children().stream().filter(c -> c instanceof net.minecraft.client.gui.widget.ButtonWidget)
                            .map(c -> ((net.minecraft.client.gui.widget.ButtonWidget)c).getMessage().getString())
                            .anyMatch(t -> t.equals("Fire")), "Guide did not open the initial element chooser");
                    require(WandWelcome.canShow(true, true, true, false, false, false, true), "Ready welcome was blocked");
                    require(!WandWelcome.canShow(true, true, true, false, true, false, true), "Welcome overwrote an open screen");
                    require(!WandWelcome.canShow(true, true, true, false, false, true, true), "Welcome opened while loading");
                    require(!WandWelcome.canShow(true, true, true, false, false, false, false), "Welcome opened during combat");
                    require(!WandWelcome.canShow(false, true, true, false, false, false, true), "Welcome reopened without a request");
                    show(client, WizardAffinity.FIRE);
                    var screen = (WandHubScreen)client.currentScreen;
                    screen.init(client, 320, 240);
                    // Too narrow for the wizard's column: the paper keeps the scale the tabs alone allow.
                    int side = WandHubScreen.SIDE;
                    float scale = Math.min(1f, Math.min(312f/(360+side), 232f/266));
                    int ox = Math.max(Math.round((320-360*scale)/2), Math.round(4+side*scale)), oy = Math.round((240-266*scale)/2);
                    require(screen.paperX() == ox && screen.paperY() == oy && screen.paperScale() == scale, "Small-screen layout changed");
                    require(ox-side*scale >= 3 && ox+360*scale <= 317, "Left tabs or parchment clipped at 320x240");
                    screen.mouseClicked(new Click(ox-28*scale, oy+116*scale, new MouseInput(0,0)), false);
                    require(screen.children().stream().anyMatch(c -> c instanceof net.minecraft.client.gui.widget.ButtonWidget b
                            && b.getMessage().getString().equals("Show directions")), "Small-screen Map tab missed");
                    screen.mouseClicked(new Click(ox-28*scale, oy+70*scale, new MouseInput(0,0)), false);
                    // Native button dispatch through the scaled small-screen hit boxes.
                    screen.mouseClicked(new Click(ox-28*scale, oy+139*scale, new MouseInput(0,0)), false);
                    screen.mouseClicked(new Click(ox+65*scale, oy+86*scale, new MouseInput(0,0)), false);
                    screen.keyPressed(new KeyInput(82,0,0));
                    require(WandControls.shortLabel(0).equalsIgnoreCase("R"), "Native rebind controls did not accept keyboard input");
                    require(Files.readString(Path.of("config/elementalwands-controls.properties")).contains("slot.0=key.keyboard.r"), "Rebind was not persisted");
                    require(!WandControls.input(true,0,1), "Menu click leaked into a spell cast");
                    WandControls.reset();
                    show(client, WizardAffinity.FIRE);
                    restingMapX = HubClicks.button(client, "Map").getX();
                }
                if (ticks >= 350 && ticks < 370) {
                    var map = HubClicks.button(client, "Map");
                    var pointer = point(client, -24, map.getY() + map.getHeight() / 2);
                    HubClicks.movePointer(client, pointer.x(), pointer.y());
                }
                if (ticks == 370) {
                    var map = HubClicks.button(client, "Map");
                    hoveredMapX = map.getX();
                    require(map.isHovered() && hoveredMapX == restingMapX - 3 && map.getRight() == 0,
                            "Map bookmark at " + hoveredMapX + ", expected " + (restingMapX - 3)
                                    + " under the pointer (hovered=" + map.isHovered() + ")");
                    require(!map.isMouseOver(map.getX() + 1, map.getY() + map.getHeight() / 2), "Empty ribbon notch accepted the pointer");
                    ScreenshotRecorder.saveScreenshot(client.runDirectory, "hub-bookmark-hover.png", client.getFramebuffer(), 1, text -> {});
                    HubClicks.click(client, map.getX() + 2, map.getY() + 1);
                    require(HubClicks.buttons(client).contains("Show directions"), "Click on the extended tail missed the Map page");
                    HubClicks.movePointer(client, 0, 0);
                }
                if (ticks == 390) {
                    // The open page's bookmark stands out further than a hovered one, to the edge of its column.
                    var map = HubClicks.button(client, "Map");
                    require(!map.isHovered() && map.getX() == restingMapX - 6 && map.getX() < hoveredMapX,
                            "Open Map bookmark did not pull out further than on hover: " + map.getX());
                    ScreenshotRecorder.saveScreenshot(client.runDirectory, "hub-bookmark-open.png", client.getFramebuffer(), 1, text -> {});
                    HubClicks.press(client, "Loadout");
                }
                if (ticks == 410) {
                    require(HubClicks.button(client, "Map").getX() == restingMapX, "Map bookmark did not retract");
                    require(HubClicks.button(client, "Guide").getY() >= 230, "Guide should sit by the footer in solo play");
                    require(!HubClicks.buttons(client).contains("Party"), "Party should be hidden in solo play");
                    for (String label : new String[] {"Store", "Controls", "Guide"})
                        require(HubClicks.button(client, label).getX() == restingMapX, label + " bookmark does not rest at the same length");
                    require(HubClicks.button(client, "Loadout").getX() == restingMapX - 6, "Open Loadout bookmark is not pulled out");
                    // Keyboard focus on the open page's bookmark, which cannot slide further, still shows.
                    client.setNavigationType(GuiNavigationType.KEYBOARD_TAB);
                    client.currentScreen.setFocused(HubClicks.button(client, "Loadout"));
                }
                if (ticks == 412) {
                    require(HubClicks.button(client, "Loadout").isFocused(), "Loadout bookmark did not take keyboard focus");
                    ScreenshotRecorder.saveScreenshot(client.runDirectory, "hub-bookmark-focus.png", client.getFramebuffer(), 1, text -> {});
                }
                if (ticks == 414) {
                    client.currentScreen.setFocused(null);
                    client.setNavigationType(GuiNavigationType.MOUSE);
                    require(firstFont.isDone() && firstFont.join() > 0, "Missing native lettering check");
                    GLFW.glfwSetWindowSize(client.getWindow().getHandle(), 1920, 1080);
                }
                if (ticks == 415) {
                    // The map key: in the hub it turns to the Map, and on the Map it closes the hub. This fixture has no
                    // world, so closing shows the title screen; the first-join fixture opens the Map from the world.
                    com.anton.elementalwands.client.screen.TrailNote.show();
                    var mapKey = new KeyInput(GLFW.GLFW_KEY_M, 0, 0);
                    client.currentScreen.keyPressed(mapKey);
                    require(HubClicks.buttons(client).contains("Show directions"), "The map key did not turn to the Map");
                    require(!com.anton.elementalwands.client.screen.TrailNote.showing(), "Map key left the note pinned");
                    // Held down, the key repeats without closing the hub. Let go and pressed again, it closes it.
                    client.currentScreen.keyPressed(mapKey);
                    require(HubClicks.buttons(client).contains("Show directions"), "A held map key closed the hub");
                    client.currentScreen.keyReleased(mapKey);
                    client.currentScreen.keyPressed(mapKey);
                    require(!(client.currentScreen instanceof WandHubScreen), "The map key did not close the hub from the Map");
                    show(client, WizardAffinity.FIRE);
                }
                if (!record && ticks == 418) {
                    // At 1080p, a GUI scale of three leaves room for the paper at full size.
                    client.options.getGuiScale().setValue(3);
                    client.onResolutionChanged();
                    show(client, WizardAffinity.FIRE);
                }
                if (!record && ticks == 424) {
                    require(((WandHubScreen) client.currentScreen).paperScale() == 1, "Expected full-size parchment");
                    largeFont = HubFontCheck.capture(client, (WandHubScreen) client.currentScreen);
                    ScreenshotRecorder.saveScreenshot(client.runDirectory, "hub-type-1080p.png", client.getFramebuffer(), 1, text -> {});
                }
                if (!record && ticks > 424 && largeFont.isDone()) {
                    require(largeFont.join() == client.getWindow().getScaleFactor(), "Full-size label differs from vanilla GUI size");
                    Files.writeString(Path.of("HUB_PASSED.txt"), "Native hub rendering, scaled clicks, bookmark rest, hover and open lengths, tail clicks and retraction, the map key, and keyboard rebinding passed. Screenshots saved.\n"
                            + "Fireball matched the vanilla font bitmap at " + firstFont.join() + " and " + largeFont.join() + " framebuffer pixels per font pixel.\n");
                    client.scheduleStop();
                }
                if (record && ticks == 418) {
                    // A 1080p screen at its automatic GUI scale, as a player sees the hub: 480x270 GUI pixels. A display
                    // with more pixels to a point gives the window a larger framebuffer, so the scale follows that. The
                    // option is clamped to what the window allows, so it is set once the larger window has taken effect.
                    client.options.getGuiScale().setValue(client.getWindow().getFramebufferWidth() / 480);
                    client.onResolutionChanged();
                    var window = client.getWindow();
                    require(window.getScaledWidth() == 480 && window.getScaledHeight() == 270, "Recording window is not 480x270 GUI pixels: "
                            + window.getScaledWidth() + "x" + window.getScaledHeight() + " from " + window.getFramebufferWidth() + "x" + window.getFramebufferHeight());
                }
                if (record && ticks == 424) startRecording(client);
                if (captured && saved.get() >= frames) {
                    captured = false;
                    var window = client.getWindow();
                    Files.writeString(Path.of("HUB_PASSED.txt"), "Native hub rendering, scaled clicks, bookmark rest, hover and open lengths, tail clicks and retraction, the map key, and keyboard rebinding passed. Screenshots saved."
                            + " Recorded " + frames + " frames at " + window.getFramebufferWidth() + "x" + window.getFramebufferHeight() + ", 60 a second.\n");
                    client.scheduleStop();
                }
            } catch (Throwable failure) {
                failure.printStackTrace();
                try { Files.writeString(Path.of("HUB_FAILED.txt"), failure.toString()); } catch (Exception ignored) {}
                client.scheduleStop();
            }
        });
    }
    /** Opens Fire's hub on its Loadout page, where the Store bookmark has its gem, and takes over the game's clock. */
    private void startRecording(MinecraftClient client) throws Exception {
        show(client, WizardAffinity.FIRE);
        recordingDirectory = "hub-bookmarks-" + System.currentTimeMillis();
        var directory = client.runDirectory.toPath().resolve("screenshots").resolve(recordingDirectory);
        Files.createDirectories(directory);
        Files.writeString(Path.of("RECORDING_DIR.txt"), directory.toAbsolutePath().toString());
        clock = clockStart = Util.getMeasuringTimeNano();
        Util.nanoTimeSupplier = () -> clock;
        recording = true;
        place(client, 0);
    }

    /**
     * After the hub draws a frame: draw the pointer, queue the frame's capture and step the clock. The game draws the
     * GUI after a screen's render returns and clears the frame only after running queued tasks, so a capture queued now
     * saves this finished frame at the start of the next. While the writer is behind, the clock waits and nothing moves.
     */
    private void frame(MinecraftClient client, DrawContext g) {
        if (!recording) return;
        var pixels = g.getMatrices();
        double unit = client.getWindow().getScaleFactor();
        pixels.pushMatrix();
        pixels.translate((float) (Math.round(pointerX * unit) / unit), (float) (Math.round(pointerY * unit) / unit));
        pixels.scale(.5f, .5f);
        for (int row = 0; row < FirstJoinClientSmoke.POINTER.length; row++)
            for (int column = 0; column < FirstJoinClientSmoke.POINTER[row].length(); column++)
                g.fill(column, row, column + 1, row + 1, FirstJoinClientSmoke.POINTER[row].charAt(column) == 'X' ? 0xFF000000 : 0xFFFFFFFF);
        pixels.popMatrix();
        if (frames - saved.get() > 6) return;
        String name = recordingDirectory + "/frame-" + String.format(Locale.ROOT, "%04d", frames++) + ".png";
        client.send(() -> ScreenshotRecorder.saveScreenshot(client.runDirectory, name, client.getFramebuffer(), 1, message -> saved.incrementAndGet()));
        clock += FRAME_NANOS;
        double seconds = (clock - clockStart) / 1e9;
        if (seconds <= PATH[PATH.length - 1][0]) {
            try { place(client, seconds); } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
            return;
        }
        // Done: the real clock resumes from where the recording's left off, so time never runs backwards.
        recording = false;
        captured = true;
        long offset = clock - System.nanoTime();
        Util.nanoTimeSupplier = () -> System.nanoTime() + offset;
    }

    /** Puts the pointer where the path has it at this moment, easing in and out between stops. */
    private void place(MinecraftClient client, double seconds) throws ReflectiveOperationException {
        int stop = 1;
        while (stop < PATH.length - 1 && PATH[stop][0] < seconds) stop++;
        double[] from = PATH[stop - 1], to = PATH[stop];
        double p = Math.clamp((seconds - from[0]) / (to[0] - from[0]), 0, 1);
        p = p * p * (3 - 2 * p);
        var hub = (WandHubScreen) client.currentScreen;
        pointerX = hub.paperX() + (from[1] + (to[1] - from[1]) * p) * hub.paperScale();
        pointerY = hub.paperY() + (from[2] + (to[2] - from[2]) * p) * hub.paperScale();
        HubClicks.movePointer(client, pointerX, pointerY);
    }

    private static void show(net.minecraft.client.MinecraftClient client, WizardAffinity affinity) {
        ClientPlayerData.setUnlockedSkills(3, affinity.name());
        ClientPlayerData.setOwned(WandSpells.defaults(affinity));
        ClientPlayerData.setHubData(1850, WandSpells.defaults(affinity), true);
        client.setScreen(new WandHubScreen());
    }
    private static void click(net.minecraft.client.MinecraftClient client, int x, int y) {
        client.currentScreen.mouseClicked(point(client, x, y), false);
    }
    private static Click point(net.minecraft.client.MinecraftClient client, int x, int y) {
        return HubClicks.at(client, x, y);
    }
    private static void require(boolean value, String message) { if (!value) throw new AssertionError(message); }
}
