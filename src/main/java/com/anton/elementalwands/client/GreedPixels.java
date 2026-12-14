package com.anton.elementalwands.client;

import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;

/** Coordinates are in the owning part's texture pixels. Positive Y points down, negative Z is forward. */
final class GreedPixels {
    final MatrixStack pose = new MatrixStack();
    private final VertexConsumer out;
    private final int light, overlay;

    GreedPixels(VertexConsumer out, int light, int overlay) {
        this.out = out;
        this.light = light;
        this.overlay = overlay;
    }

    void move(float x, float y, float z) { pose.translate(x, y, z); }
    void pitch(float radians) { pose.multiply(RotationAxis.POSITIVE_X.rotation(radians)); }
    void roll(float radians) { pose.multiply(RotationAxis.POSITIVE_Z.rotation(radians)); }
    void yaw(float radians) { pose.multiply(RotationAxis.POSITIVE_Y.rotation(radians)); }

    void box(float x, float y, float z, float w, float h, float d, int color) {
        xy(x, y, z, w, h, -1, color);
        xy(x, y, z + d, w, h, 1, color);
        yz(x, y, z, h, d, -1, color);
        yz(x + w, y, z, h, d, 1, color);
        xz(x, y, z, w, d, -1, color);
        xz(x, y + h, z, w, d, 1, color);
    }

    void xy(float x, float y, float z, float w, float h, int n, int color) {
        float a = n > 0 ? x : x + w, b = n > 0 ? x + w : x;
        vertex(a, y, z, 0, 0, n, color);
        vertex(b, y, z, 0, 0, n, color);
        vertex(b, y + h, z, 0, 0, n, color);
        vertex(a, y + h, z, 0, 0, n, color);
    }

    void yz(float x, float y, float z, float h, float d, int n, int color) {
        float a = n > 0 ? z : z + d, b = n > 0 ? z + d : z;
        vertex(x, y, a, n, 0, 0, color);
        vertex(x, y + h, a, n, 0, 0, color);
        vertex(x, y + h, b, n, 0, 0, color);
        vertex(x, y, b, n, 0, 0, color);
    }

    void xz(float x, float y, float z, float w, float d, int n, int color) {
        float a = n > 0 ? x : x + w, b = n > 0 ? x + w : x;
        vertex(a, y, z, 0, n, 0, color);
        vertex(a, y, z + d, 0, n, 0, color);
        vertex(b, y, z + d, 0, n, 0, color);
        vertex(b, y, z, 0, n, 0, color);
    }

    private void vertex(float x, float y, float z, float nx, float ny, float nz, int color) {
        var at = pose.peek();
        out.vertex(at, x, y, z).color(0xff000000 | color).texture(.5f, .5f)
                .overlay(overlay).light(light).normal(at, nx, ny, nz);
    }
}
