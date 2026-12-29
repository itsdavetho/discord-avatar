package com.discordavatar;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Range;

@ConfigGroup("discordavatar")
public interface DiscordAvatarConfig extends Config
{
	@ConfigItem(keyName = "url", name = "Bot URL", description = "Upload address of your bot", position = 0, hidden = true,
		warning = "Uploading sends your character image and IP address to this server, which is not run by RuneLite.")
	default String url()
	{
		return "http://localhost:8080/upload";
	}

	@ConfigItem(keyName = "key", name = "Personal key", description = "Key from /avatar in Discord. Never sent, only used to sign uploads", secret = true, position = 1, hidden = true)
	default String key()
	{
		return "";
	}

	@ConfigItem(keyName = "pose", name = "Animation", description = "What your character does in the picture", position = 2, hidden = true)
	default Pose pose()
	{
		return Pose.IDLE;
	}

	@ConfigItem(keyName = "keepNpcs", name = "Keep NPCs in backgrounds", description = "Show NPCs in captured backgrounds. Players are always hidden", position = 5)
	default boolean keepNpcs()
	{
		return false;
	}

	@Range(max = 359)
	@ConfigItem(keyName = "angle", name = "View angle", description = "Turn the character (180 = other side)", position = 2)
	default int angle()
	{
		return 15;
	}

	@Range(max = 90)
	@ConfigItem(keyName = "sway", name = "Sway degrees", description = "How far the full body turns each way", position = 3)
	default int sway()
	{
		return 25;
	}

	@Range(min = 40, max = 160)
	@ConfigItem(keyName = "headSize", name = "Head framing", description = "Lower = closer zoom on the head", position = 4)
	default int headSize()
	{
		return 75;
	}
}
