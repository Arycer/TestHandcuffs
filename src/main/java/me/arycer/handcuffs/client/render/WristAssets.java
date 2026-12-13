package me.arycer.handcuffs.client.render;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import me.arycer.handcuffs.TestHandcuffs;
import me.arycer.handcuffs.cuff.CuffPosition;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.IOException;
import java.io.Reader;
import java.util.List;
import java.util.Map;

public final class WristAssets extends SimplePreparableReloadListener<WristAssets.Data> {
    public static final WristAssets INSTANCE = new WristAssets();
    private static final Gson GSON = new Gson();
    private Data data;

    private WristAssets() {}

    @Override
    protected Data prepare(ResourceManager manager, ProfilerFiller profiler) {
        try (Reader reader = manager.openAsReader(TestHandcuffs.id("geometry/wrists.json"))) {
            return GSON.fromJson(reader, Data.class);
        } catch (IOException | JsonParseException exception) {
            throw new IllegalStateException("Could not load TestHandcuffs wrist assets", exception);
        }
    }

    @Override
    protected void apply(Data data, ResourceManager manager, ProfilerFiller profiler) {
        this.data = data;
    }

    public static void pose(CuffPosition position, ModelPart right, ModelPart left) {
        if (INSTANCE.data == null) {
            return;
        }
        Map<String, float[]> pose = INSTANCE.data.poses().get(position.animation());
        applyRotation(right, pose.get("right_arm"));
        applyRotation(left, pose.get("left_arm"));
    }

    private static void applyRotation(ModelPart arm, float[] angles) {
        arm.setRotation(radians(angles[0]), radians(angles[1]), radians(angles[2]));
    }

    static Vector3f wristOffset(CuffPosition position) {
        if (INSTANCE.data == null) {
            return new Vector3f();
        }
        Map<String, float[]> pose = INSTANCE.data.poses().get(position.animation());
        return rotatedWrist(pose.get("right_arm")).add(rotatedWrist(pose.get("left_arm"))).mul(0.5f);
    }

    private static Vector3f rotatedWrist(float[] angles) {
        return new Quaternionf().rotationZYX(radians(angles[2]), radians(angles[1]), radians(angles[0]))
                .transform(new Vector3f(0, 9.25f / 16, 0));
    }

    private static float radians(float degrees) {
        return (float) Math.toRadians(degrees);
    }

    static void render(boolean right, PoseStack.Pose pose, VertexConsumer consumer, int light) {
        if (INSTANCE.data == null) {
            return;
        }
        List<Quad> quads = right ? INSTANCE.data.right() : INSTANCE.data.left();
        for (Quad quad : quads) {
            float[] normal = quad.normal();
            for (float[] point : quad.points()) {
                consumer.vertex(pose.pose(), point[0], point[1], point[2])
                        .color(255, 255, 255, 255)
                        .uv(point[3], point[4])
                        .overlayCoords(OverlayTexture.NO_OVERLAY)
                        .uv2(light)
                        .normal(pose.normal(), normal[0], normal[1], normal[2])
                        .endVertex();
            }
        }
    }

    record Data(Map<String, Map<String, float[]>> poses, List<Quad> right, List<Quad> left) {}
    record Quad(float[][] points, float[] normal) {}
}
