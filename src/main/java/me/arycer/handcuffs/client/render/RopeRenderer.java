package me.arycer.handcuffs.client.render;

import me.arycer.handcuffs.client.ClientLinks;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import me.arycer.handcuffs.TestHandcuffs;
import me.arycer.handcuffs.network.CuffNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;

@Mod.EventBusSubscriber(modid = TestHandcuffs.ID, value = Dist.CLIENT)
public final class RopeRenderer {
    private static final int SEGMENTS = 24;
    private static final double HALF_WIDTH = 0.018;
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final Vec3 EAST = new Vec3(1, 0, 0);
    private static final MultiBufferSource.BufferSource BUFFER = MultiBufferSource.immediate(new BufferBuilder(4096));

    private RopeRenderer() {}

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }

        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        for (AbstractClientPlayer captive : level.players()) {
            CuffNetwork.RopeState rope = ClientLinks.getRope(captive.getUUID());
            if (rope == null || captive.isInvisible()) {
                continue;
            }
            Entity carrier = level.getEntity(rope.carrierId());
            if (carrier == null || !carrier.getUUID().equals(rope.carrier()) || carrier.isInvisible()) {
                continue;
            }

            float partial = event.getPartialTick();
            Vec3 from = ropeEnd(captive, partial);
            Vec3 to = ropeEnd(carrier, partial);
            double distance = from.distanceTo(to);
            if (distance < 0.04 || distance > 25) {
                continue;
            }

            pose.pushPose();
            Vec3 relative = from.subtract(camera);
            pose.translate(relative.x, relative.y, relative.z);
            drawRope(BUFFER.getBuffer(RenderType.leash()), pose.last().pose(), level, from, to, distance);
            pose.popPose();
        }
        BUFFER.endBatch(RenderType.leash());
    }

    private static Vec3 ropeEnd(Entity entity, float partial) {
        if (entity instanceof AbstractClientPlayer player) {
            CuffNetwork.CuffState cuffs = ClientLinks.getCuffs(player.getUUID());
            if (cuffs != null) {
                return wristPosition(player, cuffs, partial);
            }
        }
        return entity.getRopeHoldPosition(partial);
    }

    private static Vec3 wristPosition(AbstractClientPlayer player, CuffNetwork.CuffState cuffs, float partial) {
        Vector3f arm = WristAssets.wristOffset(cuffs.position(), "slim".equals(player.getModelName()));
        double shoulder = player.isCrouching() ? 5.2 / 16 : 2.0 / 16;
        double crouchOffset = player.isCrouching() ? -0.125 : 0;
        float bodyYaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot);
        Vec3 offset = new Vec3(-arm.x(), 1.501 - shoulder - arm.y(), arm.z())
                .scale(0.9375)
                .yRot((180 - bodyYaw) * Mth.DEG_TO_RAD)
                .add(0, crouchOffset, 0);
        return player.getPosition(partial).add(offset);
    }

    private static void drawRope(VertexConsumer buffer, Matrix4f matrix, ClientLevel level, Vec3 from, Vec3 to,
                                 double distance) {
        Vec3 delta = to.subtract(from);
        double sag = Math.max(0.05, 0.38 - distance * 0.06);
        RopeSample[] samples = new RopeSample[SEGMENTS + 1];
        for (int i = 0; i <= SEGMENTS; i++) {
            double t = (double) i / SEGMENTS;
            Vec3 point = delta.scale(t).add(0, -4 * sag * t * (1 - t), 0);
            Vec3 tangent = delta.add(0, -4 * sag * (1 - 2 * t), 0).normalize();
            Vec3 side = tangent.cross(Math.abs(tangent.y) > 0.98 ? EAST : UP).normalize();
            BlockPos block = BlockPos.containing(from.add(point));
            int light = LightTexture.pack(level.getBrightness(LightLayer.BLOCK, block), level.getBrightness(LightLayer.SKY, block));
            samples[i] = new RopeSample(point, side, tangent.cross(side), light);
        }
        drawStrip(buffer, matrix, samples, false);
        drawStrip(buffer, matrix, samples, true);
    }

    private static void drawStrip(VertexConsumer buffer, Matrix4f matrix, RopeSample[] samples, boolean crossed) {
        for (int i = 0; i <= SEGMENTS; i++) {
            RopeSample sample = samples[i];
            Vec3 width = (crossed ? sample.crossed() : sample.side()).scale(HALF_WIDTH);
            Vec3 left = sample.point().add(width);
            Vec3 right = sample.point().subtract(width);
            int strand = (i + (crossed ? 2 : 0)) % 4;
            float shade = strand == 0 ? 1.0f : strand == 2 ? 0.58f : 0.82f;
            if (i == 0) {
                vertex(buffer, matrix, left, shade, sample.light());
            }
            vertex(buffer, matrix, left, shade, sample.light());
            vertex(buffer, matrix, right, shade, sample.light());
            if (i == SEGMENTS) {
                vertex(buffer, matrix, right, shade, sample.light());
            }
        }
    }

    private record RopeSample(Vec3 point, Vec3 side, Vec3 crossed, int light) {}

    private static void vertex(VertexConsumer buffer, Matrix4f matrix, Vec3 point, float shade, int light) {
        buffer.vertex(matrix, (float) point.x, (float) point.y, (float) point.z)
                .color(0.72f * shade, 0.75f * shade, 0.78f * shade, 1.0f)
                .uv2(light)
                .endVertex();
    }
}
