package me.arycer.handcuffs.mixin;

import me.arycer.handcuffs.client.ClientLinks;
import me.arycer.handcuffs.client.render.WristAssets;
import me.arycer.handcuffs.network.CuffNetwork;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
abstract class PlayerModelMixin<T extends LivingEntity> extends HumanoidModel<T> {
    private PlayerModelMixin(ModelPart root) {
        super(root);
    }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("RETURN"))
    private void testhandcuffs$poseArms(T entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                                      float netHeadYaw, float headPitch, CallbackInfo callback) {
        CuffNetwork.CuffState state = ClientLinks.getCuffs(entity.getUUID());
        if (state != null) {
            WristAssets.pose(state.position(), rightArm, leftArm);
            PlayerModel<?> model = (PlayerModel<?>) (Object) this;
            model.rightSleeve.copyFrom(rightArm);
            model.leftSleeve.copyFrom(leftArm);
        }
    }
}
