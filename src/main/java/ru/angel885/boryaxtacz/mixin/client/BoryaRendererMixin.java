package ru.angel885.boryaxtacz.mixin.client;

import net.donila.friend.client.BoryaRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.feature.HeldItemFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BoryaRenderer.class)
public class BoryaRendererMixin {

    @Inject(method = "<init>", at = @At("TAIL"))
    private void boryatacz$addHeldItemLayer(EntityRendererFactory.Context context, CallbackInfo ci) {
        LivingEntityRendererAccessor accessor = (LivingEntityRendererAccessor) this;
        accessor.boryatacz$invokeAddFeature(
                new HeldItemFeatureRenderer<>((FeatureRendererContext<?, ?>) this, context.getHeldItemRenderer())
        );
    }
}

