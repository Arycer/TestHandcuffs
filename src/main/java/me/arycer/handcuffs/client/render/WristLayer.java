package me.arycer.handcuffs.client.render;

import me.arycer.handcuffs.client.ClientLinks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import me.arycer.handcuffs.TestHandcuffs;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

public final class WristLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final RenderType METAL = RenderType.entityCutoutNoCull(TestHandcuffs.id("textures/item/handcuffs.png"));

    public WristLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float age, float yaw, float pitch) {
        if (ClientLinks.getCuffs(player.getUUID()) == null || player.isInvisible()) {
            return;
        }
        VertexConsumer vertices = buffers.getBuffer(METAL);
        drawWrist(getParentModel().rightArm, true, pose, vertices, light);
        drawWrist(getParentModel().leftArm, false, pose, vertices, light);
    }

    private static void drawWrist(ModelPart arm, boolean right, PoseStack pose, VertexConsumer vertices, int light) {
        pose.pushPose();
        arm.translateAndRotate(pose);
        WristAssets.render(right, pose.last(), vertices, light);
        pose.popPose();
    }
}
