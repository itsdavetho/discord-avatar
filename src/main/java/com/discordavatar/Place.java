package com.discordavatar;

import java.awt.geom.Point2D;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** Where one person stands in the clan photo, in Background.WIDTH x HEIGHT units. The bot has the same limits. */
class Place
{
	static final double SMALLEST = 30, LARGEST = 390;

	double x, feet, size, turn; // turn is in degrees, clockwise, around the middle of the body
	int look = -1; // which dummy, so it stays the same person when the rank changes

	Place(double x, double feet, double size)
	{
		this.x = x;
		this.feet = feet;
		this.size = size;
	}

	double middle()
	{
		return feet - size / 2;
	}

	void move(double x, double feet)
	{
		this.x = Math.max(0, Math.min(Background.WIDTH, x));
		this.feet = Math.max(40, Math.min(480, feet));
	}

	/** The feet stay where they are. */
	void size(double size)
	{
		this.size = Math.max(SMALLEST, Math.min(LARGEST, size));
	}

	/** Snaps upright when close to it. */
	void turn(double degrees)
	{
		double d = ((degrees + 180) % 360 + 360) % 360 - 180;
		turn = Math.abs(d) < 4 ? 0 : d;
	}

	/** A point in the photo as seen by this person: 0, 0 is the middle of the body and y goes down to the feet. */
	Point2D from(double px, double py)
	{
		double r = Math.toRadians(-turn), dx = px - x, dy = py - middle();
		return new Point2D.Double(dx * Math.cos(r) - dy * Math.sin(r), dx * Math.sin(r) + dy * Math.cos(r));
	}

	static String json(List<Place> places)
	{
		return places.stream()
			.map(p -> String.format(Locale.ROOT, "[%.1f, %.1f, %.1f, %.1f]", p.x, p.feet, p.size, p.turn))
			.collect(Collectors.joining(", ", "{\"people\": [", "]}"));
	}
}
