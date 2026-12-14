package ru.angel885.boryaxtacz.combat;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.IAmmoBox;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.resource.index.CommonGunIndex;
import net.donila.friend.entity.BoryaEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SwordItem;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.angel885.boryaxtacz.bridge.BagInventoryOps;
import ru.angel885.boryaxtacz.bridge.BoryaOwnerTags;
import ru.angel885.boryaxtacz.bridge.BubbleDialogue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class CombatController {
	private static final double DETECTION_RANGE = 24.0;
	private static final double MELEE_SWITCH_DIST = 5.5;
	private static final double KITE_MIN_DIST = 10.0;
	private static final double IDEAL_RANGE_DIST = 14.0;
	private static final long SHOWCASE_TICKS = 30L;
	private static final long RELOAD_DURATION_TICKS = 45L;
	private static final long NO_AMMO_CHAT_INTERVAL = 240L;
	private static final Map<UUID, UUID> LAST_TARGET = new HashMap<>();
	private static final Map<UUID, Long> LAST_NO_AMMO_LINE = new HashMap<>();
	private static final Map<UUID, Long> SHOWCASE_UNTIL = new HashMap<>();
	private static final Map<UUID, Long> RELOAD_FINISH_TICK = new HashMap<>();
	private static final Map<UUID, ItemStack> SAVED_GUN = new HashMap<>();

	private CombatController() {
	}

	public static void triggerWeaponShowcase(BoryaEntity borya) {
		if (borya != null && borya.getWorld() != null) {
			SHOWCASE_UNTIL.put(borya.getUuid(), borya.getWorld().getTime() + SHOWCASE_TICKS);
			ItemStack hand = borya.getMainHandStack();
			if (IGun.getIGunOrNull(hand) != null) {
				SAVED_GUN.put(borya.getUuid(), hand.copy());
			}
		}
	}

	public static void clearSavedGun(BoryaEntity borya) {
		if (borya != null) {
			UUID id = borya.getUuid();
			SAVED_GUN.remove(id);
			SHOWCASE_UNTIL.remove(id);
			RELOAD_FINISH_TICK.remove(id);
		}
	}

	public static void tick(BoryaEntity borya) {
		if (borya.getWorld() instanceof ServerWorld world && !borya.isRemoved() && borya.isAlive()) {
			Inventory bag = borya.bag();
			ItemStack mainHand = borya.getMainHandStack();
			protectGunFromOverwrite(borya, bag, mainHand);
			boolean hasGunAnywhere = IGun.getIGunOrNull(borya.getMainHandStack()) != null || findGunSlotInBag(bag) != -1;
			if (!hasGunAnywhere) {
				clearCombatState(borya, false);
				return;
			}

			PlayerEntity owner = findOwner(world, BoryaOwnerTags.getOwner(borya));
			MobEntity target = findThreat(borya, owner, DETECTION_RANGE);
			if (target == null) {
				RELOAD_FINISH_TICK.remove(borya.getUuid());
				IGunOperator operator = IGunOperator.fromLivingEntity(borya);
				operator.aim(false);
				long now = world.getTime();
				long showcaseEnd = SHOWCASE_UNTIL.getOrDefault(borya.getUuid(), 0L);
				if (now >= showcaseEnd) {
					holsterGunToBag(borya, bag);
				}

				clearCombatState(borya, true);
				return;
			}

			SHOWCASE_UNTIL.remove(borya.getUuid());
			LAST_TARGET.put(borya.getUuid(), target.getUuid());
			double dist = Math.sqrt(borya.squaredDistanceTo(target));
			int swordSlot = findBestSwordSlotInBag(bag);
			boolean hasSword = borya.getMainHandStack().getItem() instanceof SwordItem || swordSlot != -1;
			if (dist <= MELEE_SWITCH_DIST && hasSword) {
				RELOAD_FINISH_TICK.remove(borya.getUuid());
				equipSwordFromBag(borya, bag, swordSlot);
				return;
			}

			equipGunFromBag(borya, bag);
			ItemStack weapon = borya.getMainHandStack();
			IGun gun = IGun.getIGunOrNull(weapon);
			if (gun == null) {
				return;
			}

			IGunOperator operator = IGunOperator.fromLivingEntity(borya);
			if (operator.getDataHolder().currentGunItem == null) {
				operator.draw(borya::getMainHandStack);
			}

			handleKitingMovement(borya, target, dist);
			Vec3d aimDelta = target.getBoundingBox().getCenter().subtract(borya.getEyePos());
			double horizontalDist = Math.sqrt(aimDelta.x * aimDelta.x + aimDelta.z * aimDelta.z);
			float exactYaw = (float) (MathHelper.atan2(aimDelta.z, aimDelta.x) * (180.0 / Math.PI)) - 90.0F;
			float exactPitch = (float) (-MathHelper.atan2(aimDelta.y, horizontalDist) * (180.0 / Math.PI));
			borya.getLookControl().lookAt(target, 60.0F, 60.0F);
			borya.setHeadYaw(exactYaw);
			borya.setBodyYaw(exactYaw);
			borya.setYaw(exactYaw);
			borya.setPitch(exactPitch);

			long now = world.getTime();
			UUID id = borya.getUuid();
			Long finishTick = RELOAD_FINISH_TICK.get(id);
			if (finishTick != null) {
				operator.aim(false);
				if (now >= finishTick) {
					RELOAD_FINISH_TICK.remove(id);
					finishReloadFromBag(borya, bag, weapon, gun);
				}

				return;
			}

			if (gun.getCurrentAmmoCount(weapon) <= 0) {
				operator.aim(false);
				if (hasCompatibleAmmoInBag(bag, weapon)) {
					RELOAD_FINISH_TICK.put(id, now + RELOAD_DURATION_TICKS);
					operator.reload();
					BubbleDialogue.say(borya, "Перезаряжаюсь!");
				} else {
					long previous = LAST_NO_AMMO_LINE.getOrDefault(id, -100000L);
					if (now - previous >= NO_AMMO_CHAT_INTERVAL) {
						LAST_NO_AMMO_LINE.put(id, now);
						BubbleDialogue.say(borya, "Слушай, у меня патроны закончились. Подкинешь?");
					}
				}

				return;
			}

			operator.aim(true);
			if (!borya.canSee(target)) {
				return;
			}

			ShootResult result = operator.shoot(() -> exactPitch, () -> exactYaw);
			if (result == ShootResult.SUCCESS) {
				float damage = resolveGunDamage(weapon, gun);
				target.damage(world.getDamageSources().mobAttack(borya), damage);
				target.timeUntilRegen = 0;
			} else if (result == ShootResult.NO_AMMO && hasCompatibleAmmoInBag(bag, weapon)) {
				RELOAD_FINISH_TICK.put(id, now + RELOAD_DURATION_TICKS);
				operator.reload();
				BubbleDialogue.say(borya, "Перезаряжаюсь!");
			}
		}
	}

	private static void protectGunFromOverwrite(BoryaEntity borya, Inventory bag, ItemStack mainHand) {
		UUID id = borya.getUuid();
		ItemStack saved = SAVED_GUN.get(id);
		if (saved == null || saved.isEmpty()) {
			if (IGun.getIGunOrNull(mainHand) != null) {
				SAVED_GUN.put(id, mainHand.copy());
			}
			return;
		}
		if (IGun.getIGunOrNull(mainHand) != null) {
			SAVED_GUN.put(id, mainHand.copy());
			return;
		}
		if (findGunSlotInBag(bag) != -1) {
			SAVED_GUN.remove(id);
			return;
		}
		if (!mainHand.isEmpty()) {
			ItemStack left = BagInventoryOps.insert(bag, mainHand.copy());
			if (!left.isEmpty()) {
				return;
			}
		}
		borya.setStackInHand(Hand.MAIN_HAND, saved.copy());
	}

	private static boolean hasCompatibleAmmoInBag(Inventory bag, ItemStack weapon) {
		for (int i = 0; i < bag.size(); i++) {
			ItemStack stack = bag.getStack(i);
			if (!stack.isEmpty()) {
				IAmmo ammo = IAmmo.getIAmmoOrNull(stack);
				if (ammo != null && ammo.isAmmoOfGun(weapon, stack)) {
					return true;
				}

				if (stack.getItem() instanceof IAmmoBox ammoBox && ammoBox.isAmmoBoxOfGun(weapon, stack) && ammoBox.getAmmoCount(stack) > 0) {
					return true;
				}
			}
		}

		return false;
	}

	private static void finishReloadFromBag(BoryaEntity borya, Inventory bag, ItemStack weapon, IGun gun) {
		int current = Math.max(0, gun.getCurrentAmmoCount(weapon));
		int maxAmmo = resolveMaxAmmo(weapon, gun);
		int needed = maxAmmo - current;
		if (needed > 0) {
			int loaded = 0;

			for (int i = 0; i < bag.size() && loaded < needed; i++) {
				ItemStack stack = bag.getStack(i);
				if (!stack.isEmpty()) {
					IAmmo ammo = IAmmo.getIAmmoOrNull(stack);
					if (ammo != null && ammo.isAmmoOfGun(weapon, stack)) {
						int take = Math.min(needed - loaded, stack.getCount());
						stack.decrement(take);
						loaded += take;
						if (stack.isEmpty()) {
							bag.setStack(i, ItemStack.EMPTY);
						}
					} else {
						Item item = stack.getItem();
						if (item instanceof IAmmoBox ammoBox && ammoBox.isAmmoBoxOfGun(weapon, stack)) {
							int boxCount = ammoBox.getAmmoCount(stack);
							if (boxCount > 0) {
								int take = Math.min(needed - loaded, boxCount);
								ammoBox.setAmmoCount(stack, boxCount - take);
								loaded += take;
							}
						}
					}
				}
			}

			if (loaded > 0) {
				bag.markDirty();
				gun.setCurrentAmmoCount(weapon, current + loaded);
				borya.setStackInHand(Hand.MAIN_HAND, weapon);
				SAVED_GUN.put(borya.getUuid(), weapon.copy());
			}
		}
	}

	private static void holsterGunToBag(BoryaEntity borya, Inventory bag) {
		ItemStack hand = borya.getMainHandStack();
		if (IGun.getIGunOrNull(hand) != null) {
			ItemStack left = BagInventoryOps.insert(bag, hand.copy());
			if (left.isEmpty()) {
				SAVED_GUN.remove(borya.getUuid());
				borya.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);
			}
		}
	}

	private static void equipGunFromBag(BoryaEntity borya, Inventory bag) {
		ItemStack hand = borya.getMainHandStack();
		if (IGun.getIGunOrNull(hand) == null) {
			int gunSlot = findGunSlotInBag(bag);
			if (gunSlot != -1) {
				ItemStack gunStack = bag.getStack(gunSlot).copy();
				bag.setStack(gunSlot, ItemStack.EMPTY);
				if (!hand.isEmpty()) {
					ItemStack left = BagInventoryOps.insert(bag, hand.copy());
					if (!left.isEmpty()) {
						bag.setStack(gunSlot, gunStack);
						return;
					}
				}

				SAVED_GUN.put(borya.getUuid(), gunStack.copy());
				borya.setStackInHand(Hand.MAIN_HAND, gunStack);
			}
		}
	}

	private static void equipSwordFromBag(BoryaEntity borya, Inventory bag, int swordSlot) {
		ItemStack hand = borya.getMainHandStack();
		if (!(hand.getItem() instanceof SwordItem)) {if (swordSlot != -1) {
ItemStack swordStack = bag.getStack(swordSlot).copy();
bag.setStack(swordSlot, ItemStack.EMPTY);
if (!hand.isEmpty()) {
ItemStack left = BagInventoryOps.insert(bag, hand.copy());
if (!left.isEmpty()) {
bag.setStack(swordSlot, swordStack);
return;
}
}
SAVED_GUN.remove(borya.getUuid());
borya.setStackInHand(Hand.MAIN_HAND, swordStack);
}
}
}
private static int findGunSlotInBag(Inventory bag) {
for (int i = 0; i < bag.size(); i++) {
if (IGun.getIGunOrNull(bag.getStack(i)) != null) {
return i;
}
}
return -1;
}
private static int findBestSwordSlotInBag(Inventory bag) {
int bestSlot = -1;
float bestDamage = -1.0F;
for (int i = 0; i < bag.size(); i++) {
ItemStack stack = bag.getStack(i);
if (stack.getItem() instanceof SwordItem sword) {
float dmg = sword.getMaterial().getAttackDamage();
if (dmg > bestDamage) {
bestDamage = dmg;
bestSlot = i;
}
}
}
return bestSlot;
}
private static void handleKitingMovement(BoryaEntity borya, MobEntity target, double dist) {
if (dist < KITE_MIN_DIST) {
Vec3d away = borya.getPos().subtract(target.getPos());
Vec3d flatAway = new Vec3d(away.x, 0.0, away.z);
if (flatAway.length() < 0.001) {
flatAway = new Vec3d(1.0, 0.0, 0.0);
} else {
flatAway = flatAway.normalize();
}
double strafeSign = borya.getWorld().getTime() / 40L % 2L == 0L ? 0.45 : -0.45;
Vec3d strafe = new Vec3d(-flatAway.z * strafeSign, 0.0, flatAway.x * strafeSign);
Vec3d moveDir = flatAway.add(strafe).normalize();
double stepDist = Math.max(4.0, IDEAL_RANGE_DIST - dist);
Vec3d dest = borya.getPos().add(moveDir.multiply(stepDist));
borya.getNavigation().startMovingTo(dest.x, borya.getY(), dest.z, 1.25);
}
}
private static MobEntity findThreat(BoryaEntity borya, PlayerEntity owner, double range) {
List<Entity> list = borya.getWorld().getOtherEntities(borya, borya.getBoundingBox().expand(range));
MobEntity closest = null;
double bestDist = Double.MAX_VALUE;
for (Entity obj : list) {
if (obj instanceof MobEntity mob) {
if (mob.isAlive() && (mob.getTarget() == borya || (owner != null && mob.getTarget() == owner)) && borya.canSee(mob)) {
double d = mob.squaredDistanceTo(borya);
if (d < bestDist) {
bestDist = d;
closest = mob;
}
}
}
}
return closest;
}
private static PlayerEntity findOwner(ServerWorld world, UUID ownerId) {
return ownerId == null ? null : world.getPlayers().stream()
.filter(player -> player.getUuid().equals(ownerId))
.findFirst()
.orElse(null);
}
private static void clearCombatState(BoryaEntity borya, boolean sayClear) {
UUID previous = LAST_TARGET.remove(borya.getUuid());
if (previous != null && sayClear) {
BubbleDialogue.say(borya, "Фух, кажется, всё.");
}
}
private static int resolveMaxAmmo(ItemStack weapon, IGun gun) {
try {
Identifier gunId = gun.getGunId(weapon);
Optional<CommonGunIndex> indexOpt = TimelessAPI.getCommonGunIndex(gunId);
if (indexOpt.isPresent()) {
return indexOpt.get().getGunData().getAmmoAmount();
}
} catch (Throwable ignored) {
}
return 30;
}
private static float resolveGunDamage(ItemStack weapon, IGun gun) {
try {
Identifier gunId = gun.getGunId(weapon);
Optional<CommonGunIndex> indexOpt = TimelessAPI.getCommonGunIndex(gunId);
if (indexOpt.isPresent()) {
float baseDamage = indexOpt.get().getGunData().getBulletData().getDamageAmount();
if (baseDamage > 0.0F) {
return baseDamage;
}
}
} catch (Throwable ignored) {
}
return 7.0F;
}
}
