package com.discordavatar;

import static org.junit.Assert.assertEquals;

import java.awt.image.BufferedImage;
import java.util.List;
import org.junit.Test;

public class ModelRendererTest
{
	private static final int PLATE = 100, SLIT = 6; // light and dark grey

	/** A light plate with a dark slit lying exactly on its surface, split into different triangles. */
	private static Frame visor(boolean slitFirst)
	{
		Frame f = new Frame();
		f.x = new float[]{-50, 50, 50, -50, -9, 11, 11, -9};
		f.y = new float[]{-50, -50, 50, 50, -31, -31, 37, 37};
		f.z = new float[8];
		for (int i = 0; i < 8; i++)
		{
			f.z[i] = 0.37f * f.x[i] + 0.21f * f.y[i];
		}
		f.a = slitFirst ? new int[]{4, 4, 0, 0} : new int[]{0, 0, 4, 4};
		f.b = slitFirst ? new int[]{5, 6, 1, 2} : new int[]{1, 2, 5, 6};
		f.c = slitFirst ? new int[]{6, 7, 2, 3} : new int[]{2, 3, 6, 7};
		f.color1 = slitFirst ? new int[]{SLIT, SLIT, PLATE, PLATE} : new int[]{PLATE, PLATE, SLIT, SLIT};
		f.color2 = f.color1;
		f.color3 = new int[]{-1, -1, -1, -1};
		return f;
	}

	private static void assertSolidSlit(Frame f)
	{
		for (double angle : new double[]{0, 7, 15, 33})
		{
			BufferedImage img = ModelRenderer.render(List.of(f), new double[]{angle}, 256, 0).get(0);
			int dark = ModelRenderer.hslToRgb(SLIT) & 0xffffff;
			for (int y = 80; y < 170; y++)
			{
				for (int x = 122; x < 136; x++)
				{
					// Blending may round a channel down by one
					assertEquals(angle + " at " + x + "," + y, dark & 255, img.getRGB(x, y) & 255, 2);
				}
			}
		}
	}

	@Test
	public void laterFaceWinsOnTheSameSurface()
	{
		assertSolidSlit(visor(false));
	}

	@Test
	public void higherPriorityWins()
	{
		Frame f = visor(true);
		f.priority = new byte[]{5, 5, 2, 2};
		assertSolidSlit(f);
	}

	@Test
	public void higherBiasWins()
	{
		Frame f = visor(true);
		f.bias = new byte[]{3, 3, 0, 0};
		assertSolidSlit(f);
	}
}
