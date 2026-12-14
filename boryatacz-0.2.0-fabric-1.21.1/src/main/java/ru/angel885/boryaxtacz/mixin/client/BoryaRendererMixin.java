package ru.angel885.boryaxtacz.mixin.client;

import net.donila.friend.client.BoryaRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.feature.HeldItemFeatureRenderer;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.angel885.boryaxtacz.mixin.LivingEntityRendererAccessor;

@Mixin(BoryaRenderer.class)
public class BoryaRendererMixin {

    @SuppressWarnings({"unchecked", "rawtypes"})
    @Inject(method = "<init>", at = @At("TAIL"))
    private void boryatacz$addHeldItemLayer(EntityRendererFactory.Context context, CallbackInfo ci) {
        LivingEntityRendererAccessor accessor = (LivingEntityRendererAccessor) this;
        accessor.boryatacz$invokeAddFeature(
                new HeldItemFeatureRenderer((FeatureRendererContext<LivingEntity, EntityModel<LivingEntity>>) this, context.getHeldItemRenderer())
        );
    }
}
