package com.discordavatar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.Test;

public class GifWriterTest
{
	private static BufferedImage roundTrip(BufferedImage img) throws Exception
	{
		File file = File.createTempFile("avatar", ".gif");
		try
		{
			GifWriter.write(List.of(img, img), List.of(100, 100), file);
			return ImageIO.read(file);
		}
		finally
		{
			file.delete();
		}
	}

	private static int difference(int a, int b)
	{
		int worst = 0;
		for (int shift = 0; shift <= 16; shift += 8)
		{
			worst = Math.max(worst, Math.abs((a >> shift & 255) - (b >> shift & 255)));
		}
		return worst;
	}

	@Test
	public void smallBrightItemsKeepTheirColour() throws Exception
	{
		// Thousands of common dark shades, plus a few white and yellow pixels
		BufferedImage img = new BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < 250; y++)
		{
			for (int x = 0; x < 256; x++)
			{
				img.setRGB(x, y, 0xff000000 | (20 + x / 4) << 16 | (20 + y / 8) << 8 | 20 + (x + y) / 16);
			}
		}
		for (int x = 0; x < 12; x++)
		{
			img.setRGB(x, 252, 0xffffffff - x);
			img.setRGB(x, 254, 0xffe0a010 + x);
		}
		BufferedImage gif = roundTrip(img);
		assertEquals("empty areas stay transparent", 0, gif.getRGB(200, 252) >>> 24);
		for (int y = 0; y < 256; y++)
		{
			for (int x = 0; x < 256; x++)
			{
				if (img.getRGB(x, y) >>> 24 != 0)
				{
					assertTrue(x + "," + y, difference(img.getRGB(x, y), gif.getRGB(x, y)) <= 20);
				}
			}
		}
	}

	@Test
	public void fewColoursAreExact() throws Exception
	{
		BufferedImage img = new BufferedImage(20, 20, BufferedImage.TYPE_INT_ARGB);
		for (int x = 0; x < 20; x++)
		{
			img.setRGB(x, 5, 0xff000000 | x * 0x0b0703);
		}
		BufferedImage gif = roundTrip(img);
		for (int x = 0; x < 20; x++)
		{
			assertEquals(img.getRGB(x, 5), gif.getRGB(x, 5));
		}
	}
}
