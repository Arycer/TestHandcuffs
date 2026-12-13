package me.arycer.handcuffs.cuff;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public enum CuffPosition {
    FRONT("handcuffsfront", "message.testhandcuffs.front"),
    BACK("handcuffs", "message.testhandcuffs.back");

    private final String animation;
    private final String translation;

    CuffPosition(String animation, String translation) {
        this.animation = animation;
        this.translation = translation;
    }

    public String animation() {
        return animation;
    }

    public String translation() {
        return translation;
    }

    public static CuffPosition fromLocalHit(LivingEntity target, Vec3 localPosition) {
        double yaw = Math.toRadians(target.yBodyRot);
        double frontX = -Math.sin(yaw);
        double frontZ = Math.cos(yaw);
        double frontProjection = localPosition.x * frontX + localPosition.z * frontZ;
        return frontProjection >= 0 ? FRONT : BACK;
    }
}
