package ru.angel885.boryaxtacz.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import ru.angel885.boryaxtacz.BoryaTaCZ;

public final class BoryaTaCZClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
			String className = screen.getClass().getName();
			if (className.startsWith("net.donila.friend.")) {
				BoryaTaCZ.LOGGER.info("Открыт экран Borya: {}", className);

				int buttonWidth = 210;
				int buttonHeight = 20;
				int x = (scaledWidth - buttonWidth) / 2;
				int y = scaledHeight - 32;

				ButtonWidget returnButton = ButtonWidget.builder(
						Text.literal("Верни все оружия и патроны (TaCZ)"),
						button -> {
							ClientPlayNetworking.send(BoryaTaCZ.RETURN_GEAR_PACKET_ID, PacketByteBufs.empty());
							screen.close();
						}
				).dimensions(x, y, buttonWidth, buttonHeight).build();

				Screens.getButtons(screen).add(returnButton);
			}
		});
	}
}
