package com.anton.elementalwands.client;

import com.anton.elementalwands.data.ElementStyle;
import com.anton.elementalwands.client.blockink.CopyForming;
import com.anton.elementalwands.data.WizardAffinity;
import com.anton.elementalwands.entity.firstwizard.FirstWizardEntity;
import com.anton.elementalwands.entity.firstwizard.FirstWizardRules;
import com.anton.elementalwands.entity.firstwizard.GreedName;
import com.google.common.collect.MapMaker;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Language;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * The nameplate over the copy, in the form of a player's (client/WizardNameplate): an upper line "[emblem] Element ·
 * Level N" over the name. Only "Level" is readable. The emblem flickers between the emblems of its width, and the
 * element, the number and the name are Minecraft's obfuscated text, changing every frame. The name reads GREED for a
 * moment the first time this client shows it, then glitches letter by letter ({@link GreedName}).
 *
 * <p>In the intro it forms with the copy: as the pour builds its arms and head it fades in over it, every character
 * scrambled, and the letters of "Level" settle one by one as the head finishes. The name stays scrambled until the
 * title card, reads GREED with the card and glitches with it, and then stays glitched into the fight.</p>
 *
 * <p>The tell: while a spell forms, up to just after its release, the element shows clearly with its own emblem and
 * colour, as on a player's nameplate. The ink moves of phase two have no element and keep it glitched.</p>
 *
 * <p>It follows a player's nameplate rules where they apply: hidden past 64 blocks, with the HUD hidden and while
 * invisible. It is also hidden during the change at half health and during any other boss's cinematic.
 * {@code FirstWizardRenderer} calls it.</p>
 *
 * <p>Unlike a player's, it is drawn just after the boss's ink effects, over everything and full-bright: a spell forming
 * over the copy's head (a Fireball, a Gravity Well) and its tentacles otherwise covered the very line that tells what is
 * coming, and the End's dark dimmed it. So it also shows through walls. Particles drawn later can still cross it.</p>
 */
@Environment(EnvType.CLIENT)
public final class GreedNameplate {
    /** The name's colour, the intro card's pale violet; the scrambled parts of the upper line, the ink's violet. */
    private static final int NAME_COLOUR = 0xE6D2FF, GLITCH_COLOUR = 0x9A4DFF;
    /** As on a player's nameplate. */
    private static final int LEVEL_COLOUR = 0xE8E8E8, LINE_PIXELS = 10;
    private static final double RANGE = 64;
    /** When each copy's nameplate first showed on this client, in world ticks: its name's reveal runs from then. */
    private static final Map<FirstWizardEntity, Long> FIRST_SHOWN = new MapMaker().weakKeys().makeMap();
    /** Placeholders the scramble replaces with glyphs of the same widths. */
    private static final String SCRAMBLED_ELEMENT = "?????", SCRAMBLED_LEVEL = "???";
    private static final Text SCRAMBLED_EMBLEM = Text.literal(ElementStyle.emblem(WizardAffinity.FIRE)).setStyle(ElementStyle.EMBLEM.withObfuscated(true));
    private static final Text HIDDEN = title(SCRAMBLED_EMBLEM, scrambled(SCRAMBLED_ELEMENT));
    private static final Text[] TOLD = new Text[FirstWizardRules.Element.values().length];
    /**
     * In the intro the plate condenses as the copy does, from this much formed (its arms are done and its head is
     * forming) until it is whole: over the first {@link #FADE} of that it fades in, over the rest "Level" settles.
     */
    private static final float PLATE_FROM = .7f, FADE = .45f;
    /** Once a plate has formed in an intro, its name counts as shown this long ago: it stays glitched in the fight. */
    private static final long AFTER_INTRO = 100_000;
    /** The plates the copies' renderers asked for this frame, drawn just after the ink. */
    private record Plate(Vec3d at, Text name, Text title, float alpha) {}
    private static final List<Plate> FRAME = new ArrayList<>();

    private GreedNameplate() {}

    /**
     * From client initialization, after {@code InkEffects.register()}: the plates are drawn in the same stage as the ink
     * effects and just after them (a stage's listeners run in the order they were registered). Drawn any earlier, the ink
     * covers them; the debug stage proved too early in the fixture.
     */
    public static void register() {
        WorldRenderEvents.BEFORE_TRANSLUCENT.register(context -> {
            if (FRAME.isEmpty()) return;
            var client = MinecraftClient.getInstance();
            net.minecraft.client.render.Camera view = client.gameRenderer.getCamera();
            Vec3d camera = view.getPos();
            MatrixStack matrices = context.matrices();
            VertexConsumerProvider consumers = context.consumers();
            int background = (int) (client.options.getTextBackgroundOpacity(.25f) * 255) << 24;
            for (Plate plate : FRAME) {
                // Text alpha under 4 would draw opaque (TextRenderer treats it as unset).
                int alpha = Math.round(plate.alpha * 255);
                if (alpha < 5) continue;
                int colour = alpha << 24 | 0xFFFFFF, shade = Math.round((background >>> 24) * plate.alpha) << 24;
                // As vanilla places a label: half a block over the name tag's point, facing the camera, at its scale.
                matrices.push();
                matrices.translate(plate.at.x - camera.x, plate.at.y - camera.y, plate.at.z - camera.z);
                matrices.multiply(view.getRotation());
                matrices.scale(.025f, -.025f, .025f);
                Matrix4f matrix = matrices.peek().getPositionMatrix();
                draw(client.textRenderer, plate.name, 0, matrix, consumers, colour, shade);
                if (plate.title != null) draw(client.textRenderer, plate.title, -LINE_PIXELS, matrix, consumers, colour, shade);
                matrices.pop();
            }
            FRAME.clear();
            if (consumers instanceof VertexConsumerProvider.Immediate immediate) immediate.draw();
        });
    }

    /** Whether the nameplate shows, at this squared distance from the camera. */
    public static boolean shown(FirstWizardEntity copy, double squaredDistance) {
        if (copy.isInvisible() || squaredDistance >= RANGE * RANGE || copy.phase() == FirstWizardEntity.CHANGING) return false;
        // Its own intro shows it forming; any other cinematic hides it. A cinematic hides the HUD option for its frames,
        // so in the intro it follows the player's own F1 instead.
        if (BossIntroCamera.cinematic()) {
            if (!FirstWizardIntroClient.cinematic() || BossIntroCamera.ownHudHidden()) return false;
        } else if (!MinecraftClient.isHudEnabled()) return false;
        return forming(copy, delta()) > 0;
    }

    /** How far the plate has formed, 0 to 1: it condenses with the copy in the intro, and is whole outside one. */
    public static float forming(FirstWizardEntity copy, float delta) {
        return MathHelper.clamp((CopyForming.formed(copy, delta) - PLATE_FROM) / (1 - PLATE_FROM), 0, 1);
    }

    /** How opaque the plate is: it fades in as it starts to form. */
    public static float alpha(FirstWizardEntity copy, float delta) {
        float fade = MathHelper.clamp(forming(copy, delta) / FADE, 0, 1);
        return fade * fade * (3 - 2 * fade);
    }

    /**
     * The name line, which only flashes GREED: in the intro, scrambled while it forms and flashing as the title card
     * starts to come in; otherwise flashing when it first shows here. Glitched for good after that.
     */
    public static Text name(FirstWizardEntity copy) {
        long now = copy.getEntityWorld().getTime();
        double t = FirstWizardIntroClient.sceneCopy() == copy.getId() ? FirstWizardIntroClient.sceneTime(delta()) : -1;
        if (t >= 0) {
            FIRST_SHOWN.put(copy, now - AFTER_INTRO);
            double sinceTitle = t - FirstWizardIntroClient.scene().beat("title");
            return GreedName.text(sinceTitle < 0 ? GreedName.ALL : GreedName.FLASH.mask(sinceTitle)).withColor(NAME_COLOUR);
        }
        long first = FIRST_SHOWN.computeIfAbsent(copy, unused -> now);
        return GreedName.text(GreedName.FLASH.mask(now - first)).withColor(NAME_COLOUR);
    }

    /** The upper line: still forming, glitched, or the element of the spell it is about to cast. */
    public static Text title(FirstWizardEntity copy, float delta) {
        float forming = forming(copy, delta);
        if (forming < 1) return formingTitle(MathHelper.clamp((forming - FADE) / (1 - FADE), 0, 1));
        FirstWizardRules.Element element = GreedName.tell(FirstWizardRules.Move.byId(copy.castMove()), copy.castAge(delta), copy.castRelease());
        if (element == null) return HIDDEN;
        Text told = TOLD[element.ordinal()];
        if (told == null) {
            WizardAffinity affinity = WizardAffinity.valueOf(element.name());
            // Uncoloured emblem, so it keeps its own colours.
            TOLD[element.ordinal()] = told = title(ElementStyle.emblemText(affinity), ElementStyle.colouredName(affinity));
        }
        return told;
    }

    /** From the copy's render: both lines at its name tag's point, the name where vanilla puts one, the upper line above. */
    public static void submit(EntityRenderState state, Text title, float alpha) {
        if (state.displayName == null || state.nameLabelPos == null) return;
        FRAME.add(new Plate(new Vec3d(state.x + state.nameLabelPos.x, state.y + state.nameLabelPos.y + .5, state.z + state.nameLabelPos.z),
                state.displayName, title, alpha));
    }

    /** One line, centred, on its background, over everything and full-bright. */
    private static void draw(TextRenderer font, Text text, int y, Matrix4f matrix, VertexConsumerProvider consumers, int colour, int background) {
        font.draw(text, -font.getWidth(text) / 2f, y, colour, false, matrix, consumers, TextRenderer.TextLayerType.SEE_THROUGH, background,
                LightmapTextureManager.MAX_LIGHT_COORDINATE);
    }

    private static float delta() { return MinecraftClient.getInstance().getRenderTickCounter().getTickProgress(false); }

    /**
     * The upper line while it forms in the intro: everything scrambled, the letters of "Level" (as the language writes
     * it) settling one by one, in a scattered order, as {@code settled} goes from 0 to 1.
     */
    private static Text formingTitle(float settled) {
        String template = Language.getInstance().get("nameplate.elementalwands.level");
        String[] parts = template.split("%(\\d+\\$)?s", 2);
        MutableText level = Text.empty().withColor(LEVEL_COLOUR).append(settling(parts[0], settled));
        if (parts.length > 1) level.append(scrambled(SCRAMBLED_LEVEL)).append(settling(parts[1], settled));
        return Text.empty()
                .append(SCRAMBLED_EMBLEM)
                .append(" ")
                .append(scrambled(SCRAMBLED_ELEMENT))
                .append(Text.literal(" · ").withColor(LEVEL_COLOUR))
                .append(level);
    }

    /** These words with the share {@code settled} of their letters readable and the rest scrambled. */
    private static Text settling(String words, float settled) {
        int letters = 0;
        for (int i = 0; i < words.length(); i++) if (!Character.isWhitespace(words.charAt(i))) letters++;
        int readable = (int) Math.floor(settled * letters + 1e-4);
        MutableText text = Text.empty();
        int letter = 0;
        for (int i = 0; i < words.length(); i++) {
            char c = words.charAt(i);
            MutableText piece = Text.literal(String.valueOf(c));
            // A scattered but fixed order: letter k settles (3k + 1) mod n-th, which visits every letter when 3 does not
            // divide n ("Level": e, L, v, l, e); left to right otherwise.
            int rank = letters % 3 != 0 ? (letter * 3 + 1) % letters : letter;
            boolean readableHere = Character.isWhitespace(c) || rank < readable;
            if (!Character.isWhitespace(c)) letter++;
            text.append(readableHere ? piece : piece.formatted(Formatting.OBFUSCATED));
        }
        return text;
    }

    private static Text title(Text emblem, Text element) {
        return Text.empty()
                .append(emblem)
                .append(" ")
                .append(element)
                .append(Text.literal(" · ").withColor(LEVEL_COLOUR))
                .append(Text.translatable("nameplate.elementalwands.level", scrambled(SCRAMBLED_LEVEL)).withColor(LEVEL_COLOUR));
    }

    private static MutableText scrambled(String placeholder) {
        return Text.literal(placeholder).formatted(Formatting.OBFUSCATED).withColor(GLITCH_COLOUR);
    }
}
