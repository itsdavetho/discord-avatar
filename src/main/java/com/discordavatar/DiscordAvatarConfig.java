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

	@ConfigItem(keyName = "hideMe", name = "Hide me", description = "Leave me out of captured backgrounds", position = 6, hidden = true)
	default boolean hideMe()
	{
		return true;
	}

	@ConfigItem(keyName = "hidePlayers", name = "Hide other players", description = "Leave other players out of captured backgrounds", position = 7, hidden = true)
	default boolean hidePlayers()
	{
		return true;
	}

	@ConfigItem(keyName = "hideNpcs", name = "Hide NPCs", description = "Leave NPCs out of captured backgrounds", position = 8, hidden = true)
	default boolean hideNpcs()
	{
		return true;
	}

	@ConfigItem(keyName = "hideItems", name = "Hide ground items", description = "Leave ground items out of captured backgrounds", position = 9, hidden = true)
	default boolean hideItems()
	{
		return true;
	}

	@ConfigItem(keyName = "hideInterface", name = "Hide the interface", description = "Leave the interface out of captured backgrounds", position = 10, hidden = true)
	default boolean hideInterface()
	{
		return true;
	}

	@ConfigItem(keyName = "hideOverlays", name = "Hide overlays", description = "Leave overlays from other plugins out of captured backgrounds", position = 11, hidden = true)
	default boolean hideOverlays()
	{
		return true;
	}

	@ConfigItem(keyName = "hideAbove", name = "Hide things above heads", description = "Leave hitsplats, health bars and overhead text out of captured backgrounds", position = 12, hidden = true)
	default boolean hideAbove()
	{
		return true;
	}

	@Range(max = 359)
	@ConfigItem(keyName = "angle", name = "View angle", description = "Turn the character (180 = other side)", position = 2, hidden = true)
	default int angle()
	{
		return 15;
	}

	@ConfigItem(keyName = "turning", name = "Turn slowly", description = "Turn the full body from side to side", position = 13, hidden = true)
	default boolean turning()
	{
		return true;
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
