package ru.angel885.boryaxtacz.bridge;

import java.util.Set;
import java.util.UUID;
import net.donila.friend.entity.BoryaEntity;

public final class BoryaOwnerTags {
	private static final String PREFIX = "boryatacz:owner:";

	private BoryaOwnerTags() {
	}

	public static void setOwner(BoryaEntity borya, UUID owner) {
		for (String tag : Set.copyOf(borya.getCommandTags())) {
			if (tag.startsWith(PREFIX)) {
				borya.removeScoreboardTag(tag);
			}
		}

		if (owner != null) {
			borya.addCommandTag(PREFIX + owner);
		}
	}

	public static UUID getOwner(BoryaEntity borya) {
		for (String tag : borya.getCommandTags()) {
			if (tag.startsWith(PREFIX)) {
				try {
					return UUID.fromString(tag.substring(PREFIX.length()));
				} catch (IllegalArgumentException e) {
					return null;
				}
			}
		}

		return null;
	}
}
