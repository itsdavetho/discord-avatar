package com.discordavatar;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Small software rasteriser: orthographic view, z-buffer, 2x supersampling. */
class ModelRenderer
{
	private static final int SS = 2;
	private static final double SAME_SURFACE = 0.1; // model units
	private static final double BIAS = 0.1; // how far one step of face bias moves a face forward

	/**
	 * Renders frames.get(i) turned by degrees[i]. headSize 0 = full body, otherwise
	 * the height of the head shot in model units.
	 */
	static List<BufferedImage> render(List<Frame> frames, double[] degrees, int size, int headSize)
	{
		double minX = 1e9, maxX = -1e9, minY = 1e9, maxY = -1e9;
		for (int n = 0; n < frames.size(); n++)
		{
			Frame f = frames.get(n);
			double cos = Math.cos(Math.toRadians(degrees[n])), sin = Math.sin(Math.toRadians(degrees[n]));
			for (int i = 0; i < f.x.length; i++)
			{
				double rx = f.x[i] * cos + f.z[i] * sin;
				minX = Math.min(minX, rx);
				maxX = Math.max(maxX, rx);
				minY = Math.min(minY, f.y[i]);
				maxY = Math.max(maxY, f.y[i]);
			}
		}
		// One shared camera for all frames, so the picture doesn't jitter. Y points down.
		double cx = (minX + maxX) / 2, cy = (minY + maxY) / 2;
		double span = Math.max(maxX - minX, maxY - minY);
		double top = 0;
		if (headSize > 0)
		{
			// Top of the head: highest point near the centre line, which skips held weapons
			Frame f = frames.get(0);
			top = 1e9;
			for (int i = 0; i < f.x.length; i++)
			{
				if (Math.abs(f.x[i]) < 20 && Math.abs(f.z[i]) < 25)
				{
					top = Math.min(top, f.y[i]);
				}
			}
			span = headSize;
			cx = 0;
			cy = top + span * 0.45;
		}
		double scale = size * SS * 0.92 / span;

		List<BufferedImage> out = new ArrayList<>();
		for (int n = 0; n < frames.size(); n++)
		{
			double cos = Math.cos(Math.toRadians(degrees[n])), sin = Math.sin(Math.toRadians(degrees[n]));
			out.add(draw(frames.get(n), size, cos, sin, cx, cy, scale, headSize > 0 ? top : null));
		}
		return out;
	}

	private static BufferedImage draw(Frame f, int size, double cos, double sin, double cx, double cy, double scale, Double headTop)
	{
		int w = size * SS;
		int[] pix = new int[w * w];
		double[] depth = new double[w * w];
		Arrays.fill(depth, Double.MAX_VALUE);
		int[] top = new int[w * w]; // priority of the face drawn at each pixel

		int n = f.x.length;
		double[] sx = new double[n], sy = new double[n], sz = new double[n];
		for (int i = 0; i < n; i++)
		{
			sx[i] = (f.x[i] * cos + f.z[i] * sin - cx) * scale + w / 2.0;
			sy[i] = (f.y[i] - cy) * scale + w / 2.0;
			sz[i] = f.z[i] * cos - f.x[i] * sin;
		}

		for (int face = 0; face < f.a.length; face++)
		{
			int c3 = f.color3[face];
			if (c3 == -2 || (f.alpha != null && (f.alpha[face] & 255) >= 254))
			{
				continue; // hidden face
			}
			int i = f.a[face], j = f.b[face], k = f.c[face];
			if (headTop != null && !(nearHead(f, i, headTop) && nearHead(f, j, headTop) && nearHead(f, k, headTop)))
			{
				continue;
			}
			double area = (sx[j] - sx[i]) * (sy[k] - sy[i]) - (sx[k] - sx[i]) * (sy[j] - sy[i]);
			if (Math.abs(area) < 1e-6)
			{
				continue;
			}
			boolean textured = f.texture != null && f.texture[face] != -1;
			int rgb1 = shade(f, face, f.color1[face], textured);
			int rgb2 = c3 == -1 ? rgb1 : shade(f, face, f.color2[face], textured);
			int rgb3 = c3 == -1 ? rgb1 : shade(f, face, c3, textured);

			int priority = f.priority == null ? 0 : f.priority[face];
			double forward = f.bias == null ? 0 : (f.bias[face] & 255) * BIAS;

			int x0 = (int) Math.max(0, Math.floor(Math.min(sx[i], Math.min(sx[j], sx[k]))));
			int x1 = (int) Math.min(w - 1, Math.ceil(Math.max(sx[i], Math.max(sx[j], sx[k]))));
			int y0 = (int) Math.max(0, Math.floor(Math.min(sy[i], Math.min(sy[j], sy[k]))));
			int y1 = (int) Math.min(w - 1, Math.ceil(Math.max(sy[i], Math.max(sy[j], sy[k]))));
			for (int y = y0; y <= y1; y++)
			{
				for (int x = x0; x <= x1; x++)
				{
					double px = x + 0.5, py = y + 0.5;
					double u = ((sx[j] - px) * (sy[k] - py) - (sx[k] - px) * (sy[j] - py)) / area;
					double v = ((sx[k] - px) * (sy[i] - py) - (sx[i] - px) * (sy[k] - py)) / area;
					double t = 1 - u - v;
					if (u < -1e-9 || v < -1e-9 || t < -1e-9)
					{
						continue;
					}
					double d = u * sz[i] + v * sz[j] + t * sz[k] - forward;
					int p = y * w + x;
					// Details like visor slits lie exactly on another face. Without a fixed rule they come out speckled.
					boolean same = Math.abs(d - depth[p]) < SAME_SURFACE;
					if (same ? priority >= top[p] : d < depth[p])
					{
						depth[p] = d;
						top[p] = priority;
						pix[p] = 0xff000000 | mix(rgb1, rgb2, rgb3, u, v, t);
					}
				}
			}
		}
		return downsample(pix, size);
	}

	// Leaves out weapons, shields and most of the body from head shots
	private static boolean nearHead(Frame f, int i, double top)
	{
		return Math.abs(f.x[i]) < 40 && Math.abs(f.z[i]) < 45 && f.y[i] < top + 85;
	}

	private static int mix(int a, int b, int c, double u, double v, double t)
	{
		int result = 0;
		for (int shift = 0; shift <= 16; shift += 8)
		{
			double val = u * (a >> shift & 255) + v * (b >> shift & 255) + t * (c >> shift & 255);
			result |= Math.max(0, Math.min(255, (int) val)) << shift;
		}
		return result;
	}

	private static int shade(Frame f, int face, int color, boolean textured)
	{
		if (!textured)
		{
			return hslToRgb(color & 0xffff);
		}
		// Textured faces (fire cape etc.) get a flat average colour, lit by the face's lightness
		double light = Math.min(1.5, (color & 127) / 80.0);
		int base = f.textureRgb[face], result = 0;
		for (int shift = 0; shift <= 16; shift += 8)
		{
			result |= Math.min(255, (int) ((base >> shift & 255) * light)) << shift;
		}
		return result;
	}

	static int hslToRgb(int hsl)
	{
		double h = (hsl >> 10 & 63) / 64.0 + 0.0078125;
		double s = (hsl >> 7 & 7) / 8.0 + 0.0625;
		double l = (hsl & 127) / 128.0;
		double q = l < 0.5 ? l * (1 + s) : l + s - l * s;
		double p = 2 * l - q;
		return channel(p, q, h + 1.0 / 3) << 16 | channel(p, q, h) << 8 | channel(p, q, h - 1.0 / 3);
	}

	private static int channel(double p, double q, double t)
	{
		t = (t + 1) % 1;
		double v = t < 1.0 / 6 ? p + (q - p) * 6 * t
			: t < 0.5 ? q
			: t < 2.0 / 3 ? p + (q - p) * (2.0 / 3 - t) * 6
			: p;
		return Math.min(255, (int) (Math.pow(v, 0.8) * 256)); // 0.8 = brightness
	}

	private static BufferedImage downsample(int[] pix, int size)
	{
		BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < size; y++)
		{
			for (int x = 0; x < size; x++)
			{
				int r = 0, g = 0, b = 0, count = 0;
				for (int dy = 0; dy < SS; dy++)
				{
					for (int dx = 0; dx < SS; dx++)
					{
						int c = pix[(y * SS + dy) * size * SS + x * SS + dx];
						if (c != 0)
						{
							r += c >> 16 & 255;
							g += c >> 8 & 255;
							b += c & 255;
							count++;
						}
					}
				}
				if (count >= SS) // GIF transparency is on/off only
				{
					img.setRGB(x, y, 0xff000000 | (r / count) << 16 | (g / count) << 8 | (b / count));
				}
			}
		}
		return img;
	}
}
