package com.discordavatar;

import com.google.inject.Provides;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Model;
import net.runelite.api.Player;
import net.runelite.api.events.ClientTick;
import net.runelite.client.RuneLite;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

@PluginDescriptor(name = "Discord Avatar", description = "Send a GIF of your character to your Discord bot")
public class DiscordAvatarPlugin extends Plugin
{
	private static final int TIMEOUT_TICKS = 500; // 10 seconds

	@Inject private Client client;
	@Inject private ClientThread clientThread;
	@Inject private ClientToolbar toolbar;
	@Inject private DiscordAvatarConfig config;
	@Inject private ConfigManager configManager;
	@Inject private OkHttpClient http;
	@Inject private ScheduledExecutorService executor;

	private DiscordAvatarPanel panel;
	private NavigationButton navButton;

	private final List<Frame> frames = new ArrayList<>();
	private boolean capturing, recording;
	private int ticks, lastAnimFrame, held;

	@Provides
	DiscordAvatarConfig provideConfig(ConfigManager manager)
	{
		return manager.getConfig(DiscordAvatarConfig.class);
	}

	@Override
	protected void startUp()
	{
		panel = new DiscordAvatarPanel(config, configManager, () -> clientThread.invoke(this::startCapture));
		BufferedImage icon = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
		java.awt.Graphics2D g = icon.createGraphics();
		g.setColor(new java.awt.Color(88, 101, 242));
		g.fillOval(1, 1, 14, 14);
		g.dispose();
		navButton = NavigationButton.builder().tooltip("Discord Avatar").icon(icon).panel(panel).build();
		toolbar.addNavigation(navButton);
	}

	@Override
	protected void shutDown()
	{
		capturing = false;
		toolbar.removeNavigation(navButton);
	}

	private void startCapture()
	{
		if (client.getGameState() != GameState.LOGGED_IN)
		{
			panel.status("Log in first", false);
			return;
		}
		frames.clear();
		capturing = true;
		recording = false;
		ticks = 0;
		lastAnimFrame = -1;
		panel.status("Stand still...", true);
	}

	// Records exactly one loop of the idle animation
	@Subscribe
	public void onClientTick(ClientTick event)
	{
		if (!capturing)
		{
			return;
		}
		Player me = client.getLocalPlayer();
		if (me == null)
		{
			fail("No character found");
			return;
		}
		if (++ticks > TIMEOUT_TICKS)
		{
			if (frames.isEmpty())
			{
				fail("Timed out. Stand still and try again");
			}
			else
			{
				finish();
			}
			return;
		}
		if (me.getAnimation() != -1 || me.getPoseAnimation() != me.getIdlePoseAnimation())
		{
			frames.clear(); // moved or did something: start over
			recording = false;
			lastAnimFrame = -1;
			return;
		}
		int now = me.getPoseAnimationFrame();
		held++;
		if (now == lastAnimFrame)
		{
			return;
		}
		boolean wrapped = lastAnimFrame != -1 && now < lastAnimFrame;
		lastAnimFrame = now;
		if (recording && !frames.isEmpty())
		{
			frames.get(frames.size() - 1).delayMs = held * 20;
		}
		held = 0;
		if (wrapped)
		{
			if (recording)
			{
				finish();
				return;
			}
			recording = true;
		}
		if (recording)
		{
			Model model = me.getModel();
			if (model != null)
			{
				frames.add(copy(model));
			}
		}
	}

	private Frame copy(Model m)
	{
		Frame f = new Frame();
		int v = m.getVerticesCount(), n = m.getFaceCount();
		f.x = java.util.Arrays.copyOf(m.getVerticesX(), v);
		f.y = java.util.Arrays.copyOf(m.getVerticesY(), v);
		f.z = java.util.Arrays.copyOf(m.getVerticesZ(), v);
		f.a = java.util.Arrays.copyOf(m.getFaceIndices1(), n);
		f.b = java.util.Arrays.copyOf(m.getFaceIndices2(), n);
		f.c = java.util.Arrays.copyOf(m.getFaceIndices3(), n);
		f.color1 = java.util.Arrays.copyOf(m.getFaceColors1(), n);
		f.color2 = java.util.Arrays.copyOf(m.getFaceColors2(), n);
		f.color3 = java.util.Arrays.copyOf(m.getFaceColors3(), n);
		f.alpha = m.getFaceTransparencies() == null ? null : java.util.Arrays.copyOf(m.getFaceTransparencies(), n);
		f.priority = copy(m.getFaceRenderPriorities(), n);
		f.bias = copy(m.getFaceBias(), n);
		f.texture = m.getFaceTextures() == null ? null : java.util.Arrays.copyOf(m.getFaceTextures(), n);
		f.textureRgb = new int[n];
		for (int i = 0; f.texture != null && i < n; i++)
		{
			if (f.texture[i] != -1)
			{
				f.textureRgb[i] = ModelRenderer.hslToRgb(client.getTextureProvider().getDefaultColor(f.texture[i]) & 0xffff);
			}
		}
		f.delayMs = 100;
		return f;
	}

	private static byte[] copy(byte[] values, int length)
	{
		return values == null ? null : java.util.Arrays.copyOf(values, length);
	}

	private void fail(String message)
	{
		capturing = false;
		panel.status(message, false);
	}

	private void finish()
	{
		capturing = false;
		List<Frame> done = new ArrayList<>(frames);
		int angle = config.angle();
		int sway = config.sway();
		int headSize = config.headSize();
		panel.status("Rendering...", true);
		executor.execute(() ->
		{
			try
			{
				File dir = new File(RuneLite.RUNELITE_DIR, "discord-avatar");
				dir.mkdirs();

				// Full body: whole idle loops, at least 4 seconds, with one sway per GIF
				int loop = done.stream().mapToInt(f -> f.delayMs).sum();
				int total = loop * Math.max(1, (int) Math.ceil(4000.0 / loop));
				int count = Math.max(2, total / 80);
				List<Frame> body = new ArrayList<>();
				double[] turns = new double[count];
				List<Integer> bodyDelays = new ArrayList<>();
				for (int i = 0; i < count; i++)
				{
					body.add(frameAt(done, (i * total / count) % loop));
					turns[i] = angle + sway * Math.sin(2 * Math.PI * i / count);
					bodyDelays.add(total / count);
				}
				File full = new File(dir, "full.gif");
				GifWriter.write(ModelRenderer.render(body, turns, 256, 0), bodyDelays, full);

				// Head: animates with the idle only, so it stays steady as an avatar
				double[] still = new double[done.size()];
				java.util.Arrays.fill(still, angle);
				List<BufferedImage> heads = ModelRenderer.render(done, still, 256, headSize);
				File head = new File(dir, "head.gif");
				GifWriter.write(heads, done.stream().map(f -> f.delayMs).collect(Collectors.toList()), head);
				File png = new File(dir, "head.png");
				ImageIO.write(heads.get(0), "png", png);

				upload(full, head, png);
			}
			catch (IOException | RuntimeException e)
			{
				panel.status("Failed: " + e.getMessage(), false);
			}
		});
	}

	private static String problem(int code)
	{
		switch (code)
		{
			case 401:
				return "Key not accepted. Run /avatar again and paste the new code";
			case 403:
				return "You are not in the bot's Discord server";
			case 412:
				return "Your computer's clock is wrong. Turn on automatic time";
			case 429:
				return "Wait 30 seconds, then try again";
			default:
				return "Bot returned " + code;
		}
	}

	private static Frame frameAt(List<Frame> loop, int ms)
	{
		for (Frame f : loop)
		{
			ms -= f.delayMs;
			if (ms < 0)
			{
				return f;
			}
		}
		return loop.get(loop.size() - 1);
	}

	private void upload(File... files) throws IOException
	{
		HttpUrl url = HttpUrl.parse(config.url());
		if (url == null || config.key().isEmpty())
		{
			panel.status("Images saved in .runelite/discord-avatar. To upload, paste your code from /avatar", false);
			return;
		}
		MultipartBody.Builder builder = new MultipartBody.Builder().setType(MultipartBody.FORM);
		List<byte[]> contents = new ArrayList<>();
		for (File file : files)
		{
			byte[] data = Files.readAllBytes(file.toPath());
			contents.add(data);
			MediaType type = MediaType.parse(file.getName().endsWith(".png") ? "image/png" : "image/gif");
			builder.addFormDataPart("file", file.getName(), RequestBody.create(type, data));
		}
		Request request = new Request.Builder()
			.url(url)
			.header("Authorization", Signer.header(config.key().trim(), System.currentTimeMillis() / 1000, contents))
			.post(builder.build())
			.build();
		panel.status("Uploading...", true);
		http.newCall(request).enqueue(new Callback()
		{
			@Override
			public void onFailure(Call call, IOException e)
			{
				panel.status("Upload failed: " + e.getMessage(), false);
			}

			@Override
			public void onResponse(Call call, Response response)
			{
				try (response)
				{
					panel.status(response.isSuccessful() ? "Sent!" : problem(response.code()), false);
				}
			}
		});
	}
}
