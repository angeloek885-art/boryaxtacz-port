package ru.kas1mov.boryatacz;

import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.IAmmoBox;
import com.tacz.guns.api.item.IGun;
import net.donila.friend.entity.BoryaEntity;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.world.World;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.kas1mov.boryatacz.bridge.WeaponHandoffHelper;

import java.util.Comparator;
import java.util.List;

public class BoryaTaCZ implements ModInitializer {
    public static final String MOD_ID = "boryatacz";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    // Идентификатор пакета для 1.20.1 (вместо ReturnGearPayload из 1.21.1)
    public static final Identifier RETURN_GEAR_PACKET_ID = new Identifier(MOD_ID, "return_gear");

    @Override
    public void onInitialize() {
        // Регистрация приема пакета возврата экипировки (старый API Fabric 1.20.1)
        ServerPlayNetworking.registerGlobalReceiver(RETURN_GEAR_PACKET_ID, (server, player, handler, buf, responseSender) -> {
            server.execute(() -> {
                List<BoryaEntity> nearby = player.getServerWorld().getEntitiesByClass(
                        BoryaEntity.class,
                        player.getBoundingBox().expand(8.0),
                        Entity::isAlive
                );

                nearby.stream()
                        .min(Comparator.comparingDouble(player::squaredDistanceTo))
                        .ifPresent(borya -> WeaponHandoffHelper.returnAllTaczGear(borya, player));
            });
        });

        // Обработка взаимодействия (ПКМ) с Борей
        UseEntityCallback.EVENT.register(this::onEntityInteract);

        LOGGER.info("Borya × TaCZ v0.2.0 initialized");
    }

    private ActionResult onEntityInteract(PlayerEntity player, World world, Hand hand, Entity entity, EntityHitResult hitResult) {
        if (hand != Hand.MAIN_HAND || !(entity instanceof BoryaEntity borya)) {
            return ActionResult.PASS;
        }

        ItemStack stack = player.getStackInHand(hand);

        // Если игрок присел (Shift + ПКМ) с пустой рукой — вернуть всё оружие и патроны TaCZ
        if (stack.isEmpty()) {
            if (player.isSneaking() && !world.isClient) {
                WeaponHandoffHelper.returnAllTaczGear(borya, player);
                return ActionResult.SUCCESS;
            }
            return ActionResult.PASS;
        }

        // Проверяем, является ли предмет оружием, патронами или коробкой патронов из TaCZ
        boolean isTaczGear = IGun.getIGunOrNull(stack) != null
                || IAmmo.getIAmmoOrNull(stack) != null
                || stack.getItem() instanceof IAmmoBox;

        if (!isTaczGear) {
            return ActionResult.PASS;
        }

        if (world.isClient) {
            return ActionResult.SUCCESS;
        }

        // Копируем предмет и пытаемся передать Боре
        ItemStack copy = stack.copy();
        boolean offered = borya.tryAcceptItem(copy, player.getUuid(), true);

        if (offered) {
            if (!player.getAbilities().creativeMode) {
                player.setStackInHand(hand, ItemStack.EMPTY);
            }
            return ActionResult.SUCCESS;
        }

        return ActionResult.PASS;
    }
}

