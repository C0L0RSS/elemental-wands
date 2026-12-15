package com.anton.elementalwands.client;

import com.anton.elementalwands.spring.SpringRules;
import com.anton.elementalwands.spring.SpringWellheadEntity;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.item.ItemModelManager;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.render.block.entity.state.BlockEntityRenderState;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.model.CodEntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.SheepEntityModel;
import net.minecraft.client.render.entity.model.SheepWoolEntityModel;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.state.SheepEntityRenderState;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.Item;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;

/**
 * The wellhead's position chooses the scene. Everything here is geometry submitted by this renderer: no entity,
 * item or block exists for it in the world, so nothing can be caught, picked up, farmed or hurt.
 */
final class SpringOddityRenderer implements BlockEntityRenderer<SpringWellheadEntity, SpringOddityRenderer.State> {
    private static final RenderLayer SHEEP = RenderLayer.getEntityCutoutNoCull(
            Identifier.ofVanilla("textures/entity/sheep/sheep.png"));
    private static final RenderLayer WOOL = RenderLayer.getEntityCutoutNoCull(
            Identifier.ofVanilla("textures/entity/sheep/sheep_wool.png"));
    private static final RenderLayer COD = RenderLayer.getEntityCutoutNoCull(
            Identifier.ofVanilla("textures/entity/fish/cod.png"));
    /** Things people lose. Each spring keeps three of them, picked from its position. */
    private static final Item[] LOST_PROPERTY = {
            Items.LEATHER_BOOTS, Items.IRON_SHOVEL, Items.CLOCK, Items.FISHING_ROD, Items.CAKE, Items.SADDLE,
            Items.BUCKET, Items.WRITABLE_BOOK, Items.CARROT_ON_A_STICK
    };
    /** Bottom to top. The pebble on top never stays. */
    private static final Block[] STONES = {Blocks.COBBLESTONE, Blocks.ANDESITE, Blocks.MOSSY_COBBLESTONE, Blocks.GRAVEL};
    private static final float[] STONE_WIDTH = {.56f, .46f, .36f, .24f};
    private static final float[] STONE_HEIGHT = {.2f, .18f, .16f, .14f};
    private static final float TAU = (float) (2 * Math.PI);
    /** Includes both the 220-tick grazing pause and the 1,200-tick full turn. */
    private static final long LOOP = 237_600L;
    private final SheepEntityModel sheep;
    private final SheepWoolEntityModel wool;
    private final CodEntityModel cod;
    private final ItemModelManager items;

    SpringOddityRenderer(BlockEntityRendererFactory.Context context) {
        sheep = new SheepEntityModel(context.getLayerModelPart(EntityModelLayers.SHEEP));
        wool = new SheepWoolEntityModel(context.getLayerModelPart(EntityModelLayers.SHEEP_WOOL));
        cod = new CodEntityModel(context.getLayerModelPart(EntityModelLayers.COD));
        items = context.itemModelManager();
    }

    static final class State extends BlockEntityRenderState {
        SpringRules.Oddity oddity;
        float tick;
        SheepEntityRenderState[] sheep;
        EntityRenderState.LeashData[] tethers;
        LivingEntityRenderState[] fish;
        ItemRenderState[] items;
    }

    @Override public State createRenderState() { return new State(); }
    @Override public boolean rendersOutsideBoundingBox() { return true; }
    @Override public int getRenderDistance() { return 48; }

    @Override
    public void updateRenderState(SpringWellheadEntity wellhead, State state, float delta, Vec3d camera,
                                  ModelCommandRenderer.CrumblingOverlayCommand crumbling) {
        BlockEntityRenderer.super.updateRenderState(wellhead, state, delta, camera, crumbling);
        int x = state.pos.getX();
        int z = state.pos.getZ();
        state.oddity = SpringRules.oddity(x, z);
        state.tick = Math.floorMod(wellhead.getWorld().getTime(), LOOP) + delta;
        switch (state.oddity) {
            case BALLOON_SHEEP -> {
                state.sheep = new SheepEntityRenderState[]{new SheepEntityRenderState(), new SheepEntityRenderState()};
                state.tethers = new EntityRenderState.LeashData[state.sheep.length];
                for (int i = 0; i < state.sheep.length; i++) {
                    var anchor = state.pos.add(i == 0 ? -1 : 1, 0, -1);
                    if (wellhead.getWorld().getBlockState(anchor).isIn(BlockTags.WALLS))
                        state.tethers[i] = new EntityRenderState.LeashData();
                    var pose = state.sheep[i];
                    pose.ageScale = 1;
                    pose.relativeHeadYaw = 18 * (float) Math.sin(state.tick * TAU / 180 + i);
                    // Legs paddle slowly, as if the ground might come back.
                    pose.limbSwingAnimationProgress = state.tick * TAU / 90 + i * 3;
                    pose.limbSwingAmplitude = .22f;
                    float graze = i == 1 ? grazing(state.tick) : 0;
                    pose.neckAngle = graze;
                    pose.headAngle = graze * (.63f + .2f * (float) Math.sin(state.tick * .8f));
                }
            }
            case LOST_PROPERTY -> {
                state.items = new ItemRenderState[]{new ItemRenderState(), new ItemRenderState(), new ItemRenderState()};
                for (int i = 0; i < state.items.length; i++) {
                    items.clearAndUpdate(state.items[i], new ItemStack(LOST_PROPERTY[lostItem(x, z, i)]),
                            ItemDisplayContext.FIXED, wellhead.getWorld(), null, i);
                }
            }
            case SKY_FISH -> {
                state.fish = new LivingEntityRenderState[]{
                        new LivingEntityRenderState(), new LivingEntityRenderState(), new LivingEntityRenderState()};
                for (int i = 0; i < state.fish.length; i++) {
                    var pose = state.fish[i];
                    pose.age = state.tick + i * 7;
                    pose.touchingWater = true;
                }
            }
            case CAIRNS -> {}
        }
    }

    /** The second sheep lowers its head now and then, trying to graze three blocks up. */
    private static float grazing(float tick) {
        float u = (tick % 220) / 220;
        if (u < .55f || u > .85f) return 0;
        return (float) Math.sin(Math.PI * (u - .55f) / .3f);
    }

    /** Three different things per spring, fixed by its position. */
    private static int lostItem(int x, int z, int slot) {
        int count = LOST_PROPERTY.length;
        int first = Math.floorMod(x * 31 + z * 17, count);
        int step = 1 + Math.floorMod(x * 7 - z * 13, count - 1);
        // With nine entries, any step from one to eight gives three different things.
        return (first + slot * step) % count;
    }

    @Override
    public void render(State state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState camera) {
        switch (state.oddity) {
            case BALLOON_SHEEP -> balloons(state, matrices, queue);
            case LOST_PROPERTY -> lostProperty(state, matrices, queue);
            case CAIRNS -> cairns(state, matrices, queue);
            case SKY_FISH -> skyFish(state, matrices, queue);
        }
    }

    private void balloons(State state, MatrixStack matrices, OrderedRenderCommandQueue queue) {
        int light = state.lightmapCoordinates;
        for (int i = 0; i < state.sheep.length; i++) {
            double phase = state.tick * TAU / 180 + i * 2.6;
            // Each sheep is tied to one of the two wall posts and drifts downwind of it.
            double postX = i == 0 ? -.5 : 1.5;
            double x = postX + (i == 0 ? -.35 : .35) + .4 * Math.sin(phase);
            double y = 3.4 + .55 * i + .2 * Math.cos(phase * 1.3);
            double z = -.9 + .35 * Math.cos(phase);
            var tether = state.tethers[i];
            if (tether != null) {
                tether.offset = new Vec3d(postX, .95, -.5);
                tether.startPos = Vec3d.of(state.pos).add(tether.offset);
                tether.endPos = Vec3d.of(state.pos).add(x, y + .6, z);
                tether.leashedEntityBlockLight = tether.leashHolderBlockLight = LightmapTextureManager.getBlockLightCoordinates(light);
                tether.leashedEntitySkyLight = tether.leashHolderSkyLight = LightmapTextureManager.getSkyLightCoordinates(light);
                tether.slack = false;
                matrices.push();
                queue.submitLeash(matrices, tether);
                matrices.pop();
            }

            matrices.push();
            matrices.translate(x, y, z);
            // A balloon turns slowly on its string; the first one goes all the way round.
            float yaw = i == 0 ? state.tick * 360 / 1200 : 158 + 25 * (float) Math.sin(phase);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yaw));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotation(.1f * (float) Math.sin(phase)));
            matrices.multiply(RotationAxis.POSITIVE_X.rotation(.06f * (float) Math.cos(phase * 1.3)));
            matrices.scale(-.8f, -.8f, .8f);
            matrices.translate(0, -1.501, 0);
            var pose = state.sheep[i];
            queue.submitModel(sheep, pose, matrices, SHEEP, light, OverlayTexture.DEFAULT_UV, 0xffffffff, null, 0, null);
            queue.submitModel(wool, pose, matrices, WOOL, light, OverlayTexture.DEFAULT_UV,
                    i == 0 ? 0xffffffff : 0xffdfadbb, null, 0, null);
            matrices.pop();
        }
    }

    private static void lostProperty(State state, MatrixStack matrices, OrderedRenderCommandQueue queue) {
        for (int i = 0; i < state.items.length; i++) {
            double angle = state.tick * TAU / 240 + i * TAU / state.items.length;
            matrices.push();
            matrices.translate(.5 + 1.4 * Math.cos(angle), 1.2 + .3 * i + .22 * Math.sin(angle * 2),
                    .5 + 1.4 * Math.sin(angle));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotation(state.tick * TAU / 120 + i));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotation(.23f * (float) Math.sin(angle)));
            matrices.scale(.9f, .9f, .9f);
            state.items[i].render(matrices, queue, state.lightmapCoordinates, OverlayTexture.DEFAULT_UV, 0);
            matrices.pop();
        }
    }

    /** A little school of cod swims laps over the basin, as if the pool were still full. */
    private void skyFish(State state, MatrixStack matrices, OrderedRenderCommandQueue queue) {
        for (int i = 0; i < state.fish.length; i++) {
            double angle = state.tick * TAU / 160 + i * .62;
            double radius = 1.35 + .18 * i;
            double y = 1.45 + .28 * i + .14 * Math.sin(angle * 3 + i);
            matrices.push();
            matrices.translate(.5 + radius * Math.cos(angle), y, .5 + radius * Math.sin(angle));
            // Facing along the lap: the entity yaw for that heading, applied the way living entities are.
            float heading = (float) Math.toDegrees(angle);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180 - heading));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(4.3f * (float) Math.sin(.6f * state.fish[i].age)));
            matrices.multiply(RotationAxis.POSITIVE_X.rotation(.18f * (float) Math.cos(angle * 3 + i)));
            matrices.scale(-1, -1, 1);
            matrices.translate(0, -1.501, 0);
            queue.submitModel(cod, state.fish[i], matrices, COD, state.lightmapCoordinates, OverlayTexture.DEFAULT_UV,
                    0xffffffff, null, 0, null);
            matrices.pop();
        }
    }

    /**
     * Two cairns build themselves: the scattered stones hop on one at a time, the pebble on top wobbles, falls
     * off, and the rest give up and scatter again.
     */
    private static void cairns(State state, MatrixStack matrices, OrderedRenderCommandQueue queue) {
        for (int pile = 0; pile < 2; pile++) {
            double centerX = pile == 0 ? -1.5 : 2.5;
            double centerZ = 1.5;
            float u = ((state.tick + pile * 97) % 240) / 240;
            double stackY = 0;
            for (int i = 0; i < STONES.length; i++) {
                double restAngle = i * 1.9 + pile * 2.3;
                double restX = centerX + (.3 + .06 * i) * Math.cos(restAngle);
                double restZ = centerZ + (.3 + .06 * i) * Math.sin(restAngle);
                float hopStart = .05f + .13f * i;
                float fallStart = i == STONES.length - 1 ? .78f : .86f + .03f * (STONES.length - 2 - i);
                float fallLength = i == STONES.length - 1 ? .07f : .06f;
                double x = restX, y = 0, z = restZ, yaw = restAngle, tilt = 0;
                if (u >= hopStart && u < fallStart + fallLength) {
                    double s = u < hopStart + .09f ? ease((u - hopStart) / .09f)
                            : u < fallStart ? 1 : 1 - ease((u - fallStart) / fallLength);
                    double lift = (u < fallStart ? .45 : i == STONES.length - 1 ? .25 : .12) * Math.sin(Math.PI * s);
                    x = restX + (centerX - restX) * s;
                    z = restZ + (centerZ - restZ) * s;
                    y = stackY * s + lift;
                    yaw = restAngle + (i * .7 - restAngle) * s;
                    if (i == STONES.length - 1 && u >= .62f && u < fallStart) {
                        // The pebble on top wobbles harder and harder before it goes.
                        double grow = (u - .62f) / (fallStart - .62f);
                        tilt = .35 * grow * Math.sin(state.tick * 1.4);
                    }
                }
                float width = STONE_WIDTH[i];
                matrices.push();
                matrices.translate(x, y, z);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotation((float) yaw));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotation((float) tilt));
                matrices.translate(-width / 2, 0, -width / 2);
                matrices.scale(width, STONE_HEIGHT[i], width);
                queue.submitBlock(matrices, STONES[i].getDefaultState(), state.lightmapCoordinates,
                        OverlayTexture.DEFAULT_UV, 0);
                matrices.pop();
                stackY += STONE_HEIGHT[i];
            }
        }
    }

    private static double ease(double t) {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
