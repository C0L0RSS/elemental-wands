package com.anton.elementalwands.client;

import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.entity.StarlingEntity;
import com.anton.elementalwands.entity.TimeCrystalEntity;
import com.anton.elementalwands.entity.StoneAspectEntity;
import com.anton.elementalwands.network.ModNetworking;
import com.anton.elementalwands.registry.ModItems;
import com.anton.elementalwands.util.StoneTricks;
import com.anton.elementalwands.util.WandProgression;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import org.lwjgl.glfw.GLFW;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.block.Blocks;
import com.anton.elementalwands.client.blockspace.BlockSpaceEffects;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.client.tutorial.TutorialStep;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;

/** Client-only integrated host. Use the actual local player to check camera, tracked summons and momentum. */
public final class TechniqueClientSmoke implements ModInitializer {
    private int age;
    private boolean finished, sawThrow;
    private double height, shellX, shellZ;
    private final boolean riderView = "recordRider".equals(System.getProperty("ew.fixture.phase"));
    private final boolean record = riderView || "record".equals(System.getProperty("ew.fixture.phase"));
    private final AtomicInteger saved = new AtomicInteger();
    private final String clip = "techniques-" + System.currentTimeMillis();
    private int frames;

    @Override public void onInitialize() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (finished || client.getServer()==null || client.player==null || client.world==null) return;
            try { tick(client,++age); }
            catch(Throwable e) {
                e.printStackTrace();
                finish(client,false,"Tick "+age+" "+e);
            }
        });
    }

    private void finish(MinecraftClient client, boolean pass, String text) {
        finished=true;
        client.options.forwardKey.setPressed(false);
        try { Files.writeString(Path.of("TECHNIQUE_CLIENT_"+(pass?"PASSED":"FAILED")+".txt"),text); }
        catch(Exception e) { throw new RuntimeException(e); }
        client.getServer().stop(false);
    }

    private static void equip(ServerPlayerEntity p, String affinity, String first, String second) {
        p.setAttached(EWAttachments.WELCOME_SEEN,true);
        p.setAttached(EWAttachments.AFFINITY,affinity);
        p.setStackInHand(Hand.MAIN_HAND,new ItemStack(ModItems.FRACTURED_WAND));
        WandProgression.grant(p,3);
        p.setAttached(EWAttachments.WAND_LOADOUTS, Map.of(affinity,List.of(first,second,"","","")));
        ModNetworking.syncPlayerData(p);
        p.networkHandler.requestTeleport(.5,150,.5,0,0);
    }

    private static void press(int slot) { ClientPlayNetworking.send(new ModNetworking.CastSlotPayload(slot,true)); }
    private static void require(boolean condition,String why) { if (!condition) throw new AssertionError(why); }

    private void tick(MinecraftClient c, int t) throws java.io.IOException {
        if (record && t == 1) {
            GLFW.glfwHideWindow(c.getWindow().getHandle());
            Path dir = c.runDirectory.toPath().resolve("screenshots").resolve(clip);
            Files.createDirectories(dir);
            Files.writeString(Path.of("TECHNIQUE_RECORDING_DIR.txt"), dir.toAbsolutePath().toString());
        }
        if (record && (t >= 170 && t < 240 || t >= 369 && t < 421)) {
            String name = String.format(Locale.ROOT, "%s/frame-%04d.png", clip, frames++);
            ScreenshotRecorder.saveScreenshot(c.runDirectory, name, c.getFramebuffer(), 1, text -> saved.incrementAndGet());
        }
        var id = c.player.getUuid();
        var server = c.getServer();
        if (t==10) server.execute(() -> {
            var p=server.getPlayerManager().getPlayer(id);
            var world=server.getOverworld();
            for (var at : BlockPos.iterate(-12,149,-8,12,149,36)) world.setBlockState(at,Blocks.STONE_BRICKS.getDefaultState());
            for (var at : BlockPos.iterate(-2,158,12,2,162,12)) world.setBlockState(at,Blocks.OAK_LOG.getDefaultState());
            world.setTimeOfDay(6000);
            p.changeGameMode(GameMode.SURVIVAL);
            equip(p,"STONE","earthdive","skipping_stone");
        });
        if (t<45) { WandWelcome.reset(); c.setScreen(null); return; }
        var p=c.player;
        if (t==47) {
            c.getTutorialManager().setStep(TutorialStep.NONE);
            c.options.setPerspective(Perspective.FIRST_PERSON);
        }
        if (t==50) {
            require(p.isOnGround() && Math.abs(p.getY()-150)<.05,"Initial teleport "+p.getEntityPos());
            press(0);
        }
        if (t==61) {
            var camera = c.gameRenderer.getCamera();
            require(StoneTricks.burrowed(p) && c.options.getPerspective() == Perspective.THIRD_PERSON_BACK
                    && camera.isThirdPerson() && camera.getPos().z < p.getZ()-5, "Missing chase camera "+camera.getPos());
            require(!c.world.getEntitiesByClass(StoneAspectEntity.class,p.getBoundingBox().expand(2),e->true).isEmpty(),"Missing mound");
        }
        if (t>=61 && t<72) { p.setYaw(0); c.options.forwardKey.setPressed(true); }
        if (t==72) {
            c.options.forwardKey.setPressed(false);
            require(p.getZ()>1,"Mound stuck at "+p.getEntityPos());
            press(0);
        }
        if (t==81) {
            require(!StoneTricks.burrowed(p) && p.getY()>150.1,"No burst launch");
            require(c.options.getPerspective() == Perspective.FIRST_PERSON && !c.gameRenderer.getCamera().isThirdPerson(),
                    "Did not return to first person");
            press(1);
        }
        if (t==100) server.execute(() -> equip(server.getPlayerManager().getPlayer(id),"SPACE","starlings","singularity_bolt"));
        if (t==115) { shellX=p.getX(); shellZ=p.getZ(); press(0); }
        if (t==136 || t==157) {
            var stars=c.world.getEntitiesByClass(StarlingEntity.class,p.getBoundingBox().expand(20),s -> !s.isRemoved());
            if (t==136) {
                require(Math.hypot(p.getX()-shellX,p.getZ()-shellZ)<.05,
                        "A star pushed the stationary caster to "+p.getEntityPos());
                require(stars.size()==4 && stars.stream().allMatch(s -> BlockSpaceEffects.isDrawing(s.getId())),
                        "Four Shell Game models missing");
                require(c.gameRenderer.getCamera().isThirdPerson() && !p.canHit(),"Shell did not hide the player");
                press(0);
            } else require(stars.isEmpty() && p.canHit() && !c.gameRenderer.getCamera().isThirdPerson(),
                    "Shell did not restore view and targeting");
        }
        if (t==160) server.execute(() -> equip(server.getPlayerManager().getPlayer(id),"NATURE","vine_swing","shoulder_bloom"));
        if (record && !riderView && t == 168) c.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        if (t >= 168 && t <= 191) { p.setYaw(0); p.setPitch(-36); }
        // Turn after the hook catches so the rider does not hide the falling leaves.
        if (record && t >= 194 && t <= 210) {
            float turn = (float)(.5 - .5 * Math.cos(Math.PI * (t - 194) / 16));
            if (!riderView) p.setYaw(-68 * turn);
            p.setPitch(-36 + 48 * turn);
        }
        if(t==180) press(1);
        if(t==191) press(0);
        if(!record && t==195) {
            c.options.setPerspective(Perspective.THIRD_PERSON_BACK);
            p.setPitch(16);
        }
        if(t==203) {
            ScreenshotRecorder.saveScreenshot(c.runDirectory, "vine-trail.png", c.getFramebuffer(), 1, text -> {});
            if (!record) c.options.setPerspective(Perspective.FIRST_PERSON);
        }
        if(t>191 && t<=208) height=Math.max(height,p.getY()-150);
        if(t==208) {
            NbtCompound hints=p.getAttachedOrElse(EWAttachments.SPELL_HINTS,new NbtCompound());
            require(height>1.5 && p.getZ()>5 && hints.contains("vine_swing") && hints.contains("shoulder_bloom"),
                    "Swing "+p.getEntityPos()+" height "+height+" hints "+hints);
            require(p.getAttachedOrElse(EWAttachments.SPRINGBLOOM_FLIGHT, false), "Missing swing leaves");
            ScreenshotRecorder.saveScreenshot(c.runDirectory, "vine-swing.png", c.getFramebuffer(), 1, text -> {});
            press(0);
        }
        if(t==211 && !p.isOnGround())
            require(p.getAttachedOrElse(EWAttachments.SPRINGBLOOM_FLIGHT,false), "No protection after release");
        // Keep the rider in view through the full slide out before switching cameras.
        if(t==240) {
            require(!p.getAttachedOrElse(EWAttachments.SPRINGBLOOM_FLIGHT, false), "Still protected after swing landing");
            require(!p.getAttachedOrElse(EWAttachments.SPELL_HINTS,new NbtCompound()).contains("vine_swing"),"Vine stayed attached");
            require(p.getHealth()>=20,"Lost health on release");
            c.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
            server.execute(() -> {
                var actor = server.getPlayerManager().getPlayer(id);
                actor.setAttached(EWAttachments.WAND_COOLDOWNS, new NbtCompound());
                for (var at : BlockPos.iterate(-2,150,-3,2,153,-3))
                    server.getOverworld().setBlockState(at,Blocks.STONE_BRICKS.getDefaultState());
                equip(actor,"STONE","earthdive","skipping_stone");
            });
        }
        if (t==253) press(0);
        if (t==267) {
            require(StoneTricks.burrowed(p) && c.options.getPerspective()==Perspective.THIRD_PERSON_BACK,
                    "Dive did not use rear view from front perspective");
            var camera = c.gameRenderer.getCamera();
            var view = camera.getPos();
            // Vanilla measures its offset corner rays from the centre, so the camera origin can
            // be millimetres inside a wall. All four corners of the visible near plane must clear it.
            var plane = camera.getProjection();
            for (var corner : List.of(plane.getTopLeft(), plane.getTopRight(), plane.getBottomLeft(), plane.getBottomRight())) {
                double z = view.z + corner.z;
                require(camera.isThirdPerson() && z > -2 && z < -1.8, "Rear view failed wall collision "+view+" plane "+z);
            }
        }
        if (t==365) {
            require(!StoneTricks.burrowed(p) && c.options.getPerspective()==Perspective.THIRD_PERSON_FRONT,
                    "Timeout did not restore front perspective");
            c.options.setPerspective(Perspective.FIRST_PERSON);
            server.execute(() -> equip(server.getPlayerManager().getPlayer(id),"SPACE","deja_vu","singularity_bolt"));
        }
        if (t >= 368 && t <= 400) { p.setYaw(0); p.setPitch(10); }
        if (t == 382) press(0);
        if (t > 382 && t < 400) {
            var crystals = c.world.getEntitiesByClass(TimeCrystalEntity.class,p.getBoundingBox().expand(14),e -> !e.isRemoved());
            if (crystals.stream().anyMatch(e -> BlockSpaceEffects.isDrawing(e.getId()))) sawThrow = true;
            if (t == 389 || t == 394 || t == 396)
                ScreenshotRecorder.saveScreenshot(c.runDirectory, "deja-vu-" + t + ".png", c.getFramebuffer(), 1, text -> {});
        }
        if (t == 405) {
            require(sawThrow, "No folded crystal in flight");
            require(p.getAttachedOrElse(EWAttachments.SPELL_HINTS,new NbtCompound()).getString("deja_vu","").equals("SET"),
                    "No arming diamond after flight");
            ScreenshotRecorder.saveScreenshot(c.runDirectory, "deja-vu-open.png", c.getFramebuffer(), 1, text -> {});
        }
        if (t >= 422) {
            if (record && saved.get() < frames) {
                require(t < 522, "Timed out saving " + saved.get() + " of " + frames + " frames");
                return;
            }
            require(p.getAttachedOrElse(EWAttachments.SPELL_HINTS,new NbtCompound()).getString("deja_vu","").equals("ARMED"),
                    "Throw never armed");
            finish(c,true,"Déjà Vu flight and arming, chase distance, wall collision and first/front restoration on recast and timeout, moving mound, burst, "
                    + "four Shell Game stars, no drift, visibility and recast, shoulder, swing and release. Peak lift "+height);
        }
    }
}
