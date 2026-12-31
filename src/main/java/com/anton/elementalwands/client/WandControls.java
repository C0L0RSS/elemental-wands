package com.anton.elementalwands.client;

import java.nio.file.*;
import java.util.Properties;
import com.anton.elementalwands.client.screen.WandHubScreen;
import com.anton.elementalwands.data.WandSpells;
import com.anton.elementalwands.entity.cinder.TitheCollectorEntity;
import com.anton.elementalwands.item.AbstractWandItem;
import com.anton.elementalwands.network.ModNetworking;
import com.anton.elementalwands.registry.ModSpellBlocks;
import com.anton.elementalwands.util.FlashoverManager;
import com.anton.elementalwands.util.FlowerTurretManager;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.block.PlantBlock;
import net.minecraft.block.SweetBerryBushBlock;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.BlockAttachedEntity;
import net.minecraft.entity.decoration.InteractionEntity;
import net.minecraft.entity.passive.AbstractHorseEntity;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.entity.vehicle.VehicleEntity;
import net.minecraft.text.Text;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.lwjgl.glfw.GLFW;

/** Slot bindings are separate from vanilla's single-key lookup, so mouse bindings
 * do not steal Attack/Use from tools when the wand is put away. */
public final class WandControls {
    private static final InputUtil.Key[] KEYS = defaults();
    private static final boolean[] HELD = new boolean[6];
    private static int heldHotbar = -1, repeatTick;
    private static String heldAffinity = "";
    // A charge sync replaces the client ItemStack. Keep the slot where the player began aiming.
    private static int leapHotbar = -1;
    private static boolean daggerPrimaryHeld;
    private static KeyBinding hubKey, mapKey, acceptPartyKey;
    /** Set when the map key opens or closes the hub, until the key is let go: a held key's repeats are not new presses. */
    private static boolean mapLatched;
    private static final int[] FALLBACKS = {GLFW.GLFW_KEY_R, GLFW.GLFW_KEY_Z, GLFW.GLFW_KEY_V, GLFW.GLFW_KEY_G, GLFW.GLFW_KEY_B, GLFW.GLFW_KEY_N};
    private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("elementalwands-controls.properties");
    private static InputUtil.Key[] defaults() { return new InputUtil.Key[]{InputUtil.Type.MOUSE.createFromCode(0),
            InputUtil.Type.MOUSE.createFromCode(1), InputUtil.Type.KEYSYM.createFromCode(GLFW.GLFW_KEY_X),InputUtil.Type.KEYSYM.createFromCode(GLFW.GLFW_KEY_R),InputUtil.Type.KEYSYM.createFromCode(GLFW.GLFW_KEY_Z),InputUtil.Type.KEYSYM.createFromCode(GLFW.GLFW_KEY_V)}; }
    public static void init() {
        var category = new KeyBinding.Category(Identifier.of("elementalwands", "general"));
        hubKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.elementalwands.hub", GLFW.GLFW_KEY_H, category));
        // The same hub, opened on its Map page.
        mapKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.elementalwands.map", GLFW.GLFW_KEY_M, category));
        acceptPartyKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.elementalwands.accept_party", GLFW.GLFW_KEY_Y, category));
        try {
            if (Files.exists(CONFIG)) {
                var properties = new Properties();
                try (var reader = Files.newBufferedReader(CONFIG)) { properties.load(reader); }
                for (int i = 0; i < KEYS.length; i++) {
                    var key = InputUtil.fromTranslationKey(properties.getProperty("slot." + i, KEYS[i].getTranslationKey()));
                    boolean duplicate=false;
                    for(int j=0;j<i;j++)if(KEYS[j].equals(key))duplicate=true;
                    if(valid(key) && !duplicate)KEYS[i]=key;
                    else {
                        for(int code:FALLBACKS) {
                            var fallback=InputUtil.Type.KEYSYM.createFromCode(code);
                            boolean used=false;for(int j=0;j<i;j++)if(fallback.equals(KEYS[j]))used=true;
                            if(!used) { KEYS[i]=fallback;break; }
                        }
                    }
                }
            } else {
                // Carry forward an existing rebind of the old registered ultimate.
                var options = MinecraftClient.getInstance().runDirectory.toPath().resolve("options.txt");
                if (Files.exists(options)) for (String line : Files.readAllLines(options)) {
                    if (line.startsWith("key_key.elementalwands.ultimate:")) {
                        var key = InputUtil.fromTranslationKey(line.substring(line.indexOf(':') + 1));
                        if (valid(key) && !key.equals(KEYS[0]) && !key.equals(KEYS[1])) KEYS[2] = key;
                    }
                }
                save();
            }
        } catch (Exception e) { org.slf4j.LoggerFactory.getLogger("elementalwands").warn("Could not load wand controls; using available defaults", e); }
        // The hub and map keys are read from options.txt after this, so their clashes are settled once the game has started.
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> moveOffHubKeys());
    }
    /** A spell slot saved on a key that now opens the hub, such as M from before the map key, moves to a free key. */
    private static void moveOffHubKeys() {
        boolean moved = false;
        for (int i = 0; i < KEYS.length; i++) {
            if (!opensHub(KEYS[i])) continue;
            for (int code : FALLBACKS) {
                var fallback = InputUtil.Type.KEYSYM.createFromCode(code);
                if (!opensHub(fallback) && java.util.Arrays.stream(KEYS).noneMatch(fallback::equals)) { KEYS[i] = fallback; moved = true; break; }
            }
        }
        if (moved) save();
    }
    private static boolean valid(InputUtil.Key key) {
        return key.getCode() >= 0 && !(key.getCategory() == InputUtil.Type.KEYSYM && key.getCode() == GLFW.GLFW_KEY_ESCAPE);
    }
    public static String hubLabel() { return hubKey.getBoundKeyLocalizedText().getString(); }
    public static String mapLabel() { return mapKey.getBoundKeyLocalizedText().getString(); }
    /** Don't offer one-key consent on a key the player already uses for something else. */
    public static String acceptPartyLabel() {
        if (acceptPartyKey.isUnbound()) return "";
        for (var slot : KEYS) if (slot.getTranslationKey().equals(acceptPartyKey.getBoundKeyTranslationKey())) return "";
        for (var other : MinecraftClient.getInstance().options.allKeys)
            if (other != acceptPartyKey && acceptPartyKey.equals(other)) return "";
        return acceptPartyKey.getBoundKeyLocalizedText().getString();
    }
    /** Whether this key press is the map key, for the open hub to turn to its Map or close it. */
    public static boolean isMapKey(net.minecraft.client.input.KeyInput key) { return mapKey.matchesKey(key); }
    public static boolean isMapButton(net.minecraft.client.gui.Click click) { return mapKey.matchesMouse(click); }
    /** Whether a map key press is fresh rather than the key held down, and if so holds it until the key is let go. */
    public static boolean freshMapPress() {
        if (mapLatched) return false;
        mapLatched = true;
        return true;
    }
    public static void mapReleased() { mapLatched = false; }
    /** Whether a key opens the hub, on its first page or its Map, so a spell slot cannot share it. */
    private static boolean opensHub(InputUtil.Key key) {
        return key.getTranslationKey().equals(hubKey.getBoundKeyTranslationKey()) || key.getTranslationKey().equals(mapKey.getBoundKeyTranslationKey());
    }
    public static int inputForSlot(int slot){return slot<3?slot:slot+1;}
    public static int slotForInput(int input){return input<3?input:input-1;}
    public static Text label(int slot) { return KEYS[slot].getLocalizedText(); }
    public static String slotKey(int slot){return shortLabel(inputForSlot(slot));}
    public static String shortLabel(int slot) {
        var key = KEYS[slot];
        if (key.getCategory() == InputUtil.Type.MOUSE) return switch (key.getCode()) {
            case 0 -> "LMB"; case 1 -> "RMB"; case 2 -> "MMB"; default -> "M" + (key.getCode()+1);
        };
        return MinecraftClient.getInstance().textRenderer.trimToWidth(key.getLocalizedText().getString(), 38);
    }
    /** A slot's key in a few letters, for the tag over it on the HUD. */
    public static String hudKey(int slot) {
        var key = KEYS[inputForSlot(slot)];
        if (key.getCategory() == InputUtil.Type.KEYSYM) switch (key.getCode()) {
            case GLFW.GLFW_KEY_LEFT_SHIFT, GLFW.GLFW_KEY_RIGHT_SHIFT: return "Shft";
            case GLFW.GLFW_KEY_LEFT_CONTROL, GLFW.GLFW_KEY_RIGHT_CONTROL: return "Ctrl";
            case GLFW.GLFW_KEY_LEFT_ALT, GLFW.GLFW_KEY_RIGHT_ALT: return "Alt";
            case GLFW.GLFW_KEY_SPACE: return "Spc";
            case GLFW.GLFW_KEY_CAPS_LOCK: return "Caps";
            case GLFW.GLFW_KEY_TAB: return "Tab";
            case GLFW.GLFW_KEY_ENTER: return "Entr";
            case GLFW.GLFW_KEY_BACKSPACE: return "Back";
            case GLFW.GLFW_KEY_PAGE_UP: return "PgUp";
            case GLFW.GLFW_KEY_PAGE_DOWN: return "PgDn";
            default:
                int digit = key.getCode() - GLFW.GLFW_KEY_KP_0;
                if (digit >= 0 && digit <= 9) return "Num" + digit;
                break;
        }
        return shortLabel(inputForSlot(slot));
    }
    public static String bind(int slot, InputUtil.Key key) {
        if (!valid(key)) return "That key cannot be bound.";
        if (opensHub(key)) return "That key opens the wand hub. Choose another.";
        for (int i = 0; i < KEYS.length; i++) if (i != slot && KEYS[i].equals(key)) { KEYS[i] = KEYS[slot]; break; }
        KEYS[slot] = key;
        clear();
        return save() ? "Control saved." : "Control changed, but could not save the settings file.";
    }
    public static String reset() { System.arraycopy(defaults(), 0, KEYS, 0, KEYS.length); clear(); return save() ? "Default controls restored." : "Could not save controls."; }
    private static boolean save() {
        try {
            Files.createDirectories(CONFIG.getParent());
            var p = new Properties();
            for (int i = 0; i < KEYS.length; i++) p.setProperty("slot." + i, KEYS[i].getTranslationKey());
            Path temp = CONFIG.resolveSibling(CONFIG.getFileName() + ".tmp");
            try (var writer = Files.newBufferedWriter(temp)) { p.store(writer, "Elemental Wands slot bindings"); }
            Files.move(temp, CONFIG, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (Exception e) { org.slf4j.LoggerFactory.getLogger("elementalwands").warn("Could not save wand controls", e); return false; }
    }
    private static void release() {
        var client = MinecraftClient.getInstance();
        if (client.getNetworkHandler() != null && ClientPlayNetworking.canSend(ModNetworking.ReleaseSpellPayload.ID))
            ClientPlayNetworking.send(ModNetworking.ReleaseSpellPayload.INSTANCE);
    }
    public static void clear() {
        daggerPrimaryHeld = false;
        leapHotbar = -1;
        if (java.util.stream.IntStream.range(0, HELD.length).anyMatch(i -> HELD[i])) release();
        java.util.Arrays.fill(HELD, false);
        heldHotbar = -1;
        repeatTick = 0;
    }
    public static boolean aimingLeap() { return leapHotbar >= 0 && validLeapContext(); }
    private static boolean validLeapContext() {
        var c=MinecraftClient.getInstance();
        return c.player!=null && c.world!=null && c.currentScreen==null && !BossIntroCamera.frozen() && c.isWindowFocused() && c.player.isAlive()
                && !c.player.isSpectator() && !c.player.hasVehicle() && !FireLeapClient.active() && !c.player.isGliding() && !c.player.isTouchingWater()
                && c.player.getMainHandStack().getItem() instanceof AbstractWandItem
                && leapHotbar == c.player.getInventory().getSelectedSlot()
                && heldAffinity.equals(ClientPlayerData.getAffinity().name()) && ClientPlayerData.loadout().contains("fire_hop");
    }
    private static void releaseLeap() {
        var c=MinecraftClient.getInstance();
        if(aimingLeap()) {
            var target=FireLeapClient.aim(c.player);
            if(target!=null)
                ClientPlayNetworking.send(new ModNetworking.FireLeapCommitPayload(target.x,target.y,target.z));
            else c.player.sendMessage(Text.literal("No clear leap path. Aim toward open ground or a reachable ledge."),true);
        }
        leapHotbar = -1;
    }
    public static boolean input(boolean mouse, int code, int action) {
        var client = MinecraftClient.getInstance();
        var key = (mouse ? InputUtil.Type.MOUSE : InputUtil.Type.KEYSYM).createFromCode(code);
        if (action == GLFW.GLFW_RELEASE) {
            for (int i = 0; i < KEYS.length; i++) if (KEYS[i].equals(key)) {
                if (HELD[i] && (spellAtInput(i, "flamethrower") || spellAtInput(i, "stone_charge"))) release();
                if (HELD[i] && spellAtInput(i, "fire_hop") && leapHotbar >= 0) releaseLeap();
                HELD[i] = false;
                if (i == 0) daggerPrimaryHeld = false;
            }
            return false;
        }
        if (action == GLFW.GLFW_PRESS && client.isWindowFocused() && acceptPartyKey != null
                && key.getTranslationKey().equals(acceptPartyKey.getBoundKeyTranslationKey())
                && com.anton.elementalwands.client.screen.PartyInvites.acceptShown(client)) return true;
        if (client.currentScreen != null || BossIntroCamera.frozen() || client.player == null || !client.player.isAlive() || client.player.isSpectator()
                || !client.isWindowFocused() || !(client.player.getMainHandStack().getItem() instanceof AbstractWandItem)) return false;
        if (opensHub(key)) return false;
        if (sneakInteraction(client, key)) return false;
        for (int i = 0; i < KEYS.length; i++) if (KEYS[i].equals(key)) {
            if (action != GLFW.GLFW_PRESS) return HELD[i];
            boolean daggersReady=client.player.getAttachedOrElse(com.anton.elementalwands.data.EWAttachments.GALE_PREPARED,0)>0;
            if (i == 3) {
                if (!ClientPlayerData.loadout().contains("flashover")) return false;
            } else {
                int slot = slotForInput(i);
                var loadout = ClientPlayerData.loadout();
                boolean empty = slot >= loadout.size() || loadout.get(slot).isEmpty();
                if (empty && !(slot == 0 && daggersReady) && !aimedSlotAction(client, slot)) return false;
            }
            if(i==0)daggerPrimaryHeld=daggersReady;
            else if(spellAtInput(i,"gale_daggers") && daggersReady && HELD[0])daggerPrimaryHeld=true;
            HELD[i] = true; heldHotbar = client.player.getInventory().getSelectedSlot();
            heldAffinity = ClientPlayerData.getAffinity().name(); repeatTick = 0;
            if(i==3) {
                ClientPlayNetworking.send(ModNetworking.AlternateSpellPayload.INSTANCE);
            } else if(spellAtInput(i,"fire_hop") && !(i==0 && daggersReady)) {
                leapHotbar = heldHotbar;
            } else ClientPlayNetworking.send(new ModNetworking.CastSlotPayload(slotForInput(i)));
            return true;
        }
        return false;
    }
    /** Empty primary and secondary slots still have their close-range wand interactions. */
    private static boolean aimedSlotAction(MinecraftClient client, int slot) {
        if (slot > 1) return false;
        var player = client.player;
        if (slot == 0 && FlashoverManager.aimedEmber(player) != null) return true;
        double reach = slot == 0 ? 4.5 : FlowerTurretManager.CLICK_REACH;
        var hit = player.raycast(reach, 1, false);
        if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK) return false;
        var state = player.getEntityWorld().getBlockState(block.getBlockPos());
        if (slot == 0 && state.isOf(ModSpellBlocks.SPRINGBLOOM)) return true;
        return state.isOf(ModSpellBlocks.NATURE_SEEDLING)
                && hit.getPos().squaredDistanceTo(player.getEyePos()) <= FlowerTurretManager.CLICK_REACH * FlowerTurretManager.CLICK_REACH;
    }
    /** Sneak + Use on something to use within reach is the interaction gesture and goes to vanilla
     * without a cast: a block (doors, chests, ritual blocks), or a villager, mount, pet, vehicle or
     * frame. Aimed at anything else, mobs and bosses included, it casts as usual. Both follow the
     * player's own Sneak and Use bindings, toggled Sneak included. */
    private static boolean sneakInteraction(MinecraftClient client, InputUtil.Key key) {
        if (!held(client, client.options.sneakKey)
                || !key.getTranslationKey().equals(client.options.useKey.getBoundKeyTranslationKey())) return false;
        if (client.crosshairTarget instanceof EntityHitResult e) return usable(client, e.getEntity());
        if (!(client.crosshairTarget instanceof BlockHitResult b) || b.getType() != HitResult.Type.BLOCK) return false;
        var world = client.player.getEntityWorld();
        var state = world.getBlockState(b.getBlockPos());
        var block = state.getBlock();
        // Grass, flowers and fire take the crosshair without being in the way, even in front of a mob:
        // they count only with solid ground behind them in reach, as when aimed at the floor. Every other
        // block, gates, signs, buttons and berry bushes included, is something to use.
        boolean decor = state.getCollisionShape(world, b.getBlockPos()).isEmpty()
                && (state.isReplaceable() || block instanceof PlantBlock && !(block instanceof SweetBerryBushBlock));
        if (!decor) return true;
        Vec3d eye = client.player.getCameraPosVec(1f);
        Vec3d end = eye.add(client.player.getRotationVec(1f).multiply(client.player.getBlockInteractionRange()));
        var ground = world.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, client.player));
        if (ground.getType() != HitResult.Type.BLOCK) return false;
        // A mob too short to show over the grass, between it and that ground, still takes the cast.
        Vec3d to = ground.getPos();
        var mob = ProjectileUtil.raycast(client.player, eye, to,
                client.player.getBoundingBox().stretch(to.subtract(eye)).expand(1),
                e -> !e.isSpectator() && e.canHit(), eye.squaredDistanceTo(to));
        return mob == null || usable(client, mob.getEntity());
    }
    /** Keep casts aimed at mobs, except a deliberate offhand payment to a Collector. */
    private static boolean usable(MinecraftClient client, Entity entity) {
        if (entity.isInvisible()) return false;
        if (entity instanceof TitheCollectorEntity collector)
            return !collector.isSated() && client.player.getOffHandStack().isOf(Items.GOLD_INGOT);
        return entity instanceof MerchantEntity || entity instanceof AbstractHorseEntity
                || entity instanceof TameableEntity t && t.isTamed()
                || entity instanceof VehicleEntity || entity instanceof BlockAttachedEntity
                || entity instanceof InteractionEntity;
    }
    /** A binding pressed for vanilla, or its key physically down: a wand slot on the same key keeps vanilla from
     * ever seeing it pressed. */
    private static boolean held(MinecraftClient client, KeyBinding binding) {
        if (binding.isPressed()) return true;
        var key = InputUtil.fromTranslationKey(binding.getBoundKeyTranslationKey());
        if (key.getCode() < 0) return false;
        if (key.getCategory() == InputUtil.Type.MOUSE)
            return GLFW.glfwGetMouseButton(client.getWindow().getHandle(), key.getCode()) == GLFW.GLFW_PRESS;
        return key.getCategory() == InputUtil.Type.KEYSYM && InputUtil.isKeyPressed(client.getWindow(), key.getCode());
    }
    public static void tick(MinecraftClient client) {
        if (leapHotbar >= 0 && !validLeapContext()) leapHotbar = -1;
        boolean open = false, map = false;
        if (mapLatched && !held(client, mapKey)) mapLatched = false;
        while (hubKey.wasPressed()) open = true;
        while (mapKey.wasPressed()) map = true;
        // Holding the key after it closed the hub repeats it, and only a fresh press opens the hub again.
        if (map && mapLatched) map = false;
        if (BossIntroCamera.frozen()) { clear(); return; }
        if ((open || map) && client.currentScreen == null && client.player != null && client.player.isAlive() && !client.player.isSpectator()) {
            if (map && !open) mapLatched = true;
            open(map && !open); return;
        }
        if (client.player == null || client.currentScreen != null || !client.isWindowFocused() || !client.player.isAlive()
                || client.player.isSpectator() || !(client.player.getMainHandStack().getItem() instanceof AbstractWandItem)
                || heldHotbar != client.player.getInventory().getSelectedSlot() || !heldAffinity.equals(ClientPlayerData.getAffinity().name())) { clear(); return; }
        if (++repeatTick % 2 != 0) return;
        for (int i = 0; i < KEYS.length; i++) {
            if(i==3 || (i==0 && daggerPrimaryHeld) || slotForInput(i)>=ClientPlayerData.loadout().size())continue;
            var spell = WandSpells.find(ClientPlayerData.loadout().get(slotForInput(i)));
            if (HELD[i] && spell != null && spell.id().equals("stone_charge"))
                ClientPlayNetworking.send(ModNetworking.StoneChargeHoldPayload.INSTANCE);
            if (HELD[i] && spell != null && spell.ability() == AbstractWandItem.Ability.PRIMARY && (spell.id().equals("flamethrower") || spellReady(client, spell)))
                ClientPlayNetworking.send(new ModNetworking.CastSlotPayload(slotForInput(i), false));
        }
    }
    private static boolean spellAtInput(int input,String id){int slot=slotForInput(input);return input!=3 && slot>=0 && slot<ClientPlayerData.loadout().size() && ClientPlayerData.loadout().get(slot).equals(id);}
    /** Client-side repeat gate mirroring the server's per-spell cooldown check. */
    private static boolean spellReady(MinecraftClient client, WandSpells.Spell spell) {
        long now = client.world.getTime();
        var data = com.anton.elementalwands.util.WandCooldowns.state(client.player);
        if (com.anton.elementalwands.util.WandCooldowns.globalRemaining(data, now) > 0) return false;
        boolean entangled = ClientPlayerData.getEntangleStacks(client.player.getId()) > 0;
        if (spell.id().equals("gathered_mass")) {
            // Gathering uses the global tap and its own pull cadence.
            return com.anton.elementalwands.util.WandCooldowns.spellRemaining(data, spell.id(), now, 0, entangled) == 0;
        }
        if (spell.category() == WandSpells.Category.BASIC
                && com.anton.elementalwands.util.WandCooldowns.basicRemaining(data, now, entangled) > 0) return false;
        return com.anton.elementalwands.util.WandCooldowns.spellRemaining(data, spell.id(), now, 0, entangled) == 0;
    }
    public static void open() { open(false); }
    /** Opens the hub, on the Map for the map key. */
    public static void open(boolean map) {
        clear();
        // The welcome says H opens it again: before an element is chosen, H shows the Guide, which leads to the chooser.
        // There is no Map before then, so the map key shows the Guide too.
        MinecraftClient.getInstance().setScreen(ClientPlayerData.getAffinity() == com.anton.elementalwands.data.WizardAffinity.NONE
                ? WandHubScreen.guide() : map ? WandHubScreen.map() : new WandHubScreen());
        ClientPlayNetworking.send(new ModNetworking.HubActionPayload("refresh", "", 0, ""));
    }
    private WandControls() {}
}
