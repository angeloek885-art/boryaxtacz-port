package ru.angel885.boryaxtacz.bridge;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import net.donila.friend.task.Fight;
import ru.angel885.boryaxtacz.BoryaTaCZ;

public class FightUpgradeDetector {
    private static final String OPEN_SKILLS = "net.donila.friend.skills.OpenSkills";
    private static volatile Method unlockedMethod;
    private static volatile boolean resolved;

    public static boolean isFightUnlocked() {
        Method method = getMethod();
        if (method == null) {
            return false;
        }
        try {
            Object result = method.invoke(null);
            if (result instanceof Boolean value) {
                return value;
            }
            return false;
        } catch (Exception exception) {
            BoryaTaCZ.LOGGER.warn("Не удалось проверить улучшение «Бой»", exception);
            return false;
        }
    }

    private static Method getMethod() {
        if (resolved) {
            return unlockedMethod;
        }
        synchronized (FightUpgradeDetector.class) {
            if (resolved) {
                return unlockedMethod;
            }
            try {
                String methodName = findOpenSkillsBooleanMethod();
                if (methodName == null) {
                    throw new IllegalStateException("Fight.class не ссылается на ожидаемый OpenSkills()Z");
                }
                Class<?> openSkills = Class.forName(OPEN_SKILLS, false, Fight.class.getClassLoader());
                Method method = openSkills.getDeclaredMethod(methodName);
                method.setAccessible(true);
                unlockedMethod = method;
                BoryaTaCZ.LOGGER.info("Привязана проверка улучшения «Бой» из mcfriend: {}", methodName);
            } catch (Throwable throwable) {
                BoryaTaCZ.LOGGER.error("Не удалось найти флаг разблокировки «Бой»; передача оружия заблокирована", throwable);
            } finally {
                resolved = true;
            }
            return unlockedMethod;
        }
    }

    private static String findOpenSkillsBooleanMethod() throws IOException {
        try (InputStream resource = Fight.class.getResourceAsStream("Fight.class")) {
            if (resource == null) {
                throw new IOException("Fight.class resource not found");
            }
            DataInputStream input = new DataInputStream(resource);
            if (input.readInt() != 0xCAFEBABE) {
                throw new IOException("Invalid class file");
            }
            input.readUnsignedShort(); // minor
            input.readUnsignedShort(); // major
            int count = input.readUnsignedShort();
            Object[] pool = new Object[count];
            int[] tags = new int[count];

            for (int index = 1; index < count; index++) {
                int tag = input.readUnsignedByte();
                tags[index] = tag;
                switch (tag) {
                    case 1 -> pool[index] = input.readUTF();
                    case 3, 4 -> input.skipNBytes(4);
                    case 5, 6 -> {
                        input.skipNBytes(8);
                        index++;
                    }
                    case 7, 8, 16, 19, 20 -> pool[index] = input.readUnsignedShort();
                    case 9, 10, 11, 12, 17, 18 -> pool[index] = new int[]{input.readUnsignedShort(), input.readUnsignedShort()};
                    case 15 -> input.skipNBytes(3);
                    default -> throw new IOException("Unsupported constant-pool tag: " + tag);
                }
            }

            for (int index = 1; index < count; index++) {
                if (tags[index] == 10) {
                    int[] methodRef = (int[]) pool[index];
                    int classIndex = methodRef[0];
                    int nameAndTypeIndex = methodRef[1];
                    int classNameIndex = (Integer) pool[classIndex];
                    String owner = (String) pool[classNameIndex];
                    if ("net/donila/friend/skills/OpenSkills".equals(owner)) {
                        int[] nameAndType = (int[]) pool[nameAndTypeIndex];
                        String name = (String) pool[nameAndType[0]];
                        String descriptor = (String) pool[nameAndType[1]];
                        if ("()Z".equals(descriptor)) {
                            return name;
                        }
                    }
                }
            }
            return null;
        }
    }
}

