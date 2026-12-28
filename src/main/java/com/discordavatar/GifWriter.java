package com.discordavatar;

import java.awt.image.BufferedImage;
import java.awt.image.IndexColorModel;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageOutputStream;

/** Looping, transparent GIF with one shared 255 colour palette. */
class GifWriter
{
	static void write(List<BufferedImage> images, List<Integer> delaysMs, File file) throws IOException
	{
		Map<Integer, Integer> counts = new HashMap<>();
		for (BufferedImage img : images)
		{
			for (int argb : img.getRGB(0, 0, img.getWidth(), img.getHeight(), null, 0, img.getWidth()))
			{
				if (argb >>> 24 != 0)
				{
					counts.merge(argb & 0xffffff, 1, Integer::sum);
				}
			}
		}
		int[] common = choosePalette(counts, 255);
		byte[] r = new byte[256], g = new byte[256], b = new byte[256];
		for (int i = 0; i < common.length; i++)
		{
			r[i + 1] = (byte) (common[i] >> 16);
			g[i + 1] = (byte) (common[i] >> 8);
			b[i + 1] = (byte) common[i];
		}
		IndexColorModel palette = new IndexColorModel(8, 256, r, g, b, 0); // index 0 = transparent
		Map<Integer, Integer> nearest = new HashMap<>();

		ImageWriter writer = ImageIO.getImageWritersByFormatName("gif").next();
		file.delete();
		try (ImageOutputStream out = ImageIO.createImageOutputStream(file))
		{
			writer.setOutput(out);
			writer.prepareWriteSequence(null);
			for (int n = 0; n < images.size(); n++)
			{
				BufferedImage src = images.get(n);
				BufferedImage dst = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_BYTE_INDEXED, palette);
				for (int y = 0; y < src.getHeight(); y++)
				{
					for (int x = 0; x < src.getWidth(); x++)
					{
						int argb = src.getRGB(x, y);
						int index = argb >>> 24 == 0 ? 0
							: nearest.computeIfAbsent(argb & 0xffffff, c -> closest(common, c) + 1);
						dst.getRaster().setSample(x, y, 0, index);
					}
				}
				IIOMetadata meta = writer.getDefaultImageMetadata(new ImageTypeSpecifier(dst), null);
				String format = meta.getNativeMetadataFormatName();
				IIOMetadataNode root = (IIOMetadataNode) meta.getAsTree(format);

				IIOMetadataNode control = child(root, "GraphicControlExtension");
				control.setAttribute("disposalMethod", "restoreToBackgroundColor");
				control.setAttribute("userInputFlag", "FALSE");
				control.setAttribute("transparentColorFlag", "TRUE");
				control.setAttribute("transparentColorIndex", "0");
				control.setAttribute("delayTime", String.valueOf(Math.max(2, Math.round(delaysMs.get(n) / 10f))));

				if (n == 0)
				{
					IIOMetadataNode loop = new IIOMetadataNode("ApplicationExtension");
					loop.setAttribute("applicationID", "NETSCAPE");
					loop.setAttribute("authenticationCode", "2.0");
					loop.setUserObject(new byte[]{1, 0, 0}); // loop forever
					child(root, "ApplicationExtensions").appendChild(loop);
				}
				meta.setFromTree(format, root);
				writer.writeToSequence(new IIOImage(dst, null, meta), null);
			}
			writer.endWriteSequence();
		}
		finally
		{
			writer.dispose();
		}
	}

	/**
	 * Splits the colours into groups, always dividing the group with the largest error, and averages each
	 * group. Small bright items keep their colour instead of losing out to many similar dark shades.
	 */
	private static int[] choosePalette(Map<Integer, Integer> counts, int size)
	{
		if (counts.isEmpty())
		{
			return new int[0];
		}
		List<Group> groups = new ArrayList<>();
		groups.add(new Group(new ArrayList<>(counts.entrySet())));
		while (groups.size() < size)
		{
			Group worst = Collections.max(groups, Comparator.comparingDouble(g -> g.error));
			if (worst.error < 1e-6)
			{
				break; // every colour already has its own slot
			}
			List<Map.Entry<Integer, Integer>> low = new ArrayList<>(), high = new ArrayList<>();
			for (Map.Entry<Integer, Integer> e : worst.colours)
			{
				((e.getKey() >> worst.shift & 255) <= worst.mean[worst.shift / 8] ? low : high).add(e);
			}
			groups.remove(worst);
			groups.add(new Group(low));
			groups.add(new Group(high));
		}
		return groups.stream().mapToInt(Group::average).toArray();
	}

	private static class Group
	{
		final List<Map.Entry<Integer, Integer>> colours;
		final double[] mean = new double[3]; // blue, green, red
		double error; // squared error of the most varied channel
		int shift;

		Group(List<Map.Entry<Integer, Integer>> colours)
		{
			this.colours = colours;
			for (int channel = 0; channel < 3; channel++)
			{
				double total = 0, sum = 0, squares = 0;
				for (Map.Entry<Integer, Integer> e : colours)
				{
					double value = e.getKey() >> channel * 8 & 255, weight = e.getValue();
					total += weight;
					sum += value * weight;
					squares += value * value * weight;
				}
				if (total == 0)
				{
					return;
				}
				mean[channel] = sum / total;
				boolean varied = false;
				int first = colours.get(0).getKey() >> channel * 8 & 255;
				for (Map.Entry<Integer, Integer> e : colours)
				{
					varied |= (e.getKey() >> channel * 8 & 255) != first;
				}
				double spread = varied ? Math.max(1e-5, squares - sum * sum / total) : 0;
				if (spread > error)
				{
					error = spread;
					shift = channel * 8;
				}
			}
		}

		int average()
		{
			return (int) Math.round(mean[2]) << 16 | (int) Math.round(mean[1]) << 8 | (int) Math.round(mean[0]);
		}
	}

	private static int closest(int[] palette, int c)
	{
		int best = 0, bestDistance = Integer.MAX_VALUE;
		for (int i = 0; i < palette.length; i++)
		{
			int dr = (palette[i] >> 16 & 255) - (c >> 16 & 255);
			int dg = (palette[i] >> 8 & 255) - (c >> 8 & 255);
			int db = (palette[i] & 255) - (c & 255);
			int distance = dr * dr + dg * dg + db * db;
			if (distance < bestDistance)
			{
				best = i;
				bestDistance = distance;
			}
		}
		return best;
	}

	private static IIOMetadataNode child(IIOMetadataNode root, String name)
	{
		for (int i = 0; i < root.getLength(); i++)
		{
			if (root.item(i).getNodeName().equals(name))
			{
				return (IIOMetadataNode) root.item(i);
			}
		}
		IIOMetadataNode node = new IIOMetadataNode(name);
		root.appendChild(node);
		return node;
	}
}
