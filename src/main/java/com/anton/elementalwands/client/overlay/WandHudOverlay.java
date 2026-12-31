package com.anton.elementalwands.client.overlay;

import java.util.ArrayList;
import com.anton.elementalwands.client.BossIntroCamera;
import com.anton.elementalwands.client.ClientPlayerData;
import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.client.ShardClient;
import com.anton.elementalwands.client.SpringClient;
import com.anton.elementalwands.client.WandControls;
import com.anton.elementalwands.client.WandHudLayout;
import com.anton.elementalwands.client.screen.WandHudEditScreen;
import com.anton.elementalwands.data.WandSpells;
import com.anton.elementalwands.data.WizardAffinity;
import com.anton.elementalwands.item.AbstractWandItem;
import com.anton.elementalwands.item.WindAbilityHandler;
import com.anton.elementalwands.util.LandingCue;
import com.anton.elementalwands.util.WandCooldowns;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

public class WandHudOverlay implements HudRenderCallback {

    private static final Identifier HUD_TEXTURE = Identifier.of("elementalwands", "textures/gui/wand_hud_v2.png");

    private static final float HUD_SCALE = 0.56f;
    private static final int HOTBAR_HEIGHT = 22;
    private static final int SLOT_SIZE = 36;
    private static final int SLOT_SPACING = 42;
    private static final int SLOT_Y_OFFSET_FROM_HOTBAR_TOP = 50;
    private static final int SLOT_U_STEP = 85;
    private static final int SLOT_READY_V = 0;
    private static final int SLOT_COOLDOWN_V = 80;
    /** Height of the key tags over the row, in whole GUI pixels, and the room the readouts above leave them, in row units. */
    private static final int KEY_TAG = 10;
    private static final int KEY_ROOM = Math.round((KEY_TAG + 1) / HUD_SCALE);


    /** Slots whose present cooldown was seen above a second: those count down to 1, a one-second recovery shows nothing. */
    private final boolean[] longCooldown = new boolean[WandSpells.SLOT_COUNT];

    /** Real-pixel bounds of the last drawn ability row, read by the HUD position editor. */
    public static int lastX, lastY, lastWidth, lastHeight;

    @Override
    public void onHudRender(DrawContext context, RenderTickCounter tickCounter) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null || client.options.hudHidden) return;
        // A rider can use a friend's pad or be pulled to safety without carrying a wand.
        if (flightRider == client.player && (flightTicks > 0 || previousFlightTicks > 0) && !BossIntroCamera.cinematic()) {
            landingVignette(context, tickCounter.getTickProgress(false));
        }
        if (client.getDebugHud().shouldShowDebugHud()) return;

        // The row stays up whenever a wand is carried; the editor previews it without one.
        boolean editing = client.currentScreen instanceof WandHudEditScreen;
        ItemStack stack = findWand(client.player);
        if (!editing && stack.isEmpty()) return;

        int width  = client.getWindow().getScaledWidth();
        int height = client.getWindow().getScaledHeight();

        if (WandControls.aimingLeap())
            context.drawCenteredTextWithShadow(client.textRenderer,"Release to leap | Change item to cancel",width/2,height/2+35,0xffffcf89);

        WizardAffinity affinity = ClientPlayerData.getAffinity();
        boolean isFractured = affinity == WizardAffinity.NONE;

        // Only slots holding an owned spell are drawn; locked categories stay in the hub as goals.
        var drawn = new ArrayList<Integer>();
        if (isFractured) drawn.add(0);
        else for (int slot : WandSpells.visibleSlots(ClientPlayerData.owned()))
            if (ClientPlayerData.owns(WandSpells.find(ClientPlayerData.loadout().get(slot)))) drawn.add(slot);
        if (drawn.isEmpty()) { lastWidth = 0; lastHeight = 0; return; }

        int rowWidth  = Math.round(drawn.size() * SLOT_SPACING * HUD_SCALE);
        int rowHeight = Math.round(SLOT_SIZE * HUD_SCALE);
        int centerX   = WandHudLayout.centerX(width, rowWidth);
        int centerY   = WandHudLayout.centerY(height, rowHeight);
        lastX = centerX - rowWidth / 2; lastY = centerY - rowHeight / 2; lastWidth = rowWidth; lastHeight = rowHeight;

        int scaledCenterX = Math.round(centerX / HUD_SCALE);
        int slotCenterY   = Math.round(centerY / HUD_SCALE);
        int[] slotCentersX = new int[drawn.size()];
        for (int i = 0; i < drawn.size(); i++) slotCentersX[i] = scaledCenterX + (int) ((i - (drawn.size() - 1) / 2f) * SLOT_SPACING);

        WandTheme theme      = resolveTheme(affinity);
        int      accentColor = getThemeAccent(theme);

        context.getMatrices().pushMatrix();
        context.getMatrices().scale(HUD_SCALE, HUD_SCALE);

        if (isFractured) {
            renderAbility(context, client, AbstractWandItem.Ability.PRIMARY, 0,
                slotCentersX[0], slotCenterY, theme, accentColor, true);
        } else {
            for (int i = 0; i < drawn.size(); i++) {
                int slot = drawn.get(i);
                var spell = WandSpells.find(ClientPlayerData.loadout().get(slot));
                if (spell.ultimate()) renderUltimateSlot(context, client, stack, slot, slotCentersX[i], slotCenterY, theme, accentColor, true);
                else renderAbility(context, client, spell.ability(), slot, slotCentersX[i], slotCenterY, theme, accentColor, true);
            }
        }
        if (affinity == WizardAffinity.FIRE && ClientPlayerData.loadout().contains("flamethrower")) {
            drawFireHeat(context, client.textRenderer, scaledCenterX, slotCenterY-SLOT_SIZE/2-18-KEY_ROOM,
                    ClientPlayerData.fireHeat(), ClientPlayerData.fireOverheated());
        }
        if(affinity==WizardAffinity.FIRE && ClientPlayerData.loadout().contains("flashover")) {
            int y=slotCenterY-SLOT_SIZE/2-KEY_ROOM-(ClientPlayerData.loadout().contains("flamethrower") ? 44 : 19);
            drawFlashoverEmbers(context, scaledCenterX, y, client.world.getTime());
        }
        if (affinity == WizardAffinity.STONE) {
            drawStoneReserve(context, client.textRenderer, scaledCenterX, slotCenterY - SLOT_SIZE / 2 - 13 - KEY_ROOM,
                    ClientPlayerData.stoneMass());
        }
        context.getMatrices().popMatrix();
        for (int i = 0; i < drawn.size(); i++)
            drawKey(context, client.textRenderer, WandControls.hudKey(drawn.get(i)), Math.round(slotCentersX[i] * HUD_SCALE), lastY - KEY_TAG);
        if (!editing) {
            // Whole GUI pixels, clear of spell keys and cooldowns even if the row is dragged to an edge.
            int right = lastX + lastWidth;
            boolean roomLeft = lastX >= 12;
            SpringClient.drawResonance(context, roomLeft ? lastX - 11 : right + 2, centerY);
            int shardX = right + 12 <= width ? right + (roomLeft ? 6 : 17) : lastX - 17;
            ShardClient.drawCue(context, client.player, shardX, centerY, accentColor);
        }
    }

    /** The key that casts a slot, on a small tag over it. Drawn at the GUI's own scale so it stays legible; a long name shrinks to fit. */
    private static void drawKey(DrawContext context, net.minecraft.client.font.TextRenderer font, String key, int centerX, int y) {
        int text = font.getWidth(key), most = Math.round(SLOT_SPACING * HUD_SCALE) - 3;
        float scale = Math.min(1, most / (float) Math.max(1, text));
        int width = Math.round(text * scale) + 2;
        int left = centerX - width / 2;
        context.fill(left, y, left + width, y + KEY_TAG - 1, 0xB026201C);
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(left + 1.5f, y + 1 + (1 - scale) * 3.5f);
        context.getMatrices().scale(scale, scale);
        context.drawText(font, key, 0, 0, 0xFFF4E7C8, false);
        context.getMatrices().popMatrix();
    }

    /** The wand whose ultimate charge the row shows. */
    private static ItemStack findWand(PlayerEntity player) {
        if (player.getMainHandStack().getItem() instanceof AbstractWandItem) return player.getMainHandStack();
        if (player.getOffHandStack().getItem() instanceof AbstractWandItem) return player.getOffHandStack();
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.size(); i++) {
            ItemStack candidate = inventory.getStack(i);
            if (candidate.getItem() instanceof AbstractWandItem) return candidate;
        }
        return ItemStack.EMPTY;
    }

    public static void drawFireHeat(DrawContext context, net.minecraft.client.font.TextRenderer font, int centerX, int y, float heat, boolean locked) {
        int x=centerX-60;
        context.drawTexture(RenderPipelines.GUI_TEXTURED,HUD_TEXTURE,x,y,0,160,120,10,256,256);
        int filled=Math.round(106*MathHelper.clamp(heat,0,100)/100f);
        int color=locked ? 0xFFDF4935 : heat>=75 ? 0xFFF77C31 : 0xFFFFBF54;
        context.fill(x+7,y+3,x+7+filled,y+7,color);
        String label=locked ? "OVERHEATED" : "HEAT";
        context.drawCenteredTextWithShadow(font,label,centerX,y-10,locked?0xFFFF7862:0xFFFFDA9A);
    }

    /**
     * Flashover's three embers as pips: bright when ready to throw, hollow while the ember is out in the world,
     * red and pulsing once it is armed, dark while it comes back.
     */
    private void drawFlashoverEmbers(DrawContext context, int centerX, int y, long now) {
        int width = 10, height = 6, gap = 4, x = centerX - (3 * width + 2 * gap) / 2;
        for (int slot = 0; slot < 3; slot++, x += width + gap) {
            String state = ClientPlayerData.flashSlotLabel(slot, now);
            context.fill(x - 1, y - 1, x + width + 1, y + height + 1, 0xE0241610);
            if (state.equals("Ready")) {
                context.fill(x, y, x + width, y + height, 0xFFFFCA7B);
            } else if (state.equals("Placed")) {
                context.fill(x, y, x + width, y + height, 0xFFE5802B);
                context.fill(x + 1, y + 1, x + width - 1, y + height - 1, 0xFF3A2416);
            } else if (state.equals("Armed")) {
                float pulse = .5f + .5f * (float) Math.sin(now * .45f);
                context.fill(x, y, x + width, y + height, 0xFFE2371F);
                context.fill(x + 3, y + 2, x + width - 3, y + height - 2, scaledAlpha(0xFFFFE9C8, .45f + .55f * pulse));
            } else {
                context.fill(x, y, x + width, y + height, 0xFF4A3524);
            }
        }
    }

    private void drawStoneReserve(DrawContext context, net.minecraft.client.font.TextRenderer font, int centerX, int y, int mass) {
        int x=centerX-60;
        context.drawCenteredTextWithShadow(font, "STONE", centerX, y - 10, mass >= 75 ? 0xFFE9E4D2 : 0xFFC9C3B2);
        context.drawTexture(RenderPipelines.GUI_TEXTURED, HUD_TEXTURE, x,y,
                0,160,120,10,256,256);
        int filled=Math.round(106*MathHelper.clamp(mass,0,100)/100f);
        if(filled>0) context.drawTexture(RenderPipelines.GUI_TEXTURED, HUD_TEXTURE,x+7,y+3,
                0,mass>=75?180:176,filled,4,256,256);
        // Three subtle notches mark the four pulls; the third also marks heavy-hit readiness.
        for(int step=1;step<=3;step++) {
            int notch=x+7+Math.round(106*step/4f);
            context.fill(notch,y+3,notch+1,y+4,0xB03B382D);
            context.fill(notch,y+6,notch+1,y+7,0xB03B382D);
        }
    }

    // -----------------------------------------------------------------------
    // Ultimate charge slot (special rendering)
    // -----------------------------------------------------------------------

    private void renderUltimateSlot(DrawContext context, MinecraftClient client, ItemStack stack,
            int slotIndex, int x, int y, WandTheme theme, int accentColor, boolean isUnlocked) {
        long now        = client.world.getTime();
        int  charge     = AbstractWandItem.getUltimateCharge(stack);
        boolean isReady = charge >= 100;

        int frameSize = SLOT_SIZE;
        int renderX   = x - (frameSize / 2);
        int renderY   = y - (frameSize / 2);

        // Frame texture — use ready variant when charged
        float v = isReady && isUnlocked ? SLOT_READY_V : SLOT_COOLDOWN_V;
        float u = (float) (2 * SLOT_U_STEP); // slot index 2
        context.drawTexture(RenderPipelines.GUI_TEXTURED, HUD_TEXTURE, renderX, renderY,
            u, v, frameSize, frameSize, 256, 256);

        // Background fill
        if (!isUnlocked) {
            context.fill(renderX + 6, renderY + 6, renderX + frameSize - 6, renderY + frameSize - 6, 0xD0000000);
        } else if (charge == 0) {
            // Grayscale empty
            context.fill(renderX + 6, renderY + 6, renderX + frameSize - 6, renderY + frameSize - 6,
                withAlpha(0x403B32, 0x64));
        } else {
            context.fill(renderX + 6, renderY + 6, renderX + frameSize - 6, renderY + frameSize - 6, 0x8A000000);
        }

        // Draw theme motif
        AnimationProfile anim = isReady
            ? new AnimationProfile(1.0f + 0.3f * MathHelper.sin((float)(now * 0.25)), 1.5f, 1.0f)
            : new AnimationProfile(charge / 100.0f * 0.8f + 0.2f, 0.5f + charge / 100.0f, 0.5f + charge / 100.0f * 0.5f);
        drawThemeCooldownMotif(context, theme, slotIndex, renderX, renderY, now, anim);

        // Charge fill bar (bottom-to-top vertical fill)
        if (isUnlocked && charge > 0 && charge < 100) {
            int barInset = 6;
            int barX = renderX + barInset;
            int barW = frameSize - barInset * 2;
            int barMaxH = frameSize - barInset * 2;
            int barH = Math.round(barMaxH * (charge / 100.0f));
            int barBottom = renderY + frameSize - barInset;
            int barTop    = barBottom - barH;
            context.fill(barX, barTop, barX + barW, barBottom, withAlpha(accentColor, 0x70));
        }

        // Keep the charge label inside its slot, leaving the reserve bar unobstructed.
        if (isUnlocked && !isReady && charge > 0) {
            String label = charge + "%";
            int tw = client.textRenderer.getWidth(label);
            int bubbleY = renderY + 21;
            context.fill(x - tw / 2 - 2, bubbleY - 1, x + tw / 2 + 2, bubbleY + 9, 0xD026201C);
            context.drawText(client.textRenderer, label, x - tw / 2, bubbleY, 0xFFFFFFFF, true);
        }

        // Pulsing glow ring when ready
        if (isUnlocked && isReady) {
            float pulse = 0.5f + 0.5f * MathHelper.sin((float)(now * 0.4));
            int glowAlpha = (int)(pulse * 0x80);
            context.fill(renderX + 6, renderY + 6, renderX + frameSize - 6, renderY + frameSize - 6,
                withAlpha(accentColor, glowAlpha));
        }

        // Padlock overlay if locked
        if (!isUnlocked) {
            drawPadlock(context, x, y, frameSize, renderX, renderY);
        }
    }

    // -----------------------------------------------------------------------
    // Standard ability slot
    // -----------------------------------------------------------------------

    private void renderAbility(DrawContext context, MinecraftClient client,
            AbstractWandItem.Ability ability, int slotIndex, int x, int y,
            WandTheme theme, int accentColor, boolean isUnlocked) {
        long now = client.world.getTime();

        var data = WandCooldowns.state(client.player);
        var selectedSpell = WandSpells.find(ClientPlayerData.loadout().get(slotIndex));
        String spellId = selectedSpell == null ? "" : selectedSpell.id();

        boolean entangled = ClientPlayerData.getEntangleStacks(client.player.getId()) > 0;
        long remaining = WandCooldowns.spellRemaining(data, spellId, now, 0, entangled);
        // A ready Basic still greys briefly while the shared Basic recovery runs.
        if (selectedSpell != null && selectedSpell.category() == WandSpells.Category.BASIC)
            remaining = Math.max(remaining, WandCooldowns.basicRemaining(data, now, entangled));
        if (spellId.equals("gathered_mass")) {
            remaining = Math.max(remaining, ClientPlayerData.stoneRemaining(now));
        }
        if (spellId.equals("fire_hop")) {
            remaining = ClientPlayerData.hopRemaining(now);
        } else if (spellId.equals("flashover")) {
            remaining = ClientPlayerData.flashRemaining(now);
        } else if (spellId.equals("flamethrower") && ClientPlayerData.fireOverheated()) {
            long cool = (long)Math.ceil((ClientPlayerData.fireHeat()-com.anton.elementalwands.util.FireBuildRules.UNLOCK_HEAT)/com.anton.elementalwands.util.FireBuildRules.COOL_PER_TICK);
            remaining = Math.max(remaining, cool);
        }
        if (spellId.equals("gale_daggers")) {
            long since = now - client.player.getAttachedOrElse(com.anton.elementalwands.data.EWAttachments.GALE_LAST_LAUNCH,-1_000_000_000L);
            if (entangled) since /= 2;
            remaining = Math.max(remaining, com.anton.elementalwands.util.GaleDaggers.COOLDOWN - since);
        }
        if (spellId.equals("updraft")) {
            long since = now - client.player.getAttachedOrElse(com.anton.elementalwands.data.EWAttachments.UPDRAFT_LAST_CAST,-1_000_000_000L);
            if (entangled) since /= 2;
            remaining = Math.max(remaining, com.anton.elementalwands.util.UpdraftManager.COOLDOWN - since);
        }
        var astralState=client.player.getAttachedOrElse(com.anton.elementalwands.data.EWAttachments.ASTRAL_STATE,new net.minecraft.nbt.NbtCompound());
        if (spellId.equals("astral_double")) {
            remaining = astralState.getBoolean("active", false) ? 0 : Math.max(remaining,
                    com.anton.elementalwands.util.AstralDoubleManager.remaining(astralState, now, entangled));
        }
        var gravityState=client.player.getAttachedOrElse(com.anton.elementalwands.data.EWAttachments.GRAVITY_STATE,new net.minecraft.nbt.NbtCompound());
        if (spellId.equals("gravity_well")) {
            remaining = gravityState.getBoolean("active", false) ? 0 : Math.max(remaining,
                    com.anton.elementalwands.util.GravityWellManager.remaining(gravityState, now, entangled));
        }
        String hint = client.player.getAttachedOrElse(com.anton.elementalwands.data.EWAttachments.SPELL_HINTS,
                new net.minecraft.nbt.NbtCompound()).getString(spellId, "");
        boolean onCooldown = remaining > 0 && hint.isEmpty();
        boolean[] seen = longCooldown;
        int counted = Math.floorMod(slotIndex, seen.length);
        if (remaining > 20) seen[counted] = true;
        else if (remaining <= 0) seen[counted] = false;
        boolean isWindSecondary = spellId.equals("waylay_dash");
        int windCharges          = 0;
        int windMaxCharges       = 0;
        int windRechargeTicks    = 0;
        int windRechargeDuration = 0;
        boolean windPartial      = false;

        if (isWindSecondary) {
            windMaxCharges    = WindAbilityHandler.getDashMaxCharges();
            windCharges       = WindAbilityHandler.getDashCharges(client.player);
            windRechargeTicks = WindAbilityHandler.getDashRechargeTicks(client.player);
            windRechargeDuration = WindAbilityHandler.getDashRechargeDurationTicks();
            onCooldown        = windCharges <= 0;
            windPartial       = windCharges > 0 && windCharges < windMaxCharges;
        }

        int frameSize = SLOT_SIZE;
        int renderX   = x - (frameSize / 2);
        int renderY   = y - (frameSize / 2);

        float v = onCooldown || !isUnlocked ? SLOT_COOLDOWN_V : SLOT_READY_V;
        float u = (float) ((ability==AbstractWandItem.Ability.PRIMARY?0:1) * SLOT_U_STEP);
        context.drawTexture(RenderPipelines.GUI_TEXTURED, HUD_TEXTURE, renderX, renderY,
            u, v, frameSize, frameSize, 256, 256);

        AnimationProfile animation = isWindSecondary
            ? animationProfileForWindChargeState(windCharges, windMaxCharges)
            : animationProfileForState(onCooldown);

        if (onCooldown) {
            context.fill(renderX + 6, renderY + 6, renderX + frameSize - 6, renderY + frameSize - 6, 0x8A000000);
        } else if (windPartial) {
            context.fill(renderX + 6, renderY + 6, renderX + frameSize - 6, renderY + frameSize - 6,
                withAlpha(accentColor, 0x48));
        } else {
            context.fill(renderX + 6, renderY + 6, renderX + frameSize - 6, renderY + frameSize - 6,
                withAlpha(accentColor, 0x32));
        }

        drawThemeCooldownMotif(context, theme, slotIndex, renderX, renderY, now, animation);

        if (isWindSecondary) {
            drawWindDashPips(context, renderX, renderY, windCharges, windMaxCharges,
                windRechargeTicks, windRechargeDuration, now);
        } else if (!hint.isEmpty()) {
            context.drawText(client.textRenderer,hint,x-client.textRenderer.getWidth(hint)/2,renderY+23,0xFFFFFFFF,true);
        } else if (spellId.equals("gravity_well") && gravityState.getBoolean("active",false)) {
            long expires=gravityState.getLong("expires",0);
            String label=gravityState.getBoolean("collapsing",false) ? "BURST" : expires==0 ? "TOSS" : "PULL "+Math.max(0,(expires-now+19)/20);
            context.drawText(client.textRenderer,label,x-client.textRenderer.getWidth(label)/2,renderY+23,0xFFE4CAFF,true);
        } else if (spellId.equals("astral_double") && astralState.getBoolean("active",false)) {
            long expires=astralState.getLong("expires",0);
            String label=expires==0 ? "TOSS" : String.valueOf(Math.max(0,(expires-now+19)/20));
            context.drawText(client.textRenderer,label,x-client.textRenderer.getWidth(label)/2,renderY+23,0xFFE4CAFF,true);
        } else if (spellId.equals("gale_daggers") && client.player.getAttachedOrElse(com.anton.elementalwands.data.EWAttachments.GALE_PREPARED,0)>0) {
            context.drawText(client.textRenderer,"READY",renderX+7,renderY+23,0xFFFFFFFF,true);
        } else if (onCooldown && seen[counted] && isUnlocked) {
            String digit  = String.valueOf((int) Math.ceil(remaining / 20.0));
            int txtWidth  = client.textRenderer.getWidth(digit);
            int bubbleY   = renderY + 21;
            context.fill(x - (txtWidth / 2) - 2, bubbleY - 1, x + (txtWidth / 2) + 2, bubbleY + 9, 0xD026201C);
            context.drawText(client.textRenderer, digit, x - (txtWidth / 2), bubbleY, 0xFFFFFFFF, true);
        }

        if (!isUnlocked) {
            context.fill(renderX + 6, renderY + 6, renderX + frameSize - 6, renderY + frameSize - 6, 0xD0000000);
            drawPadlock(context, x, y, frameSize, renderX, renderY);
        }
    }

    // -----------------------------------------------------------------------
    // Padlock helper
    // -----------------------------------------------------------------------

    private void drawPadlock(DrawContext context, int x, int y, int frameSize, int renderX, int renderY) {
        int padX = renderX + frameSize / 2;
        int padY = renderY + frameSize / 2;
        context.fill(padX - 4, padY,     padX + 4, padY + 6, 0xFFAF8145); // body
        context.fill(padX - 3, padY - 4, padX + 3, padY - 3, 0xFFE2C18A); // shackle top
        context.fill(padX - 3, padY - 3, padX - 2, padY,     0xFFE2C18A); // shackle left
        context.fill(padX + 2, padY - 3, padX + 3, padY,     0xFFE2C18A); // shackle right
        context.fill(padX - 1, padY + 2, padX + 1, padY + 4, 0xFF30251E); // keyhole
    }

    // -----------------------------------------------------------------------
    // Wind dash pips
    // -----------------------------------------------------------------------

    private void drawWindDashPips(DrawContext context, int renderX, int renderY,
            int charges, int maxCharges, int rechargeTicks, int rechargeDuration, long now) {
        int pipSize   = 3;
        int pipGap    = 2;
        int totalWidth = (maxCharges * pipSize) + ((maxCharges - 1) * pipGap);
        int startX    = renderX + ((SLOT_SIZE - totalWidth) / 2);
        int pipY      = renderY + SLOT_SIZE - 8;

        for (int i = 0; i < maxCharges; i++) {
            int pipX         = startX + (i * (pipSize + pipGap));
            boolean isFilled = i < charges;
            boolean isRecharging = !isFilled && charges < maxCharges && i == charges;

            int borderColor = 0xCC1B242A;
            int fillColor   = isFilled ? 0xFFD1F6FF : 0x7A41505A;

            if (isRecharging) {
                float pulse        = 0.5f + 0.5f * (float) Math.sin((now + i * 6L) * 0.45f);
                float refillProg   = rechargeDuration <= 0 ? 0.0f
                    : clamp01(rechargeTicks / (float) rechargeDuration);
                float alphaScale   = 0.35f + (pulse * 0.45f) + (refillProg * 0.2f);
                fillColor          = scaledAlpha(0xD8BDE9FF, alphaScale);
            }

            context.fill(pipX - 1, pipY - 1, pipX + pipSize + 1, pipY + pipSize + 1, borderColor);
            context.fill(pipX,     pipY,      pipX + pipSize,     pipY + pipSize,     fillColor);
        }
    }

    // -----------------------------------------------------------------------
    // Theme motifs
    // -----------------------------------------------------------------------

    private void drawThemeCooldownMotif(DrawContext context, WandTheme theme, int slotIndex,
            int renderX, int renderY, long now, AnimationProfile animation) {
        switch (theme) {
            case FIRE  -> drawFireCooldown(context, slotIndex, renderX, renderY, now, animation);
            case NATURE -> drawNatureCooldown(context, slotIndex, renderX, renderY, now, animation);
            case WIND  -> drawWindCooldown(context, slotIndex, renderX, renderY, now, animation);
            case STONE -> drawStoneCooldown(context, slotIndex, renderX, renderY, now, animation);
            case SPACE -> drawSpaceCooldown(context, slotIndex, renderX, renderY, now, animation);
            case MANA  -> { /* fractured — intentionally blank */ }
        }
    }

    private void drawFireCooldown(DrawContext context, int slotIndex, int renderX, int renderY,
            long now, AnimationProfile animation) {
        var spell=com.anton.elementalwands.data.WandSpells.find(ClientPlayerData.loadout().get(slotIndex));
        com.anton.elementalwands.client.SpellIcons.draw(context,spell,renderX+6,renderY+6,24);

        // A restrained two-pixel pulse keeps a ready Fire slot alive without
        // obscuring its spell-specific glyph.
        int pulse = (int) ((now * (0.55f + animation.speed)) % 21L);
        int emberX = renderX + 6 + pulse;
        context.fill(emberX, renderY + 28, emberX + 2, renderY + 29,
                scaledAlpha(0xCCFF9A32, animation.alpha));
    }

    private void drawNatureCooldown(DrawContext context, int slotIndex, int renderX, int renderY,
            long now, AnimationProfile animation) {
        var spell = com.anton.elementalwands.data.WandSpells.find(ClientPlayerData.loadout().get(slotIndex));
        com.anton.elementalwands.client.SpellIcons.draw(context, spell, renderX + 6, renderY + 6, 24);

        int pollenCount = Math.max(2, Math.round(4 * animation.density));
        for (int i = 0; i < pollenCount; i++) {
            int px = renderX + 8 + (int) ((now * animation.speed + slotIndex * 9L + i * 11L) % 18L);
            int py = renderY + 9 + (int) (((now * (0.4f + animation.speed * 0.7f)) + i * 5L) % 16L);
            context.fill(px, py, px + 1, py + 1, scaledAlpha(0xCCDDBD57, animation.alpha));
        }
    }

    private void drawWindCooldown(DrawContext context, int slotIndex, int renderX, int renderY,
            long now, AnimationProfile animation) {
        var spell = WandSpells.find(ClientPlayerData.loadout().get(slotIndex));
        com.anton.elementalwands.client.SpellIcons.draw(context, spell, renderX + 6, renderY + 6, 24);

        // A single pearl-white streamline supplies motion without turning the
        // icon cyan or covering the charge pips used by Waylay Dash.
        int streamX = renderX + 7
                + (int) ((now * (0.7f + animation.speed)) % 20L);
        context.fill(streamX, renderY + 29, streamX + 3, renderY + 30,
                scaledAlpha(0xB8F4F2EC, animation.alpha));
    }

    private void drawStoneCooldown(DrawContext context, int slotIndex, int renderX, int renderY,
            long now, AnimationProfile animation) {
        var spell = WandSpells.find(ClientPlayerData.loadout().get(slotIndex));
        com.anton.elementalwands.client.SpellIcons.draw(context, spell, renderX + 6, renderY + 6, 24);

        int dustCount = Math.max(2, Math.round(3 * animation.density));
        for (int i = 0; i < dustCount; i++) {
            int px = renderX + 9 + (int) ((now * (0.4f + animation.speed * 0.8f) + slotIndex * 5L + i * 9L) % 16L);
            int py = renderY + 23 + (i % 2);
            context.fill(px, py, px + 1, py + 1, scaledAlpha(0xB0BDC8C4, animation.alpha));
        }
    }

    private void drawSpaceCooldown(DrawContext context, int slotIndex, int renderX, int renderY,
            long now, AnimationProfile animation) {
        var spell = WandSpells.find(ClientPlayerData.loadout().get(slotIndex));
        com.anton.elementalwands.client.SpellIcons.draw(context, spell, renderX + 6, renderY + 6, 24);

        int centerX = renderX + (SLOT_SIZE / 2);
        int centerY = renderY + (SLOT_SIZE / 2);
        int orbitMotes = Math.max(2, Math.round(4 * animation.density));
        for (int i = 0; i < orbitMotes; i++) {
            double theta  = (now * (0.07 + animation.speed * 0.07)) + slotIndex * 0.9 + i * (Math.PI * 2.0 / orbitMotes);
            double radius = 10.0 + (i % 2);
            int px = centerX + (int) Math.round(Math.cos(theta) * radius);
            int py = centerY + (int) Math.round(Math.sin(theta * 1.2) * radius * 0.6);
            int color = (i % 2 == 0) ? scaledAlpha(0xCCB894FF, animation.alpha)
                                     : scaledAlpha(0x889D8DFF, animation.alpha);
            context.fill(px, py, px + 1, py + 1, color);
        }
    }

    // -----------------------------------------------------------------------
    // Utilities
    // -----------------------------------------------------------------------

    private AnimationProfile animationProfileForState(boolean onCooldown) {
        return onCooldown ? new AnimationProfile(1.0f, 1.0f, 1.0f)
                         : new AnimationProfile(0.55f, 0.55f, 0.6f);
    }

    private AnimationProfile animationProfileForWindChargeState(int charges, int maxCharges) {
        if (charges <= 0)         return animationProfileForState(true);
        if (charges < maxCharges) return new AnimationProfile(0.78f, 0.78f, 0.8f);
        return animationProfileForState(false);
    }

    private int scaledAlpha(int color, float alphaScale) {
        int alpha  = (color >>> 24) & 0xFF;
        int scaled = Math.max(0, Math.min(255, Math.round(alpha * alphaScale)));
        return (scaled << 24) | (color & 0x00FFFFFF);
    }

    private float clamp01(float value) {
        return Math.max(0.0f, Math.min(1.0f, value));
    }

    private WandTheme resolveTheme(WizardAffinity affinity) {
        return switch (affinity) {
            case FIRE  -> WandTheme.FIRE;
            case NATURE -> WandTheme.NATURE;
            case WIND  -> WandTheme.WIND;
            case STONE -> WandTheme.STONE;
            case SPACE -> WandTheme.SPACE;
            case NONE  -> WandTheme.MANA;
        };
    }

    private int getThemeAccent(WandTheme theme) {
        return switch (theme) {
            case FIRE  -> 0xE0842C;
            case NATURE -> 0x7FD36B;
            case WIND  -> 0xEEEDE7;
            case STONE -> 0xBCC7C3;
            case SPACE -> 0xB29DFF;
            case MANA  -> 0xAAAAAA;
        };
    }

    private int withAlpha(int rgb, int alpha) {
        return (alpha << 24) | (rgb & 0x00FFFFFF);
    }

    private static final Identifier FLIGHT_LEAVES = Identifier.of("elementalwands", "textures/gui/flight_leaves.png");
    private static final Identifier FLIGHT_GUSTS = Identifier.of("elementalwands", "textures/gui/flight_gusts.png");
    private static final Identifier FLIGHT_EMBERS = Identifier.of("elementalwands", "textures/gui/flight_embers.png");
    private static final Identifier FLIGHT_STARS = Identifier.of("elementalwands", "textures/gui/flight_stars.png");
    private static final int SLIDE_TICKS = 6;
    private PlayerEntity flightRider;
    private Identifier flightTexture;
    private int previousFlightTicks, flightTicks;

    private static Identifier landingTexture(PlayerEntity rider) {
        // A friend's flower or vine can catch a caster of any element.
        if (rider.getAttachedOrElse(EWAttachments.SPRINGBLOOM_FLIGHT, false)) return FLIGHT_LEAVES;
        var cue = rider.getAttached(EWAttachments.LANDING_CUE);
        return switch (cue) {
            case null -> null;
            case UPDRAFT, ZEPHYR -> FLIGHT_GUSTS;
            case LEAP -> FLIGHT_EMBERS;
            case DASH, PURPLE -> !rider.isOnGround() && rider.hasStatusEffect(StatusEffects.SLOW_FALLING)
                    ? (cue == LandingCue.DASH ? FLIGHT_GUSTS : FLIGHT_STARS) : null;
        };
    }

    /** Reverse the same slide from its current position on a quick re-launch. Only the HUD lingers. */
    public void tickFlight(MinecraftClient client) {
        var rider = client.player != null && client.player.isAlive() && !client.player.isSpectator() ? client.player : null;
        if (rider != flightRider) {
            flightRider = rider;
            previousFlightTicks = flightTicks = 0;
        }
        if (rider == null || client.isPaused()) return;
        previousFlightTicks = flightTicks;
        var texture = landingTexture(rider);
        if (texture != null) {
            flightTexture = texture;
            flightTicks = Math.min(SLIDE_TICKS, flightTicks + 1);
        } else if (rider.isOnGround() || flightTexture == FLIGHT_LEAVES) {
            flightTicks = Math.max(0, flightTicks - 1);
        } else {
            // A timer or interrupted spell can leave a real fall ahead. Don't signal safety during it.
            previousFlightTicks = flightTicks = 0;
        }
    }

    private void landingVignette(DrawContext g, float delta) {
        int w = g.getScaledWindowWidth(), h = g.getScaledWindowHeight();
        int width = Math.min(Math.round(h * 128f / 216), w * 3 / 8);
        int cap = Math.round(width * 52f / 128);
        float progress = (previousFlightTicks + (flightTicks - previousFlightTicks) * delta) / SLIDE_TICKS;
        float remaining = (1 - progress) * (1 - progress);
        int tint = scaledAlpha(0xFFFFFFFF, 1 - remaining);
        for (int side = 0; side < 2; side++) {
            int x = side == 0 ? 0 : w - width;
            float u = side * 128;
            float inset = (side == 0 ? -1 : 1) * width * .27f * remaining;
            float rise = cap * .7f * remaining;
            var pose = g.getMatrices();
            pose.pushMatrix();
            pose.translate(0, -rise);
            g.drawTexture(RenderPipelines.GUI_TEXTURED, flightTexture, x, 0, u, 216, width, cap, 128, 52, 256, 320, tint);
            pose.translate(0, 2 * rise);
            g.drawTexture(RenderPipelines.GUI_TEXTURED, flightTexture, x, h - cap, u, 268, width, cap, 128, 52, 256, 320, tint);
            pose.translate(inset, -rise);
            g.drawTexture(RenderPipelines.GUI_TEXTURED, flightTexture, x, 0, u, 0, width, h, 128, 216, 256, 320, tint);
            pose.popMatrix();
        }
    }

    private enum WandTheme { FIRE, NATURE, WIND, STONE, SPACE, MANA }

    private record AnimationProfile(float alpha, float speed, float density) {}
}
