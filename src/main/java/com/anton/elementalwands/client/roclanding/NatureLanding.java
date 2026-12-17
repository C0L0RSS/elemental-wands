package com.anton.elementalwands.client.roclanding;

import static com.anton.elementalwands.client.roclanding.L.*;

import com.anton.elementalwands.client.blocknature.BlockNatureKit;
import com.anton.elementalwands.client.blocknature.BlockNatureMesh;
import com.anton.elementalwands.client.renderer.NatureMeshes;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.Vec3d;

/**
 * Nature's landing (art/storm_roc/intro/nature_landing.py; its effects are natureSolids,
 * natureSnow, natureTrail, natureGlow and natureHud in animatic.js): a Springbloom pod pitched into
 * the snow bursts open and bounces them high, a short bullet time, then Vine Swing pulls them down
 * into a skid that kicks up snow. The bake's columns are the n_ ones.
 */
public final class NatureLanding implements RocLanding {
    private record Piece(double[] col, double size, double flat) {}
    private static final Piece KERNEL = new Piece(v(1, .8, .15), .05, 1), GOLD = new Piece(v(.93, .61, .08), .045, 1),
            LEAF = new Piece(v(.47, .89, .19), .11, .2), DARK_LEAF = new Piece(v(.19, .72, .13), .1, .2),
            SNOW = new Piece(v(.93, .95, 1), .07, .8), CHUNK = new Piece(v(.85, .88, .94), .13, .8),
            PINK = new Piece(v(1, .55, .72), .08, .15), CREAM = new Piece(v(1, .97, .92), .08, .15);
    private record Kind(int n, double life, double out0, double out1, double up0, double up1, double g, Piece[] pieces) {}
    private static final Map<String, Kind> BURSTS = Map.of(
            "pollen", new Kind(40, 36, 1.2, 3.6, 3, 6.5, 9, new Piece[]{KERNEL, KERNEL, GOLD, LEAF, DARK_LEAF, PINK}),
            "bounce", new Kind(30, 32, 2, 5, 2, 5, 9, new Piece[]{KERNEL, GOLD, LEAF, LEAF, DARK_LEAF, PINK, CREAM}),
            "launch", new Kind(40, 34, .5, 2, 8, 14, 14, new Piece[]{KERNEL, GOLD, LEAF, PINK}),
            "bite", new Kind(34, 30, 1, 3.4, 2, 6, 10, new Piece[]{SNOW, SNOW, CHUNK, LEAF}));

    private record Burst(double clock, String kind, double[] at) {}
    private record Slide(double[] from, double[] to, double c0, double c1) {
        double[] point(double ft) { double u = clamp((ft - c0) / (c1 - c0), 0, 1); return lerp(from, to, 1 - Math.pow(1 - u, 3)); }
    }

    private List<Burst> bursts;
    private Slide slide;
    private double[] pad;

    private void load(Scene s) {
        if (bursts != null) return;
        JsonObject f = s.facts();
        bursts = new ArrayList<>();
        for (JsonElement e : f.getAsJsonArray("bursts")) {
            JsonObject o = e.getAsJsonObject();
            bursts.add(new Burst(o.get("clock").getAsDouble(), o.get("kind").getAsString(), Scene.vec(o.getAsJsonArray("at"))));
        }
        JsonObject sl = f.getAsJsonObject("slide");
        slide = new Slide(Scene.vec(sl.getAsJsonArray("from")), Scene.vec(sl.getAsJsonArray("to")), sl.get("c0").getAsDouble(), sl.get("c1").getAsDouble());
        pad = Scene.vec(f.getAsJsonArray("pad"));
    }

    @Override public void draw(Scene s) {
        load(s);
        double[] tip = s.pt("n_wtip");
        solids(s, tip);
        snow(s);
        trail(s);
        glow(s, tip);
    }

    // ------------------------------------------------------------------ solids

    private void solids(Scene s, double[] tip) {
        LandingMesh m = s.mesh();
        double ground = s.ground(), ft = s.ft(), t = s.t();
        double open = s.col("n_open"), wilt = s.col("n_wilt");
        // The Springbloom: popping open, dipping under you and springing back past full; wilting later.
        if (open > 0 && wilt < 1) {
            double k = .35 + .65 * open, sq = s.col("n_squash"), wide = 1 / Math.sqrt(Math.max(.3, sq));
            double[] place = mul(t(pad[0], pad[1] - .25 * wilt, pad[2]), s(k * wide, Math.max(.02, open) * sq * (1 - .85 * wilt), k * wide));
            m.placeMesh(NatureMeshes.mesh(wilt > 0 ? "springbloom_wilt" : "springbloom_pad"), place, id());
        }
        // The pod, spinning down off the wand.
        if (s.col("n_pod_on") > .5) {
            double[] spin = mul(ry(t * .55), rx(t * .8));
            m.placeMesh(NatureMeshes.mesh("springbloom_pod"), mul(L.t(s.pt("n_pod")), spin, L.s(1.5)), spin);
        }
        // Leaves spiral into the wand during the Springbloom pitch.
        double glow = s.col("n_glow"), vineShown = s.col("n_vine");
        if (glow > .12) for (int k = 0; k < 10; k++) {
            double ph = (ft * .05 + k / 10.0) % 1, r = .1 + 1.1 * (1 - ph), a = k * 2.4 + ft * .3 + ph * 5;
            double[] c = add(tip, Math.cos(a) * r, Math.sin(a * 1.3) * r * .45, Math.sin(a) * r);
            double z = .07 * glow * Math.sin(Math.PI * ph);
            if (z > .004) m.box(v(-z, -z * .2, -z * 1.7), v(z, z * .2, z * 1.7), k % 2 != 0 ? LEAF.col : DARK_LEAF.col, mul(L.t(c), ry(a), rx(a * .7)));
        }
        // The track already extends and retracts the tether. Use its endpoints on the spell's mesh.
        if (vineShown > .02) {
            Vec3d origin = vec(m.origin);
            var vine = new BlockNatureMesh(vec(m.camera), false, false, ft / 20, MinecraftClient.getInstance().world);
            double age = Math.max(0, s.fxAge(s.track().beat("shoot"))) / 20;
            BlockNatureKit.vine(vine, origin.add(vec(tip)), origin.add(s.track().points("n_tip", t)), age);
            if (!vine.isEmpty()) m.spellSolids = vine::emit;
        }
        slideSnow(m, ft, ground);
        // Kernels, leaves and snow chunks thrown out by each burst.
        for (Burst b : bursts) {
            Kind kind = BURSTS.get(b.kind);
            if (kind == null) continue;
            double age = ft - b.clock;
            if (age < 0 || age > kind.life) continue;
            double sec = age / 20;
            for (int i = 0; i < kind.n; i++) {
                final int n = i;
                java.util.function.DoubleUnaryOperator r = k -> hash(b.clock * 1.37 + n * 7.1 + k * 3.3);
                double a = r.applyAsDouble(0) * Math.PI * 2, out = kind.out0 + r.applyAsDouble(1) * (kind.out1 - kind.out0);
                double upv = kind.up0 + r.applyAsDouble(2) * (kind.up1 - kind.up0);
                double[] p = v(b.at[0] + Math.cos(a) * (.2 + out * sec), Math.max(ground + .04, b.at[1] + upv * sec - kind.g * sec * sec / 2), b.at[2] + Math.sin(a) * (.2 + out * sec));
                Piece piece = kind.pieces[(int) Math.floor(r.applyAsDouble(4) * kind.pieces.length)];
                double fade = 1 - smooth((age - kind.life * .6) / (kind.life * .4)), z = piece.size * fade;
                if (z < .005) continue;
                double[] place = mul(L.t(p), ry(a + age * .3 * (r.applyAsDouble(5) - .5)), rx(age * .25 * (r.applyAsDouble(6) - .5)));
                m.box(v(-z, -z * piece.flat, -z * .7), v(z, z * piece.flat, z * .7), piece.col, place);
            }
        }
    }

    private static Vec3d vec(double[] p) { return new Vec3d(p[0], p[1], p[2]); }

    /** Snow sprays from the player's feet and settles after the skid. */
    private void slideSnow(LandingMesh m, double ft, double ground) {
        Slide sl = slide;
        if (ft < sl.c0 || ft > sl.c1 + 22) return;
        double[] dir = norm(sub(sl.to, sl.from)), side = norm(cross(dir, v(0, 1, 0)));
        for (int k = 0; k < 36; k++) {  // snow sprayed out from your feet, less as you slow
            double tk = sl.c0 + k * (sl.c1 - sl.c0) / 36, age = ft - tk;
            if (age < 0 || age > 22) continue;
            double power = Math.pow(1 - k / 36.0, 1.5), sec = age / 20;
            double[] origin = sl.point(tk);
            for (int j = 0; j < 4; j++) {
                final int kk = k, jj = j;
                java.util.function.DoubleUnaryOperator r = q -> hash(kk * 13.1 + jj * 3.7 + q);
                double sgn = j % 2 != 0 ? 1 : -1;
                double[] vel = add(add(scale(side, sgn * (2 + 3 * r.applyAsDouble(1)) * power), scale(dir, (2 + 3 * r.applyAsDouble(2)) * power)), v(0, (2 + 4 * r.applyAsDouble(3)) * power, 0));
                double[] p = add(origin, scale(vel, sec));
                p[1] = Math.max(ground + .04, ground + .1 + vel[1] * sec - 5 * sec * sec);
                double z = (.05 + .06 * r.applyAsDouble(4)) * (1 - age / 22);
                if (z < .005) continue;
                m.box(v(-z, -z * .8, -z), v(z, z * .8, z), j % 3 != 0 ? v(.93, .95, 1) : v(.85, .88, .94), mul(L.t(p), ry(r.applyAsDouble(5) * 6 + age * .2)));
            }
        }
    }

    // ------------------------------------------------------------------ air and light

    /** Soft clouds: the snow ring round the bite, the bounce's and launch's pollen, snow off the slide. */
    private void snow(Scene s) {
        LandingMesh m = s.mesh();
        double ground = s.ground(), ft = s.ft();
        for (Burst b : bursts) {
            double[] ring = switch (b.kind) {
                case "bite" -> new double[]{12, 34, 2.4, .8};
                case "bounce" -> new double[]{16, 30, 3.2, .7};
                case "launch" -> new double[]{8, 20, 1.4, .55};
                default -> null;
            };
            if (ring == null) continue;
            double age = ft - b.clock;
            if (age < 0 || age > ring[1]) continue;
            double spread = 1 - Math.exp(-age / 6);
            boolean pollen = b.kind.equals("bounce") || b.kind.equals("launch");
            double opacity = (pollen ? .4 : .7) * (1 - smooth(age / ring[1]));
            double[] col = pollen ? v(1, .92, .55) : v(.96, .97, 1);
            for (int i = 0; i < ring[0]; i++) {
                double a = i / ring[0] * Math.PI * 2 + hash(i + b.clock) * .4, r = .4 + ring[2] * spread * (.75 + .5 * hash(i * 3 + b.clock));
                double[] c = v(b.at[0] + Math.cos(a) * r, ground + .3 + ring[3] * .4 * spread * hash(i * 5), b.at[2] + Math.sin(a) * r);
                m.puff(c, ring[3] * (.6 + .9 * spread), col, opacity, i + b.clock);
            }
        }
        Slide sl = slide;
        for (int k = 0; k < 10; k++) {
            double tk = sl.c0 + k * (sl.c1 - sl.c0) / 10, age = ft - tk;
            if (age < 0 || age > 30) continue;
            double[] p = sl.point(tk);
            double power = 1 - k / 16.0, size = (.3 + .7 * (1 - Math.exp(-age / 6))) * power * (1 - age / 30);
            for (int sgn : new int[]{-1, 1})
                m.puff(v(p[0] + sgn * (.4 + age * .03), ground + .25 + age * .012, p[2] + hash(k) * .3), size, v(1, 1, 1), .35, k * 2 + sgn);
        }
    }

    /** The wand's light trail during the Springbloom pitch. */
    private void trail(Scene s) {
        double trail = s.col("n_trail");
        if (trail < .02) return;
        double t = s.t();
        double[] here = s.player();
        double[][] pts = new double[17][];
        for (int k = 0; k <= 16; k++) pts[k] = add(sub(s.ptAt("n_wtip", t - k * .5), s.playerAt(t - k * .5)), here);
        for (int k = 0; k < 16; k++) {
            double[] p = pts[k], q = pts[k + 1], d = sub(q, p);
            if (len(d) < 1e-3) continue;
            double[] side = norm(cross(norm(d), norm(sub(s.mesh().eye, p))));
            double w0 = .16 * (1 - k / 16.0), w1 = .16 * (1 - (k + 1) / 16.0), a = trail * (1 - k / 16.0);
            s.mesh().addQuad(sub(p, scale(side, w0)), add(p, scale(side, w0)), add(q, scale(side, w1)), sub(q, scale(side, w1)), new double[]{.55, 1, .4, a * .85});
            s.mesh().addQuad(sub(p, scale(side, w0 * .35)), add(p, scale(side, w0 * .35)), add(q, scale(side, w1 * .35)), sub(q, scale(side, w1 * .35)), new double[]{1, 1, .85, a * .7});
        }
    }

    /** Light from the Springbloom pitch, the taut vine and the impact rings. */
    private void glow(Scene s, double[] tip) {
        LandingMesh m = s.mesh();
        double ft = s.ft(), t = s.t(), ground = s.ground();
        double[] green = {.5, 1, .35}, white = {1, 1, .88}, golden = {1, .82, .3};
        double charge = s.col("n_glow");
        if (charge > .02) {
            double f = 1 + .12 * Math.sin(ft * 1.9) + .08 * Math.sin(ft * 3.3);
            m.glow(tip, green, (.25 + 1.1 * charge) * f, .9 * charge);
            m.glow(tip, white, (.1 + .35 * charge) * f, charge);
        }
        for (int k = 1; k <= 14; k++) {
            double tt = t - k * .5;
            if (s.colAt("n_pod_on", tt) < .5) continue;
            m.glow(s.ptAt("n_pod", tt), golden, .45 * (1 - k / 15.0), .7 * (1 - k / 15.0));
        }
        if (s.col("n_pod_on") > .5) { m.glow(s.pt("n_pod"), green, .9, .8); m.glow(s.pt("n_pod"), white, .3, .7); }
        double taut = s.col("n_taut");
        if (s.col("n_vine") > .02 && taut > .2) for (int k = 0; k < 4; k++) {
            double u = 1 - ((ft * .11 + k / 4.0) % 1);
            m.glow(lerp(s.pt("n_tip"), tip, 1 - u), green, .45, taut * Math.sin(Math.PI * u));
        }
        for (Burst b : bursts) {
            double[] ring = switch (b.kind) {
                case "bounce" -> new double[]{6, 3.5, 32, .6};
                case "bite" -> new double[]{6, 3, 26, .7};
                case "launch" -> new double[]{6, 3.2, 30, .7};
                default -> null;
            };
            if (ring == null) continue;
            double age = ft - b.clock;
            if (age < 0 || age > ring[0]) continue;
            double u = age / ring[0], r = ring[1] * (1 - Math.pow(1 - u, 2)), k = (1 - u) * (1 - u);
            for (int i = 0; i < ring[2]; i++) {
                double a = i / ring[2] * Math.PI * 2;
                m.glow(v(b.at[0] + Math.cos(a) * r, ground + .2, b.at[2] + Math.sin(a) * r), v(.65, 1, .5), ring[3], .6 * k);
            }
        }
    }

    /** Speed lines and a brief flash on impact. */
    @Override public void hud(DrawContext context, Scene s, int w, int h, double shown) {
        double speed = s.col("n_speed") * shown;
        LandingHud.speedLines(context, w, h, s.t(), speed, .38 * speed, 110);
        double impact = s.col("n_impact") * shown;
        LandingHud.tint(context, w, h, 240 / 255.0, 1, 232 / 255.0, .8 * impact * impact);
    }
}
