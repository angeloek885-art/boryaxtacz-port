package ru.angel885.boryaxtacz.mixin;

import cn.sh1rocu.tacz.api.mixin.ItemHandlerCapability;
import cn.sh1rocu.tacz.util.itemhandler.IItemHandler;
import cn.sh1rocu.tacz.util.neoforge.LazyOptional; // ВНИМАНИЕ: в 1.20.1 может быть cn.sh1rocu.tacz.util.forge.LazyOptional
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.entity.WalkerEntity;
import net.minecraft.util.math.Direction;
import org.spongepowered.asm.mixin.Mixin;
import ru.angel885.boryaxtacz.bridge.BagItemHandler;

@Mixin(value = BoryaEntity.class, remap = false)
public class BoryaItemHandlerMixin implements ItemHandlerCapability {

    @Override
    public LazyOptional<IItemHandler> tacz$getItemHandler(Direction side) {
        WalkerEntity borya = (WalkerEntity) (Object) this;
        return LazyOptional.of(() -> new BagItemHandler(borya.bag()));
    }
}

