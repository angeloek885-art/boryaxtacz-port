package ru.angel885.boryaxtacz.bridge;

import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.IAmmoBox;
import com.tacz.guns.api.item.IGun;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.donila.friend.entity.BoryaEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import ru.angel885.boryaxtacz.combat.CombatController;

public class WeaponHandoffHelper {
    private static final double PICKUP_RANGE = 1.9;
    private static final long REJECT_COOLDOWN_TICKS = 40L;
    private static final Map<UUID, Long> LAST_REJECT_LINE = new HashMap<>();

    public static boolean tryAcceptItem(BoryaEntity borya, ItemStack stack, UUID owner, boolean silentReject) {
        if (stack.isEmpty()) {
            return false;
        }

        IGun offeredGun = IGun.getIGunOrNull(stack);
        if (offeredGun != null) {
            if (!FightUpgradeDetector.isFightUnlocked()) {
                sayReject(borya, "Воу, это что? Я пока не могу с этим драться!", silentReject);
                return false;
            }

            ItemStack currentHand = borya.getMainHandStack();
            Inventory bag = borya.bag();
            if (!currentHand.isEmpty()) {
                ItemStack leftOver = BagInventoryOps.insert(bag, currentHand);
                if (!leftOver.isEmpty()) {
                    sayReject(borya, "У меня руки заняты, а сумка уже полная.", silentReject);
                    return false;
                }
            }

            ItemStack weaponCopy = stack.copyWithCount(1);
            borya.setStackInHand(Hand.MAIN_HAND, weaponCopy);
            CombatController.triggerWeaponShowcase(borya);
            stack.decrement(1);
            BoryaOwnerTags.setOwner(borya, owner);
            IGunOperator.fromLivingEntity(borya).draw(() -> Objects.requireNonNull(borya.getMainHandStack()));
            BubbleDialogue.say(borya, WeaponDialogue.forWeapon(weaponCopy));
            return true;
        }

        IAmmo ammo = IAmmo.getIAmmoOrNull(stack);
        IAmmoBox ammoBox = stack.getItem() instanceof IAmmoBox box ? box : null;
        if (ammo != null || ammoBox != null) {
            List<ItemStack> allGuns = collectAllBoryaGuns(borya);
            if (allGuns.isEmpty()) {
                sayReject(borya, "Погоди, мне сначала нужно оружие.", silentReject);
                return false;
            }

            boolean compatible = false;
            for (ItemStack gunStack : allGuns) {
                if (ammo != null && ammo.isAmmoOfGun(gunStack, stack)) {
                    compatible = true;
                    break;
                }
                if (ammoBox != null && ammoBox.isAmmoBoxOfGun(gunStack, stack)) {
                    compatible = true;
                    break;
                }
            }

            if (!compatible) {
                sayReject(borya, "Кажется, эти патроны к моему оружию не подходят.", silentReject);
                return false;
            }

            int beforeCount = stack.getCount();
            ItemStack remainder = BagInventoryOps.insert(borya.bag(), stack);
            int accepted = beforeCount - remainder.getCount();
            if (accepted <= 0) {
                sayReject(borya, "Сумка забита, некуда положить патроны.", silentReject);
                return false;
            }

            stack.setCount(remainder.getCount());
            if (BoryaOwnerTags.getOwner(borya) == null && owner != null) {
                BoryaOwnerTags.setOwner(borya, owner);
            }
            BubbleDialogue.say(borya, "О, запас! Спасибо, пригодится.");
            return true;
        }

        return false;
    }

    public static void tickGroundPickup(BoryaEntity borya) {
        if (!(borya.getWorld() instanceof ServerWorld world)) {
            return;
        }
        List<ItemEntity> items = world.getEntitiesByClass(
            ItemEntity.class,
            borya.getBoundingBox().expand(PICKUP_RANGE),
            item -> item.isAlive() && !item.cannotPickup()
        );
        for (ItemEntity itemEntity : items) {
            ItemStack stack = itemEntity.getStack();
            if (isTaczGear(stack)) {
                UUID ownerUuid = resolveThrowerUuid(world, itemEntity);
                if (tryAcceptItem(borya, stack, ownerUuid, true)) {
                    borya.sendPickup(itemEntity, 1);
                    if (stack.isEmpty()) {
                        itemEntity.discard();
                    } else {
                        itemEntity.setStack(stack);
                    }
                }
            }
        }
    }

    public static int returnAllTaczGear(BoryaEntity borya, PlayerEntity player) {
        if (borya == null || player == null || borya.getWorld().isClient) {
            return 0;
        }
        int returnedStacks = 0;
        ItemStack mainHand = borya.getMainHandStack();
        if (isTaczGear(mainHand)) {
            giveOrDropToPlayer(player, mainHand.copy());
            borya.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);
            borya.clearSavedGun();
            CombatController.triggerWeaponShowcase(borya);
            returnedStacks++;
        }

        Inventory bag = borya.bag();
        for (int i = 0; i < bag.size(); i++) {
            ItemStack slotStack = bag.getStack(i);
            if (isTaczGear(slotStack)) {
                giveOrDropToPlayer(player, slotStack.copy());
                bag.setStack(i, ItemStack.EMPTY);
                returnedStacks++;
            }
        }

        if (returnedStacks > 0) {
            BubbleDialogue.say(borya, "Держи обратно весь арсенал!");
        } else {
            BubbleDialogue.say(borya, "У меня сейчас нет ни оружия, ни патронов.");
        }
        return returnedStacks;
    }

    public static List<ItemStack> collectAllBoryaGuns(BoryaEntity borya) {
        List<ItemStack> guns = new ArrayList<>();
        ItemStack hand = borya.getMainHandStack();
        if (IGun.getIGunOrNull(hand) != null) {
            guns.add(hand);
        }
        Inventory bag = borya.bag();
        for (int i = 0; i < bag.size(); i++) {
            ItemStack slotStack = bag.getStack(i);
            if (IGun.getIGunOrNull(slotStack) != null) {
                guns.add(slotStack);
            }
        }
        return guns;
    }

    private static void giveOrDropToPlayer(PlayerEntity player, ItemStack stack) {
        if (!player.getInventory().insertStack(stack) && !stack.isEmpty()) {
            player.dropItem(stack, false);
        }
    }

    private static boolean isTaczGear(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return IGun.getIGunOrNull(stack) != null
            || IAmmo.getIAmmoOrNull(stack) != null
            || stack.getItem() instanceof IAmmoBox;
    }

    private static UUID resolveThrowerUuid(ServerWorld world, ItemEntity itemEntity) {
        Entity owner = itemEntity.getOwner();
        if (owner != null) {
            return owner.getUuid();
        }
        PlayerEntity nearest = world.getClosestPlayer(itemEntity, 8.0);
        return nearest != null ? nearest.getUuid() : null;
    }

    private static void sayReject(BoryaEntity borya, String line, boolean silentReject) {
        if (silentReject) {
            return;
        }
        long now = borya.getWorld().getTime();
        long prev = LAST_REJECT_LINE.getOrDefault(borya.getUuid(), 0L);
        if (now - prev >= REJECT_COOLDOWN_TICKS) {
            LAST_REJECT_LINE.put(borya.getUuid(), now);
            BubbleDialogue.say(borya, line);
        }
    }
}


