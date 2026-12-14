package ru.kas1mov.boryatacz.bridge;

import java.lang.reflect.Method;
import java.util.Arrays;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.talk.Bubble;
import ru.kas1mov.boryatacz.BoryaTaCZ;

public class BubbleDialogue {
    private static final Method SAY_METHOD = resolveSayMethod();

    public static void say(BoryaEntity borya, String line) {
        if (borya == null || line == null || line.isBlank() || SAY_METHOD == null) {
            return;
        }
        try {
            SAY_METHOD.invoke(borya.bubble(), line);
        } catch (Exception exception) {
            BoryaTaCZ.LOGGER.warn("Не удалось показать реплику Бори", exception);
        }
    }

    private static Method resolveSayMethod() {
        return Arrays.stream(Bubble.class.getMethods())
            .filter(method -> method.getReturnType() == Void.TYPE)
            .filter(method -> Arrays.equals(method.getParameterTypes(), new Class<?>[]{String.class}))
            .findFirst()
            .orElseGet(() -> {
                BoryaTaCZ.LOGGER.warn("Не найден метод Bubble(String); реплики аддона будут отключены");
                return null;
            });
    }
}


