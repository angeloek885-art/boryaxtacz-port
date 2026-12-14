package ru.kas1mov.boryatacz.mixin;

import net.donila.friend.entity.BoryaEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.kas1mov.boryatacz.bridge.WeaponHandoffHelper;
import ru.kas1mov.boryatacz.combat.CombatController;

@Mixin(BoryaEntity.class)
public class BoryaEntityCombatMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void boryatacz$afterWalkerTick(CallbackInfo ci) {
        if ((Object) this instanceof BoryaEntity borya) {
            WeaponHandoffHelper.tickGroundPickup(borya);
            CombatController.tick(borya);
        }
    }
}

