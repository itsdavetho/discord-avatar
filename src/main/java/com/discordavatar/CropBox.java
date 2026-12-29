package com.discordavatar;

import java.awt.Rectangle;

/** A box with the clan photo's shape inside a captured picture. It can move and change size but never leave the picture. */
class CropBox
{
	static final int SMALLEST = 40; // percent of the largest box that fits

	private final int width, height;
	private double x, y; // middle of the box
	private int percent = 100;

	CropBox(int width, int height)
	{
		this.width = width;
		this.height = height;
		x = width / 2.0;
		y = height / 2.0;
	}

	Rectangle box()
	{
		double largest = Math.min(width, height * (double) Background.WIDTH / Background.HEIGHT);
		double w = largest * percent / 100, h = w * Background.HEIGHT / Background.WIDTH;
		x = Math.max(w / 2, Math.min(width - w / 2, x));
		y = Math.max(h / 2, Math.min(height - h / 2, y));
		return new Rectangle((int) Math.round(x - w / 2), (int) Math.round(y - h / 2), (int) Math.floor(w), (int) Math.floor(h));
	}

	void move(double dx, double dy)
	{
		x += dx;
		y += dy;
		box(); // back inside straight away, so dragging the other way responds at once
	}

	void size(int percent)
	{
		this.percent = Math.max(SMALLEST, Math.min(100, percent));
		box();
	}

	int size()
	{
		return percent;
	}
}
