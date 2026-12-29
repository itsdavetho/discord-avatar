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

	static final int WIDTH = 960, HEIGHT = 600;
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
			frames.add(crop(picture, new Rectangle((int) Math.round(view.x * sx), (int) Math.round(view.y * sy),
				(int) Math.round(view.width * sx), (int) Math.round(view.height * sy))));
		}
	}

	synchronized List<BufferedImage> frames()
	{
		return new ArrayList<>(frames);
	}

	/** The largest middle part with the right shape, scaled to WIDTH x HEIGHT. */
	static BufferedImage crop(Image picture, Rectangle view)
	{
		Rectangle v = view.intersection(new Rectangle(0, 0, picture.getWidth(null), picture.getHeight(null)));
		int w = Math.min(v.width, v.height * WIDTH / HEIGHT), h = Math.min(v.height, v.width * HEIGHT / WIDTH);
		int x = v.x + (v.width - w) / 2, y = v.y + (v.height - h) / 2;
		BufferedImage out = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_3BYTE_BGR);
		Graphics2D g = out.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.drawImage(picture, 0, 0, WIDTH, HEIGHT, x, y, x + w, y + h, null);
		g.dispose();
		return out;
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
