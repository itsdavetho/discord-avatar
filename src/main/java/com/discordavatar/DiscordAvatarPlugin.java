package com.discordavatar;

import com.google.inject.Provides;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ScheduledExecutorService;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Model;
import net.runelite.api.Player;
import net.runelite.api.Renderable;
import net.runelite.api.events.ClientTick;
import net.runelite.client.RuneLite;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.callback.RenderCallback;
import net.runelite.client.callback.RenderCallbackManager;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.DrawManager;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayManager;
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
	@Inject private Client client;
	@Inject private ClientThread clientThread;
	@Inject private ClientToolbar toolbar;
	@Inject private DiscordAvatarConfig config;
	@Inject private ConfigManager configManager;
	@Inject private OkHttpClient http;
	@Inject private DrawManager drawManager;
	@Inject private RenderCallbackManager renderCallbacks;
	@Inject private OverlayManager overlayManager;
	@Inject private PluginManager pluginManager;
	@Inject private ScheduledExecutorService executor;

	private DiscordAvatarPanel panel;
	private NavigationButton navButton;

	private Recorder recorder; // null when not capturing
	private Pose pose = Pose.IDLE;

	private final InterfaceHider hider = new InterfaceHider();
	private final OverlayHider overlayHider = new OverlayHider(() ->
	{
		List<Overlay> all = new ArrayList<>();
		overlayManager.anyMatch(o -> !all.add(o)); // the only public way to list them
		return all;
	}, o -> overlayManager.remove(o), o -> overlayManager.add(o),
		o -> o.getPlugin() == null || pluginManager.isPluginActive(o.getPlugin()));
	private Background background; // null when not capturing
	private int drawnAbove; // the game's own setting, put back afterwards
	private Set<Hide> hide = EnumSet.noneOf(Hide.class);
	private final RenderCallback leaveOut = new RenderCallback()
	{
		@Override
		public boolean addEntity(Renderable renderable, boolean ui)
		{
			return !Hide.leavesOut(hide, renderable, client.getLocalPlayer());
		}
	};

	@Provides
	DiscordAvatarConfig provideConfig(ConfigManager manager)
	{
		return manager.getConfig(DiscordAvatarConfig.class);
	}

	@Override
	protected void startUp()
	{
		panel = new DiscordAvatarPanel(config, (name, value) -> configManager.setConfiguration("discordavatar", name, value),
			() -> clientThread.invoke(this::startCapture),
			() -> clientThread.invoke(this::startBackground));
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
		recorder = null;
		clientThread.invoke(this::stopBackground);
		toolbar.removeNavigation(navButton);
	}

	private void startCapture()
	{
		if (background != null)
		{
			return;
		}
		if (client.getGameState() != GameState.LOGGED_IN)
		{
			panel.status("Log in first", false);
			return;
		}
		pose = config.pose();
		recorder = new Recorder(pose);
		panel.status(pose == Pose.LIVE ? "Do something, like chopping or walking..." : "Stand still...", true);
	}

	private void startBackground()
	{
		if (background != null || recorder != null)
		{
			return;
		}
		if (client.getGameState() != GameState.LOGGED_IN)
		{
			panel.status("Log in first", false);
			return;
		}
		hide = Hide.chosen(config);
		drawnAbove = client.getDraw2DMask();
		background = new Background();
		renderCallbacks.register(leaveOut);
		panel.status("Capturing. Keep the camera still...", true);
	}

	// Puts the interface and players back
	private void stopBackground()
	{
		if (background != null)
		{
			background = null;
			renderCallbacks.unregister(leaveOut);
			hider.restore();
			overlayHider.restore();
			client.setDraw2DMask(drawnAbove);
		}
	}

	private void backgroundTick()
	{
		if (client.getGameState() != GameState.LOGGED_IN)
		{
			stopBackground();
			panel.status("Stopped. You are not logged in", false);
			return;
		}
		if (hide.contains(Hide.INTERFACE))
		{
			hider.hide(client.getWidgetRoots());
		}
		if (hide.contains(Hide.ABOVE))
		{
			client.setDraw2DMask(Client.DRAW_2D_NONE);
		}
		if (hide.contains(Hide.OVERLAYS))
		{
			overlayHider.hide();
		}
		Background current = background;
		int[] camera = {client.getCameraX(), client.getCameraY(), client.getCameraZ(), client.getCameraPitch(), client.getCameraYaw()};
		Background.State state = current.tick(camera, () ->
		{
			Rectangle view = new Rectangle(client.getViewportXOffset(), client.getViewportYOffset(), client.getViewportWidth(), client.getViewportHeight());
			int width = client.getCanvasWidth(), height = client.getCanvasHeight();
			drawManager.requestNextFrameListener(image -> current.add(image, view, width, height));
		});
		if (state == Background.State.RUNNING)
		{
			return;
		}
		stopBackground();
		if (state == Background.State.CAMERA_MOVED)
		{
			panel.status("The camera moved. Stand still and try again", false);
		}
		else if (state == Background.State.TIMED_OUT)
		{
			panel.status("Timed out. Try again with the game window visible", false);
		}
		else
		{
			List<BufferedImage> frames = Background.repair(current.frames());
			List<Frame> models = Townsfolk.load(client, this::copy);
			panel.status("Check the preview", false);
			executor.execute(() ->
			{
				List<BufferedImage> townsfolk = Townsfolk.draw(models);
				SwingUtilities.invokeLater(() -> BackgroundPreview.show(panel, frames, townsfolk,
					(box, layout) -> executor.execute(() -> saveBackground(frames, box, layout, false)),
					(box, layout) ->
					{
						panel.saveBoxes(); // the key may have been changed while the preview was open
						executor.execute(() -> saveBackground(frames, box, layout, true));
					},
					() -> clientThread.invoke(this::startBackground)));
			});
		}
	}

	private void saveBackground(List<BufferedImage> frames, Rectangle box, String layout, boolean send)
	{
		String name = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
		try
		{
			File folder = new File(RuneLite.RUNELITE_DIR, "discord-avatar/backgrounds/" + name);
			Background.save(frames.stream().map(f -> Background.cut(f, box)).collect(Collectors.toList()), folder);
			if (layout != null)
			{
				Files.write(new File(folder, "layout.json").toPath(), layout.getBytes(java.nio.charset.StandardCharsets.UTF_8));
			}
			if (send)
			{
				File[] pictures = folder.listFiles();
				java.util.Arrays.sort(pictures);
				upload(true, pictures);
			}
			else
			{
				panel.status("Background saved as " + name, false);
			}
		}
		catch (IOException e)
		{
			panel.status("Failed: " + e.getMessage(), false);
		}
	}

	@Subscribe
	public void onClientTick(ClientTick event)
	{
		if (background != null)
		{
			backgroundTick();
			return;
		}
		if (recorder == null)
		{
			return;
		}
		Player me = client.getLocalPlayer();
		if (me == null)
		{
			fail("No character found");
			return;
		}
		if (recorder.wantsEmote(me.getAnimation(), me.getPoseAnimation(), me.getIdlePoseAnimation()))
		{
			// Only on this screen. The game server and other players never see it.
			me.setAnimation(pose.animation);
			me.setAnimationFrame(0);
		}
		Recorder.State state = recorder.tick(me.getAnimation(), me.getAnimationFrame(),
			me.getPoseAnimation(), me.getPoseAnimationFrame(), me.getIdlePoseAnimation(), () ->
			{
				Model model = me.getModel();
				return model == null ? null : copy(model);
			});
		if (state == Recorder.State.TIMED_OUT)
		{
			fail(pose == Pose.LIVE ? "Timed out. Start doing something within 10 seconds" : "Timed out. Stand still and try again");
		}
		else if (state == Recorder.State.DONE)
		{
			if (pose.emote() && me.getAnimation() == pose.animation)
			{
				me.setAnimation(-1);
			}
			finish(recorder.frames());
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
		recorder = null;
		panel.status(message, false);
	}

	private void finish(List<Frame> done)
	{
		recorder = null;
		boolean standing = pose == Pose.IDLE;
		int angle = config.angle();
		int sway = config.turning() ? config.sway() : 0;
		int headSize = config.headSize();
		panel.status("Rendering...", true);
		executor.execute(() ->
		{
			try
			{
				File dir = new File(RuneLite.RUNELITE_DIR, "discord-avatar");
				dir.mkdirs();

				// Full body: whole loops, at least 4 seconds, with one sway per GIF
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
				GifWriter.write(ModelRenderer.render(body, turns, 384, 0), bodyDelays, full);

				if (!standing)
				{
					// The head moves out of a close-up during emotes, so only the full body is sent
					upload(false, full);
					return;
				}

				// Head: animates with the idle only, so it stays steady as an avatar
				double[] still = new double[done.size()];
				java.util.Arrays.fill(still, angle);
				List<BufferedImage> heads = ModelRenderer.render(done, still, 256, headSize);
				File head = new File(dir, "head.gif");
				GifWriter.write(heads, done.stream().map(f -> f.delayMs).collect(Collectors.toList()), head);
				File png = new File(dir, "head.png");
				ImageIO.write(heads.get(0), "png", png);

				upload(false, full, head, png);
			}
			catch (IOException | RuntimeException e)
			{
				panel.status("Failed: " + e.getMessage(), false);
			}
		});
	}

	private static String problem(int code, boolean background)
	{
		switch (code)
		{
			case 401:
				return "Key not accepted. Run /avatar again and paste the new code";
			case 403:
				return background ? "Only administrators can send backgrounds" : "You are not in the bot's Discord server";
			case 404:
				return "The bot is too old for backgrounds. Update it first";
			case 409:
				return "The bot has 20 backgrounds. Delete one first";
			case 412:
				return "Your computer's clock is wrong. Turn on automatic time";
			case 423:
				return "An administrator turned off uploads for you";
			case 428:
				return "New members cannot upload yet. Ask an administrator to choose a review channel";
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

	private void upload(boolean background, File... files) throws IOException
	{
		HttpUrl url = HttpUrl.parse(config.url());
		if (url == null || config.key().isEmpty())
		{
			panel.status("Images saved in .runelite/discord-avatar. To upload, paste your code from /avatar", false);
			return;
		}
		if (background)
		{
			url = url.newBuilder().setPathSegment(url.pathSize() - 1, "background").build();
		}
		MultipartBody.Builder builder = new MultipartBody.Builder().setType(MultipartBody.FORM);
		List<byte[]> contents = new ArrayList<>();
		for (File file : files)
		{
			byte[] data = Files.readAllBytes(file.toPath());
			contents.add(data);
			MediaType type = MediaType.parse(file.getName().endsWith(".png") ? "image/png" : file.getName().endsWith(".jpg") ? "image/jpeg" : file.getName().endsWith(".json") ? "application/json" : "image/gif");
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
					panel.status(response.code() == 202 ? "Sent! Staff will check it before it is posted" : response.isSuccessful() ? "Sent!" : problem(response.code(), background), false);
				}
			}
		});
	}
}
