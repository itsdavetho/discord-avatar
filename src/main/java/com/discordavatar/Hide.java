package com.discordavatar;

import java.util.EnumSet;
import java.util.Set;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Renderable;
import net.runelite.api.TileItem;

/** What a background capture can leave out. Each one is a checkbox in the panel. */
enum Hide
{
	ME("Me", "hideMe"),
	PLAYERS("Other players", "hidePlayers"),
	NPCS("NPCs and pets", "hideNpcs"),
	ITEMS("Items on the ground", "hideItems"),
	ABOVE("Hitsplats, health bars, text above heads", "hideAbove"),
	INTERFACE("Interface (chat, inventory, minimap)", "hideInterface"),
	OVERLAYS("Overlays from other plugins", "hideOverlays");

	final String label, key;

	Hide(String label, String key)
	{
		this.label = label;
		this.key = key;
	}

	boolean on(DiscordAvatarConfig config)
	{
		switch (this)
		{
			case ME:
				return config.hideMe();
			case PLAYERS:
				return config.hidePlayers();
			case NPCS:
				return config.hideNpcs();
			case ITEMS:
				return config.hideItems();
			case ABOVE:
				return config.hideAbove();
			case INTERFACE:
				return config.hideInterface();
			default:
				return config.hideOverlays();
		}
	}

	static Set<Hide> chosen(DiscordAvatarConfig config)
	{
		Set<Hide> chosen = EnumSet.noneOf(Hide.class);
		for (Hide h : values())
		{
			if (h.on(config))
			{
				chosen.add(h);
			}
		}
		return chosen;
	}

	static boolean leavesOut(Set<Hide> chosen, Renderable thing, Player me)
	{
		if (thing instanceof Player)
		{
			return chosen.contains(thing == me ? ME : PLAYERS);
		}
		return thing instanceof NPC && chosen.contains(NPCS) || thing instanceof TileItem && chosen.contains(ITEMS);
	}
}
