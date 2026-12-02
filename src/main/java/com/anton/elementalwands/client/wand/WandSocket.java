package com.anton.elementalwands.client.wand;

import com.anton.elementalwands.mixin.ThornbiteProjectionAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Maps the top of the rendered wand glass into the world, including the first-person hand FOV. */
public record WandSocket(Vec3d position, Matrix4f worldToHand) {
    public static WandSocket locate(ItemDisplayContext display, MatrixStack itemMatrices) {
        var client = MinecraftClient.getInstance();
        var camera = client.gameRenderer.getCamera();
        Vec3d cameraPos = camera.getPos();
        itemMatrices.push();
        WandMesh.transform(itemMatrices, false);
        Vector3f socket = itemMatrices.peek().getPositionMatrix().transformPosition(0, WandMesh.DATA.headY() + WandMesh.DATA.headScale() * .89f, 0, new Vector3f());
        itemMatrices.pop();
        boolean first = display.isFirstPerson();
        // Item matrices are camera-relative world coordinates, but hands use their own FOV.
        Matrix4f worldToHand = new Matrix4f();
        if (first) {
            float delta = client.getRenderTickCounter().getTickProgress(false);
            var projection = (ThornbiteProjectionAccessor)client.gameRenderer;
            float handFov = projection.elementalwands$getFov(camera, delta, false);
            float worldFov = projection.elementalwands$getFov(camera, delta, true);
            float scale = (float)(Math.tan(Math.toRadians(handFov) / 2) / Math.tan(Math.toRadians(worldFov) / 2));
            worldToHand.rotation(camera.getRotation()).scale(scale, scale, 1).rotate(new Quaternionf(camera.getRotation()).conjugate());
            new Matrix4f(worldToHand).invert().transformPosition(socket);
        }
        return new WandSocket(new Vec3d(socket).add(cameraPos), worldToHand);
    }
}
