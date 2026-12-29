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
		assertEquals("1024x668", frame.getWidth() + "x" + frame.getHeight());
		for (int[] p : new int[][]{{0, 0}, {1023, 0}, {0, 667}, {1023, 667}, {480, 300}})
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
	public void replacesOneBrokenPictureButKeepsRealChanges()
	{
		BufferedImage good = canvas(96, 60, new Rectangle(0, 0, 96, 60)), bad = canvas(96, 60, new Rectangle());
		for (int at = 0; at < 5; at++)
		{
			List<BufferedImage> frames = new ArrayList<>(java.util.Collections.nCopies(5, good));
			frames.set(at, bad);
			assertFalse("broken " + at, Background.repair(frames).contains(bad));
		}
		List<BufferedImage> change = Arrays.asList(good, good, bad, bad, bad);
		assertEquals(change, Background.repair(change));
	}

	@Test
	public void cropBoxKeepsItsShapeAndStaysInside()
	{
		CropBox crop = new CropBox(1280, 720);
		assertEquals(new Rectangle(0, 93, 1280, 533), crop.box());
		crop.move(-500, -300);
		assertEquals(new Rectangle(0, 0, 1280, 533), crop.box());
		crop.move(0, 10);
		assertEquals(10, crop.box().y);
		crop.size(50);
		crop.move(9999, 9999);
		Rectangle b = crop.box();
		assertEquals(new Rectangle(640, 453, 640, 266), b);
		crop.size(5);
		assertEquals(CropBox.SMALLEST, crop.size());
		assertTrue(new Rectangle(0, 0, 1280, 720).contains(crop.box()));
		assertTrue(new Rectangle(0, 0, 300, 900).contains(new CropBox(300, 900).box()));
	}

	@Test
	public void everyoneFitsInThePhoto()
	{
		for (int people = 1; people <= PhotoLayout.MOST; people++)
		{
			List<Rectangle> spots = PhotoLayout.spots(people);
			assertEquals(people, spots.size());
			for (Rectangle a : spots)
			{
				assertTrue(new Rectangle(0, 0, Background.WIDTH, Background.HEIGHT - PhotoLayout.NAMES - PhotoLayout.BORDER).contains(a));
				for (Rectangle b : spots)
				{
					assertTrue(a == b || !a.intersects(b));
				}
			}
		}
	}

	@Test
	public void placesMatchTheBot()
	{
		// The same numbers are in HotSpot67's test_clan_photo.py: middle, feet, height
		int[][] expected = {{2, 0, 365, 346, 230}, {2, 1, 595, 346, 230}, {9, 0, 308, 182, 130}, {9, 8, 710, 346, 130}, {32, 0, 104, 130, 74}};
		for (int[] e : expected)
		{
			Rectangle r = PhotoLayout.spots(e[0]).get(e[1]);
			assertEquals(e[2], r.getCenterX(), 1);
			assertEquals(e[3], (int) r.getMaxY());
			assertEquals(e[4], r.height);
		}
	}

	@Test
	public void townsfolkAreCutToSizeAndReplaceTheFigures()
	{
		Frame f = new Frame();
		f.x = new float[]{-20, 20, 0};
		f.y = new float[]{0, 0, -190};
		f.z = new float[]{0, 0, 0};
		f.a = new int[]{0};
		f.b = new int[]{1};
		f.c = new int[]{2};
		f.color1 = f.color2 = f.color3 = new int[]{960 << 6 | 60};
		List<BufferedImage> people = Townsfolk.draw(Arrays.asList(f));
		assertEquals(1, people.size());
		assertTrue(people.get(0).getHeight() > 200 && people.get(0).getWidth() < 80);
		BufferedImage empty = canvas(960, 400, new Rectangle());
		BackgroundPreview preview = new BackgroundPreview(Arrays.asList(empty), people);
		preview.setSize(960, 400);
		preview.cropping = false;
		preview.people = 2;
		BufferedImage shown = new BufferedImage(960, 400, BufferedImage.TYPE_INT_RGB);
		preview.paint(shown.getGraphics());
		assertTrue(shown.getRGB(365, 300) != Color.RED.getRGB());
		assertEquals(Color.RED.getRGB(), shown.getRGB(480, 300));
		assertTrue(Townsfolk.load((net.runelite.api.Client) Proxy.newProxyInstance(net.runelite.api.Client.class.getClassLoader(),
			new Class<?>[]{net.runelite.api.Client.class}, (p, m, args) -> null), m -> f).isEmpty());
	}

	@Test
	public void previewShowsTheBoxAndTheFinishedPhoto() throws Exception
	{
		BufferedImage view = canvas(1280, 720, new Rectangle(64, 0, 1152, 720));
		File sample = new File(System.getProperty("preview.background", ""));
		if (sample.isFile())
		{
			view = ImageIO.read(sample);
		}
		BackgroundPreview preview = new BackgroundPreview(Arrays.asList(view), new ArrayList<>());
		preview.setSize(preview.getPreferredSize());
		for (boolean cropping : new boolean[]{true, false})
		{
			preview.cropping = cropping;
			preview.crop().size(cropping ? 70 : 100);
			BufferedImage shown = new BufferedImage(preview.getWidth(), preview.getHeight(), BufferedImage.TYPE_INT_RGB);
			preview.people = 0;
			preview.paint(shown.getGraphics());
			int before = shown.getRGB(shown.getWidth() / 2 - 40, shown.getHeight() * 3 / 4);
			preview.people = cropping ? 8 : 16;
			preview.paint(shown.getGraphics());
			assertTrue(before != 0);
			if (sample.isFile())
			{
				ImageIO.write(shown, "png", new File(sample.getParentFile(), "preview-" + cropping + ".png"));
			}
		}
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
		BufferedImage frame = Background.cut(canvas(960, 600, new Rectangle(0, 0, 960, 600)), new Rectangle(0, 0, 960, 600));
		Background.save(Arrays.asList(frame, frame), out);
		assertEquals(2, out.list().length);
		assertEquals(Background.SAVED_HEIGHT, ImageIO.read(new File(out, "01.jpg")).getHeight());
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
