package com.discordavatar;

import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;

/** Collects about three seconds of the game view. Fed once per client tick (20 ms). */
class Background
{
	enum State
	{
		RUNNING, DONE, CAMERA_MOVED, TIMED_OUT
	}

	static final int WIDTH = 960, HEIGHT = 400; // of the clan photo, in PhotoLayout's units
	static final int SAVED_WIDTH = 1440, SAVED_HEIGHT = 600;
	private static final int LARGEST = 1600;
	private static final double GLITCH = 8;
	static final int FRAMES = 30, FRAME_MS = 100;
	private static final int SETTLE_TICKS = 15; // time for the interface and players to disappear
	private static final int TICKS_PER_FRAME = FRAME_MS / 20;
	private static final int LIMIT_TICKS = 500;

	private final List<BufferedImage> frames = new ArrayList<>();
	private int ticks, asked;
	private int[] camera;

	/** Calls ask when it is time for another picture. The camera has to stay where it was. */
	synchronized State tick(int[] cameraNow, Runnable ask)
	{
		if (camera == null)
		{
			camera = cameraNow.clone();
		}
		if (!java.util.Arrays.equals(camera, cameraNow))
		{
			return State.CAMERA_MOVED;
		}
		if (frames.size() >= FRAMES)
		{
			return State.DONE;
		}
		if (++ticks > LIMIT_TICKS)
		{
			return State.TIMED_OUT;
		}
		// Never ask ahead of the pictures received, so a slow computer gets the same number of frames.
		if (ticks > SETTLE_TICKS && ticks % TICKS_PER_FRAME == 0 && asked == frames.size())
		{
			asked++;
			ask.run();
		}
		return State.RUNNING;
	}

	/** view is the game view inside a canvas of the given size. The picture can be larger on scaled screens. */
	synchronized void add(Image picture, Rectangle view, int canvasWidth, int canvasHeight)
	{
		if (frames.size() < FRAMES)
		{
			double sx = picture.getWidth(null) / (double) canvasWidth, sy = picture.getHeight(null) / (double) canvasHeight;
			frames.add(whole(picture, new Rectangle((int) Math.round(view.x * sx), (int) Math.round(view.y * sy),
				(int) Math.round(view.width * sx), (int) Math.round(view.height * sy))));
		}
	}

	synchronized List<BufferedImage> frames()
	{
		return new ArrayList<>(frames);
	}

	/** The whole game view, made smaller when it is very large so 30 of them fit in memory. */
	private static BufferedImage whole(Image picture, Rectangle view)
	{
		Rectangle v = view.intersection(new Rectangle(0, 0, picture.getWidth(null), picture.getHeight(null)));
		double scale = Math.min(1, LARGEST / (double) Math.max(v.width, v.height));
		return draw(picture, v, (int) Math.round(v.width * scale), (int) Math.round(v.height * scale));
	}

	/** One part of a captured picture at the size of the clan photo. */
	static BufferedImage cut(BufferedImage picture, Rectangle box)
	{
		return draw(picture, box, SAVED_WIDTH, SAVED_HEIGHT);
	}

	private static BufferedImage draw(Image picture, Rectangle from, int width, int height)
	{
		BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_3BYTE_BGR);
		Graphics2D g = out.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
		g.drawImage(picture, 0, 0, width, height, from.x, from.y, from.x + from.width, from.y + from.height, null);
		g.dispose();
		return out;
	}

	/** Replaces a single picture that looks nothing like the ones around it, such as a half-drawn one. */
	static List<BufferedImage> repair(List<BufferedImage> frames)
	{
		List<BufferedImage> out = new ArrayList<>(frames);
		int last = frames.size() - 1;
		for (int n = 0; n <= last && last >= 2; n++)
		{
			// At either end, compare with the two pictures next to it
			BufferedImage a = frames.get(n == 0 ? 1 : n - 1), b = frames.get(n == 0 ? 2 : n == last ? n - 2 : n + 1);
			double usual = difference(a, b), odd = Math.min(difference(frames.get(n), a), difference(frames.get(n), b));
			if (odd > GLITCH && odd > 4 * usual)
			{
				out.set(n, a);
			}
		}
		return out;
	}

	// Average difference per colour, 0 to 255, over a grid of points
	private static double difference(BufferedImage a, BufferedImage b)
	{
		long sum = 0;
		int points = 0;
		for (int y = 4; y < a.getHeight(); y += 8)
		{
			for (int x = 4; x < a.getWidth(); x += 8)
			{
				int p = a.getRGB(x, y), q = b.getRGB(x, y);
				sum += Math.abs((p >> 16 & 255) - (q >> 16 & 255)) + Math.abs((p >> 8 & 255) - (q >> 8 & 255)) + Math.abs((p & 255) - (q & 255));
				points++;
			}
		}
		return points == 0 ? 0 : sum / 3.0 / points;
	}

	/** Which picture to show at a step: forwards, then backwards, so the end meets the start. */
	static int pingPong(int step, int count)
	{
		if (count < 2)
		{
			return 0;
		}
		int at = step % (2 * count - 2);
		return at < count ? at : 2 * count - 2 - at;
	}

	static void save(List<BufferedImage> frames, File folder) throws IOException
	{
		if (!folder.isDirectory() && !folder.mkdirs())
		{
			throw new IOException("Cannot create " + folder);
		}
		ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
		try
		{
			ImageWriteParam quality = writer.getDefaultWriteParam();
			quality.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
			quality.setCompressionQuality(0.92f);
			for (int n = 0; n < frames.size(); n++)
			{
				File file = new File(folder, String.format("%02d.jpg", n));
				java.nio.file.Files.deleteIfExists(file.toPath());
				try (ImageOutputStream out = ImageIO.createImageOutputStream(file))
				{
					writer.setOutput(out);
					writer.write(null, new IIOImage(frames.get(n), null, null), quality);
				}
			}
		}
		finally
		{
			writer.dispose();
		}
	}
}
