package me.arycer.handcuffs.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import me.arycer.handcuffs.TestHandcuffs;
import me.arycer.handcuffs.client.ClientLinks;
import me.arycer.handcuffs.cuff.CuffPosition;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class WristLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final RenderType METAL = RenderType.entityCutoutNoCull(TestHandcuffs.id("textures/item/handcuffs.png"));

    private static final ModelPart CHAIN_LINK = bakeChainLink();

    public WristLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float age, float yaw, float pitch) {
        var cuffs = ClientLinks.getCuffs(player.getUUID());
        if (cuffs == null || player.isInvisible() || !WristAssets.isLoaded()) {
            return;
        }

        VertexConsumer vertices = buffers.getBuffer(METAL);
        boolean slim = "slim".equals(player.getModelName());
        CuffPosition position = cuffs.position();
        ModelPart right = getParentModel().rightArm;
        ModelPart left = getParentModel().leftArm;
        drawWrist(right, true, slim, position, pose, vertices, light);
        drawWrist(left, false, slim, position, pose, vertices, light);
        drawChain(chainAnchor(right, true, slim, position), chainAnchor(left, false, slim, position),
                pose, vertices, light);
    }

    private static void drawWrist(ModelPart arm, boolean right, boolean slim, CuffPosition position,
                                  PoseStack pose, VertexConsumer vertices, int light) {
        pose.pushPose();
        arm.translateAndRotate(pose);
        pose.translate(WristAssets.ringCenterX(right, slim), 0, 0);
        if (position == CuffPosition.FRONT) {
            pose.mulPose(Axis.YP.rotationDegrees(180));
        }
        WristAssets.render(right, pose.last(), vertices, light);
        pose.popPose();
    }

    private static Vector3f chainAnchor(ModelPart arm, boolean right, boolean slim, CuffPosition position) {
        PoseStack armSpace = new PoseStack();
        arm.translateAndRotate(armSpace);
        return armSpace.last().pose().transformPosition(WristAssets.chainAnchor(right, slim, position));
    }

    private static void drawChain(Vector3f from, Vector3f to, PoseStack pose, VertexConsumer vertices, int light) {
        Vector3f direction = new Vector3f(to).sub(from);
        float length = direction.length();
        if (length < 0.001f) {
            return;
        }

        pose.pushPose();
        pose.translate(from.x, from.y, from.z);
        pose.mulPose(new Quaternionf().rotationTo(1, 0, 0, direction.x / length, direction.y / length,
                direction.z / length));
        pose.scale(length * 16 / 7, 1, 1);
        for (int link = 0; link < 3; link++) {
            pose.pushPose();
            pose.translate((1.5 + 2 * link) / 16, 0, 0);
            pose.mulPose(Axis.XP.rotationDegrees(link % 2 == 0 ? 45 : -45));
            CHAIN_LINK.render(pose, vertices, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        pose.popPose();
    }

    private static ModelPart bakeChainLink() {
        MeshDefinition mesh = new MeshDefinition();
        CubeListBuilder bars = CubeListBuilder.create().texOffs(3, 5)
                .addBox(-1.5f, -0.75f, -0.25f, 3, 0.5f, 0.5f)
                .addBox(-1.5f, 0.25f, -0.25f, 3, 0.5f, 0.5f)
                .addBox(-1.5f, -0.25f, -0.25f, 0.5f, 0.5f, 0.5f)
                .addBox(1, -0.25f, -0.25f, 0.5f, 0.5f, 0.5f);
        mesh.getRoot().addOrReplaceChild("link", bars, PartPose.ZERO);
        return LayerDefinition.create(mesh, 32, 32).bakeRoot().getChild("link");
    }
}
