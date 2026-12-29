package com.discordavatar;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

/** Where people stand in a clan photo with a background. HotSpot67 has to use the same numbers. */
class PhotoLayout
{
	static final int MOST = 32;
	static final int NAMES = 34, BOTTOM = 20, SIDE = 20, BORDER = 12;
	// Most people in a row and their height, by number of rows
	private static final int[] ROW = {0, 8, 8, 11}, TALL = {0, 230, 130, 74};

	/** One rectangle per person in a Background.WIDTH x HEIGHT picture, back row first. Names go below each one. */
	static List<Rectangle> spots(int people)
	{
		int rows = people <= ROW[1] ? 1 : people <= 2 * ROW[2] ? 2 : 3;
		List<Rectangle> spots = new ArrayList<>();
		for (int row = rows - 1; row >= 0; row--) // 0 is the front row
		{
			int count = people / rows + (row < people % rows ? 1 : 0);
			int tall = TALL[rows];
			int feet = Background.HEIGHT - BOTTOM - NAMES - row * (tall + NAMES);
			double slot = (Background.WIDTH - 2 * SIDE) / (double) (rows == 1 ? Math.max(count, 4) : ROW[rows]);
			double left = (Background.WIDTH - slot * count) / 2;
			int wide = tall * 2 / 5;
			for (int n = 0; n < count; n++)
			{
				spots.add(new Rectangle((int) Math.round(left + slot * (n + 0.5) - wide / 2.0), feet - tall, wide, tall));
			}
		}
		return spots;
	}

	/** The same places, highest rank first: in the front row from the middle outwards, then the row behind it. */
	static List<Place> automatic(int people)
	{
		List<Rectangle> spots = spots(people);
		int rows = people <= ROW[1] ? 1 : people <= 2 * ROW[2] ? 2 : 3;
		List<Place> places = new ArrayList<>();
		int end = spots.size();
		for (int row = 0; row < rows; row++)
		{
			int count = people / rows + (row < people % rows ? 1 : 0), start = end - count;
			for (int n = 0; n < count; n++)
			{
				// Of 5 people, from the left: 3 1 0 2 4
				Rectangle r = spots.get(start + (n % 2 == 0 ? count / 2 + n / 2 : count / 2 - 1 - n / 2));
				places.add(new Place(r.getCenterX(), r.getMaxY(), r.height));
			}
			end = start;
		}
		return places;
	}

	/** Keeps the chosen places. Extra people take the automatic places furthest from everyone, as in the bot. */
	static List<Place> complete(List<Place> chosen, int people)
	{
		List<Place> places = new ArrayList<>(chosen.subList(0, Math.min(people, chosen.size())));
		if (places.isEmpty())
		{
			return automatic(people);
		}
		List<Place> free = automatic(people);
		while (places.size() < people)
		{
			Place best = null;
			double furthest = -1;
			for (Place f : free)
			{
				double nearest = places.stream().mapToDouble(p -> Math.hypot(p.x - f.x, p.feet - f.feet)).min().orElse(0);
				if (nearest > furthest)
				{
					best = f;
					furthest = nearest;
				}
			}
			free.remove(best);
			places.add(best);
		}
		return places;
	}
}
