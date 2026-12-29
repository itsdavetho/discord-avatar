package com.discordavatar;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import net.runelite.api.Animation;
import net.runelite.api.Client;
import net.runelite.api.Model;
import net.runelite.api.ModelData;
import net.runelite.api.NPCComposition;
import net.runelite.api.gameval.AnimationID;

/** The game's own Men and Women, as stand-ins in the background preview. Load them on the client thread. */
class Townsfolk
{
	private static final int[] IDS = {3106, 3111, 3107, 3112, 3108, 3113, 3109, 3110};
	private static final int[] DOING = {AnimationID.HUMAN_READY, AnimationID.EMOTE_WAVE, AnimationID.HUMAN_READY, AnimationID.EMOTE_DANCE,
		AnimationID.EMOTE_CHEER, AnimationID.HUMAN_READY, AnimationID.EMOTE_LAUGH, AnimationID.EMOTE_FLEX};

	/** Empty when the game cannot supply them. The preview then draws plain figures. */
	static List<Frame> load(Client client, Function<Model, Frame> copy)
	{
		List<Frame> people = new ArrayList<>();
		for (int n = 0; n < IDS.length; n++)
		{
			try
			{
				NPCComposition npc = client.getNpcDefinition(IDS[n]);
				if (npc == null || !("Man".equals(npc.getName()) || "Woman".equals(npc.getName())))
				{
					continue;
				}
				Model model = model(client, npc);
				Animation animation = client.loadAnimation(DOING[n]);
				if (model != null && animation != null)
				{
					int frame = animation.isMayaAnim() ? animation.getDuration() / 2 : animation.getNumFrames() / 2;
					model = client.applyTransformations(model, animation, frame, null, 0);
				}
				if (model != null)
				{
					people.add(copy.apply(model));
				}
			}
			catch (RuntimeException e)
			{
				// Only a joke in a preview, so a model that does not load is left out
			}
		}
		return people;
	}

	private static Model model(Client client, NPCComposition npc)
	{
		int[] ids = npc.getModels();
		if (ids == null || ids.length == 0)
		{
			return null;
		}
		ModelData[] parts = new ModelData[ids.length];
		for (int n = 0; n < ids.length; n++)
		{
			parts[n] = client.loadModelData(ids[n]);
			if (parts[n] == null)
			{
				return null; // not downloaded yet
			}
		}
		ModelData whole = client.mergeModels(parts).cloneColors();
		short[] from = npc.getColorToReplace(), to = npc.getColorToReplaceWith();
		for (int n = 0; from != null && to != null && n < Math.min(from.length, to.length); n++)
		{
			whole.recolor(from[n], to[n]);
		}
		return whole.light();
	}

	/** One picture per person, cut to size. */
	static List<BufferedImage> draw(List<Frame> people)
	{
		List<BufferedImage> out = new ArrayList<>();
		for (Frame f : people)
		{
			BufferedImage picture = ModelRenderer.render(Arrays.asList(f), new double[]{15}, 256, 0).get(0);
			Rectangle visible = visible(picture);
			if (visible != null)
			{
				out.add(picture.getSubimage(visible.x, visible.y, visible.width, visible.height));
			}
		}
		return out;
	}

	private static Rectangle visible(BufferedImage picture)
	{
		Rectangle all = null;
		for (int y = 0; y < picture.getHeight(); y++)
		{
			for (int x = 0; x < picture.getWidth(); x++)
			{
				if (picture.getRGB(x, y) >>> 24 != 0)
				{
					Rectangle p = new Rectangle(x, y, 1, 1);
					all = all == null ? p : all.union(p);
				}
			}
		}
		return all;
	}
}
