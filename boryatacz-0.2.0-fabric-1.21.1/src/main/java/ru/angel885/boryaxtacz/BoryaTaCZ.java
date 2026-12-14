package ru.angel885.boryaxtacz;

import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.IAmmoBox;
import com.tacz.guns.api.item.IGun;
import net.donila.friend.entity.BoryaEntity;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.angel885.boryaxtacz.bridge.WeaponHandoffHelper;

import java.util.Comparator;
import java.util.List;

public final class BoryaTaCZ implements ModInitializer {
	public static final String MOD_ID = "boryaxtacz";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
	public static final Identifier RETURN_GEAR_PACKET_ID = new Identifier(MOD_ID, "return_gear");

	@Override
	public void onInitialize() {
		ServerPlayNetworking.registerGlobalReceiver(RETURN_GEAR_PACKET_ID, (server, player, handler, buf, responseSender) -> {
			server.execute(() -> {
				List<BoryaEntity> nearby = player.getWorld().getEntitiesByClass(
						BoryaEntity.class,
						player.getBoundingBox().expand(12.0),
						LivingEntity::isAlive
				);
				nearby.stream()
						.min(Comparator.comparingDouble(b -> b.squaredDistanceTo(player)))
						.ifPresent(borya -> WeaponHandoffHelper.returnAllTaczGear(borya, player));
			});
		});

		UseEntityCallback.EVENT.register(BoryaTaCZ::onEntityInteract);
		LOGGER.info("Borya × TaCZ v0.2.0 initialized");
	}

	private static ActionResult onEntityInteract(PlayerEntity player, World world, Hand hand, Entity entity, @Nullable EntityHitResult hitResult) {
		if (hand != Hand.MAIN_HAND) {
			return ActionResult.PASS;
		}
		if (!(entity instanceof BoryaEntity borya)) {
			return ActionResult.PASS;
		}

		ItemStack offered = player.getStackInHand(hand);
		if (offered.isEmpty() && player.isSneaking()) {
			if (!world.isClient) {
				WeaponHandoffHelper.returnAllTaczGear(borya, player);
			}
			return ActionResult.SUCCESS;
		}

		if (offered.isEmpty()) {
			return ActionResult.PASS;
		}

		boolean isTaczGear = IGun.getIGunOrNull(offered) != null
				|| IAmmo.getIAmmoOrNull(offered) != null
				|| offered.getItem() instanceof IAmmoBox;

		if (!isTaczGear) {
			return ActionResult.PASS;
		}

		if (!world.isClient) {
			if (player.getAbilities().creativeMode) {
				ItemStack copy = offered.copy();
				WeaponHandoffHelper.tryAcceptItem(borya, copy, player.getUuid(), false);
			} else {
				WeaponHandoffHelper.tryAcceptItem(borya, offered, player.getUuid(), false);
				player.setStackInHand(hand, offered.isEmpty() ? ItemStack.EMPTY : offered);
			}
		}

		return ActionResult.SUCCESS;
	}
}

