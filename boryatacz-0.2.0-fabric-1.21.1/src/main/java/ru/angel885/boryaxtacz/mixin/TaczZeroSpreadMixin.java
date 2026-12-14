package ru.angel885.boryaxtacz.mixin;

import com.tacz.guns.entity.shooter.LivingEntityShoot;
import net.donila.friend.entity.BoryaEntity;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = LivingEntityShoot.class, remap = false)
public class TaczZeroSpreadMixin {

    @Shadow
    @Final
    private LivingEntity shooter;

    @ModifyArg(
            method = "shoot(Ljava/util/function/Supplier;Ljava/util/function/Supplier;J)Lcom/tacz/guns/api/entity/ShootResult;",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/tacz/guns/entity/EntityKineticBullet;method_24919(Lnet/minecraft/class_1297;FFFFF)V"
            ),
            index = 4,
            require = 0
    )
    private float boryatacz$zeroInaccuracyForBorya(float inaccuracy) {
        return this.shooter instanceof BoryaEntity ? 0.0f : inaccuracy;
    }
}

