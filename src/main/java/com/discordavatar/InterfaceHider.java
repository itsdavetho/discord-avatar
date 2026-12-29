package com.discordavatar;

import java.util.ArrayList;
import java.util.List;
import net.runelite.api.widgets.Widget;

/** Hides chat, inventory, minimap and so on, but not the game view they surround. Use on the client thread. */
class InterfaceHider
{
	private static final int GAME_VIEW = 1337; // content type of the widget the world is drawn in

	private final List<Widget> hidden = new ArrayList<>();

	/** Safe to call every tick: the game may show or rebuild parts of the interface in between. */
	void hide(Widget[] roots)
	{
		List<Widget> path = new ArrayList<>();
		if (roots != null && find(roots, path))
		{
			hideAround(roots, path);
		}
	}

	void restore()
	{
		for (Widget w : hidden)
		{
			w.setHidden(false);
		}
		hidden.clear();
	}

	private static boolean find(Widget[] widgets, List<Widget> path)
	{
		for (Widget w : widgets)
		{
			if (w == null)
			{
				continue;
			}
			path.add(w);
			if (w.getContentType() == GAME_VIEW || find(children(w), path))
			{
				return true;
			}
			path.remove(path.size() - 1);
		}
		return false;
	}

	private void hideAround(Widget[] widgets, List<Widget> path)
	{
		for (Widget w : widgets)
		{
			if (w == null)
			{
				continue;
			}
			if (path.contains(w))
			{
				hideAround(children(w), path);
			}
			else if (!w.isSelfHidden())
			{
				w.setHidden(true);
				if (!hidden.contains(w))
				{
					hidden.add(w);
				}
			}
		}
	}

	private static Widget[] children(Widget w)
	{
		List<Widget> all = new ArrayList<>();
		for (Widget[] some : new Widget[][]{w.getStaticChildren(), w.getDynamicChildren(), w.getNestedChildren()})
		{
			if (some != null)
			{
				all.addAll(java.util.Arrays.asList(some));
			}
		}
		return all.toArray(new Widget[0]);
	}
}
