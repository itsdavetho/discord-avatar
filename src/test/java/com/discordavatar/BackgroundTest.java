package com.discordavatar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Projectile;
import net.runelite.api.Renderable;
import net.runelite.api.TileItem;
import net.runelite.api.widgets.Widget;
import net.runelite.client.ui.overlay.Overlay;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class BackgroundTest
{
	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private static BufferedImage canvas(int width, int height, Rectangle view)
	{
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		g.setColor(Color.RED);
		g.fillRect(0, 0, width, height);
		g.setColor(Color.GREEN);
		g.fill(view);
		g.dispose();
		return image;
	}

	@Test
	public void recordsThreeSecondsOfOnlyTheGameView()
	{
		Rectangle view = new Rectangle(4, 4, 512, 334);
		int[] camera = {1, 2, 3, 4, 5};
		Background b = new Background();
		int ticks = 0;
		// The picture is twice the canvas size, as on a scaled screen
		BufferedImage picture = canvas(1530, 1006, new Rectangle(8, 8, 1024, 668));
		while (b.tick(camera.clone(), () -> b.add(picture, view, 765, 503)) == Background.State.RUNNING)
		{
			ticks++;
		}
		assertEquals(Background.FRAMES, b.frames().size());
		assertTrue("ticks " + ticks, ticks >= 150 && ticks < 180);
		BufferedImage frame = b.frames().get(0);
		assertEquals(Background.WIDTH, frame.getWidth());
		for (int[] p : new int[][]{{0, 0}, {959, 0}, {0, 599}, {959, 599}, {480, 300}})
		{
			assertEquals(Color.GREEN.getRGB(), frame.getRGB(p[0], p[1]));
		}
	}

	@Test
	public void stopsWhenTheCameraMovesOrNothingArrives()
	{
		Background b = new Background();
		assertEquals(Background.State.RUNNING, b.tick(new int[]{1, 2}, () -> { }));
		assertEquals(Background.State.CAMERA_MOVED, b.tick(new int[]{1, 3}, () -> { }));
		Background slow = new Background();
		int[] asked = {0};
		Background.State state = Background.State.RUNNING;
		for (int n = 0; n < 600 && state == Background.State.RUNNING; n++)
		{
			state = slow.tick(new int[]{1}, () -> asked[0]++);
		}
		assertEquals(Background.State.TIMED_OUT, state);
		assertEquals(1, asked[0]);
	}

	private static <T extends Renderable> T thing(Class<T> type)
	{
		return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (p, m, args) -> null));
	}

	@Test
	public void eachCheckboxHidesOnlyItsOwnThings()
	{
		Player me = thing(Player.class);
		Map<Hide, Renderable> things = new HashMap<>();
		things.put(Hide.ME, me);
		things.put(Hide.PLAYERS, thing(Player.class));
		things.put(Hide.NPCS, thing(NPC.class));
		things.put(Hide.ITEMS, thing(TileItem.class));
		for (Hide ticked : Hide.values())
		{
			things.forEach((kind, thing) -> assertEquals(ticked + " " + kind, ticked == kind, Hide.leavesOut(EnumSet.of(ticked), thing, me)));
			assertFalse(Hide.leavesOut(EnumSet.allOf(Hide.class), thing(Projectile.class), me));
		}
	}

	private static Overlay overlay()
	{
		return new Overlay()
		{
			@Override
			public Dimension render(Graphics2D g)
			{
				return null;
			}
		};
	}

	@Test
	public void overlaysComeBackUnlessTheirPluginWasTurnedOff()
	{
		Overlay kept = overlay(), late = overlay(), off = overlay();
		List<Overlay> showing = new ArrayList<>(Arrays.asList(kept, off));
		OverlayHider hider = new OverlayHider(() -> new ArrayList<>(showing), showing::remove, showing::add, o -> o != off);
		hider.hide();
		assertTrue(showing.isEmpty());
		showing.add(late);
		hider.hide();
		assertTrue(showing.isEmpty());
		hider.restore();
		assertEquals(Arrays.asList(kept, late), showing);
		hider.restore();
		assertEquals(2, showing.size());
	}

	@Test
	public void loopsForwardsAndBackwards()
	{
		int[] order = new int[8];
		Arrays.setAll(order, n -> Background.pingPong(n, 4));
		assertEquals("[0, 1, 2, 3, 2, 1, 0, 1]", Arrays.toString(order));
		assertEquals(0, Background.pingPong(5, 1));
	}

	@Test
	public void savesReadablePictures() throws Exception
	{
		File out = new File(folder.getRoot(), "a/b");
		BufferedImage frame = Background.crop(canvas(960, 600, new Rectangle(0, 0, 960, 600)), new Rectangle(0, 0, 960, 600));
		Background.save(Arrays.asList(frame, frame), out);
		assertEquals(2, out.list().length);
		assertEquals(Background.HEIGHT, ImageIO.read(new File(out, "01.jpg")).getHeight());
	}

	private static Widget widget(Map<Widget, Boolean> hidden, int type, boolean startsHidden, Widget... children)
	{
		Widget[] self = new Widget[1];
		self[0] = (Widget) Proxy.newProxyInstance(Widget.class.getClassLoader(), new Class<?>[]{Widget.class}, (p, m, args) ->
		{
			switch (m.getName())
			{
				case "getContentType":
					return type;
				case "getStaticChildren":
					return children;
				case "isSelfHidden":
					return hidden.get(self[0]);
				case "setHidden":
					hidden.put(self[0], (Boolean) args[0]);
					return self[0];
				case "hashCode":
					return System.identityHashCode(p);
				case "equals":
					return p == args[0];
				default:
					return null;
			}
		});
		hidden.put(self[0], startsHidden);
		return self[0];
	}

	@Test
	public void hidesEverythingButTheGameViewAndPutsItBack()
	{
		Map<Widget, Boolean> hidden = new HashMap<>();
		Widget overlay = widget(hidden, 0, false), game = widget(hidden, 1337, false, overlay);
		Widget chat = widget(hidden, 0, false), closed = widget(hidden, 0, true);
		Widget frame = widget(hidden, 0, false, chat, game, closed), minimap = widget(hidden, 0, false);
		Widget[] roots = {minimap, frame};
		InterfaceHider hider = new InterfaceHider();
		hider.hide(roots);
		chat.setHidden(false); // the game shows it again
		hider.hide(roots);
		for (Widget w : new Widget[]{overlay, chat, minimap, closed})
		{
			assertTrue(hidden.get(w));
		}
		assertFalse(hidden.get(game) || hidden.get(frame));
		hider.restore();
		assertTrue(hidden.get(closed));
		assertFalse(hidden.get(overlay) || hidden.get(chat) || hidden.get(minimap));
		// Without a game view nothing is touched
		hider.hide(new Widget[]{minimap});
		assertFalse(hidden.get(minimap));
	}
}
