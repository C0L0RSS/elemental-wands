package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.smoothstep;

import net.minecraft.util.math.Vec3d;

/** The copy's square ink links. Carry the same face around each bend as the arm rolls. */
final class TendrilSkin {
    record Glint(Vec3d point, int colour, double strength) {}
    private final Glint glow;
    private final double seed;
    private Vec3d axis, side;

    TendrilSkin(TendrilFx.Frame frame, int id, int arm, double roll, Glint light) {
        axis = frame.out();
        Vec3d front = frame.fwd();
        side = front.multiply(Math.cos(roll)).add(front.crossProduct(axis).multiply(Math.sin(roll)));
        seed = id * 5.3 + arm * 13;
        glow = light == null || light.strength < .005 ? null : light;
    }

    /** Each block holds its midpoint width all the way to its flat end. */
    static double width(TendrilPose rest, int link) {
        return 2 * rest.radius((link + .5) / TendrilFx.LINKS);
    }

    /** Carry a square's first axis around the bend by the minimum rotation. A vertical shot never swaps faces. */
    static Vec3d transport(Vec3d side, Vec3d before, Vec3d after) {
        double dot = 1 + before.dotProduct(after);
        if (dot < 1e-6) return side.subtract(after.multiply(side.dotProduct(after))).normalize();
        return side.subtract(before.add(after).multiply(side.dotProduct(after) / dot)).normalize();
    }

    void link(InkFrame f, int link, Vec3d from, Vec3d to, double width, double charge) {
        Vec3d span = to.subtract(from);
        double length = span.length();
        if (length < .01 || width < .001) return;
        Vec3d direction = span.multiply(1 / length);
        side = transport(side, axis, direction);
        axis = direction;
        Vec3d across = side.crossProduct(axis);
        Vec3d[] axes = {side, axis, across};

        // Dark at the wound, plum at the elbow, a thin wet edge on the three
        // narrowest links so their motion still reads against the End sky.
        int ink = link < 2 ? InkKit.INK : link < 5 ? InkKit.DEEP : InkKit.RIM;
        // Overlap on the inside of a bend. Leave the square cuff exposed on the outside.
        InkKit.cube(f.ink(), from.lerp(to, .5), width, length + width * .27, width,
                ink, seed + link, axes, 1);
        Vec3d band = from.lerp(to, .82);
        double cuff = width * (1.08 + .08 * charge);
        double height = Math.min(length * .20, width * .36);
        int row = charge > .8 ? InkKit.VIOLET : charge > .28 ? InkKit.AMETHYST : InkKit.GLOSS;
        InkKit.cube(f.ink(), band, cuff, height, cuff, row, seed + link, axes, 1);

        if (glow == null) return;
        Vec3d centre = band.subtract(f.camera());
        // Fade before the atlas shrinks a cuff near the first-person lens.
        double lens = f.ink().lens ? smoothstep((centre.length() - 1.5) / .5) : 1;
        Vec3d light = glow.point.subtract(band);
        double d = light.length();
        double intensity = lens * glow.strength * smoothstep((4.5 - d) / 3.4);
        if (intensity < .005) return;
        Vec3d incident = light.multiply(intensity / Math.max(d, .14));
        int base = row == InkKit.VIOLET ? SkyMesh.AMETHYST : SkyMesh.RIM;
        reflect(f, centre, side, incident.dotProduct(side), cuff, height, base);
        reflect(f, centre, across, incident.dotProduct(across), cuff, height, base);
    }

    /** Held spells catch only the sides facing the light. Leave the animated ink visible along both edges. */
    private void reflect(InkFrame f, Vec3d centre, Vec3d normal, double hit, double cuff, double height, int base) {
        double power = Math.abs(hit);
        if (power < .005) return;
        if (hit < 0) normal = normal.negate();
        Vec3d at = centre.add(normal.multiply(cuff * .5 + .002));
        var strip = SkyMesh.joint(at, axis, normal.crossProduct(axis),
                height * .39 * smoothstep(power / .22), cuff * .49);
        int colour = SkyMesh.mix(base, glow.colour, power * .83);
        f.surfaces().add(mesh -> mesh.face(strip.a(), strip.b(), strip.c(), strip.d(), colour));
    }
}
