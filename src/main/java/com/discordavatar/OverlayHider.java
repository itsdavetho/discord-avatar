package com.discordavatar;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.runelite.client.ui.overlay.Overlay;

/** Takes other plugins' overlays off the screen and puts them back. Use on the client thread. */
class OverlayHider
{
	// These only keep moved parts of the interface in place and draw nothing themselves
	private static final String LAYOUT = "net.runelite.client.ui.overlay.WidgetOverlays";

	private final Supplier<List<Overlay>> showing;
	private final Consumer<Overlay> remove, add;
	private final Predicate<Overlay> stillWanted;
	private final List<Overlay> hidden = new ArrayList<>();

	OverlayHider(Supplier<List<Overlay>> showing, Consumer<Overlay> remove, Consumer<Overlay> add, Predicate<Overlay> stillWanted)
	{
		this.showing = showing;
		this.remove = remove;
		this.add = add;
		this.stillWanted = stillWanted;
	}

	/** Safe to call every tick: a plugin may add an overlay in between. */
	void hide()
	{
		for (Overlay o : showing.get())
		{
			if (!o.getClass().getName().startsWith(LAYOUT))
			{
				remove.accept(o);
				if (!hidden.contains(o))
				{
					hidden.add(o);
				}
			}
		}
	}

	/** Leaves out overlays whose plugin was turned off in the meantime. */
	void restore()
	{
		for (Overlay o : hidden)
		{
			if (stillWanted.test(o))
			{
				add.accept(o);
			}
		}
		hidden.clear();
	}
}
