package me.arycer.handcuffs.client.render;

import me.arycer.handcuffs.TestHandcuffs;
import me.arycer.handcuffs.item.HandcuffsItem;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;

public final class HandcuffsRenderer extends GeoItemRenderer<HandcuffsItem> {
    public HandcuffsRenderer() {
        super(new Model());
    }

    private static final class Model extends GeoModel<HandcuffsItem> {
        @Override
        public ResourceLocation getModelResource(HandcuffsItem item) {
            return TestHandcuffs.id("geo/handcuffs.geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(HandcuffsItem item) {
            return TestHandcuffs.id("textures/item/handcuffs.png");
        }

        @Override
        public ResourceLocation getAnimationResource(HandcuffsItem item) {
            return TestHandcuffs.id("animations/handcuffs.animation.json");
        }
    }
}
