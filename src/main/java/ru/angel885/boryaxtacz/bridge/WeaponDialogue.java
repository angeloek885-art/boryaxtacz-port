package ru.angel885.boryaxtacz.bridge;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.resource.index.CommonGunIndex;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;

public class WeaponDialogue {
    public static String forWeapon(ItemStack stack) {
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun == null) {
            return "О, новое оружие! Спасибо!";
        }
        Identifier id = gun.getGunId(stack);
        String path = id == null ? "" : id.getPath().toLowerCase(Locale.ROOT);
        String type = "";
        if (id != null) {
            type = TimelessAPI.getCommonGunIndex(id)
                .map(CommonGunIndex::getType)
                .orElse("")
                .toLowerCase(Locale.ROOT);
        }
        String key = type + " " + path;

        if (key.contains("revolver")) {
            return choose(
                "Ого, револьвер! Я их видел только в кино!",
                "Ничего себе, настоящий револьвер!",
                "О, револьвер! Вот это неожиданно."
            );
        }
        if (key.contains("shotgun") || key.contains("shot_gun")) {
            return choose(
                "Ух ты, дробовик! Выглядит внушительно.",
                "Ого, вот это штука!",
                "С таким точно не соскучишься."
            );
        }
        if (key.contains("sniper") || key.contains("marksman") || key.contains("bolt")) {
            return choose(
                "Так, снайперская винтовка? Это уже для дальних дистанций.",
                "Ого, какая длинная! Надеюсь, прицел хороший.",
                "Хм, серьёзная вещь. Буду держать дистанцию."
            );
        }
        if (key.contains("smg") || key.contains("submachine") || key.contains("machine_pistol")) {
            return choose(
                "Ого, компактная и скорострельная!",
                "Вот это темп! Интересная штука.",
                "Кажется, с ней будет шумно."
            );
        }
        if (key.contains("pistol") || key.contains("handgun")) {
            return choose(
                "О, пистолет! Компактный, мне нравится.",
                "Неплохо! Такой удобно держать.",
                "Пистолет? Отлично, спасибо!"
            );
        }
        if (key.contains("rifle") || key.contains("assault") || key.contains("carbine")) {
            return choose(
                "Ух ты, серьёзное оружие!",
                "Ого, винтовка! Спасибо, присмотрю за ней.",
                "Так, теперь я вооружён по-настоящему."
            );
        }
        return choose(
            "Ого, что за интересная штука! Спасибо!",
            "Ха, такого у меня ещё не было.",
            "Выглядит серьёзно. Попробую разобраться."
        );
    }

    private static String choose(String... lines) {
        return lines[ThreadLocalRandom.current().nextInt(lines.length)];
    }
}

