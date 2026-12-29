package com.discordavatar;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.WindowConstants;

/** Plays the captured background the way it will loop. The crop box picks which part goes behind the clan photo. */
class BackgroundPreview extends JComponent
{
	private static final int LONGEST = 840;

	private final List<BufferedImage> frames;
	private final List<BufferedImage> townsfolk;
	private final CropBox crop;
	private final int width, height; // of the captured pictures
	private int step;
	boolean cropping = true;
	int people = 8;

	/** townsfolk stand in for the members. Plain figures are drawn when there are none. */
	BackgroundPreview(List<BufferedImage> frames, List<BufferedImage> townsfolk)
	{
		this.frames = frames;
		this.townsfolk = townsfolk;
		width = frames.get(0).getWidth();
		height = frames.get(0).getHeight();
		crop = new CropBox(width, height);
		double scale = LONGEST / (double) Math.max(width, height);
		setPreferredSize(new Dimension((int) (width * scale), (int) (height * scale)));
		MouseAdapter mouse = new MouseAdapter()
		{
			private int x, y;

			@Override
			public void mousePressed(MouseEvent e)
			{
				x = e.getX();
				y = e.getY();
			}

			@Override
			public void mouseDragged(MouseEvent e)
			{
				if (cropping)
				{
					double scale = view(width, height).width / (double) width;
					crop.move((e.getX() - x) / scale, (e.getY() - y) / scale);
					repaint();
				}
				x = e.getX();
				y = e.getY();
			}
		};
		addMouseListener(mouse);
		addMouseMotionListener(mouse);
	}

	CropBox crop()
	{
		return crop;
	}

	void next()
	{
		step++;
		repaint();
	}

	// The largest place for a picture of this shape, centred
	private Rectangle view(int w, int h)
	{
		double scale = Math.min(getWidth() / (double) w, getHeight() / (double) h);
		int vw = (int) (w * scale), vh = (int) (h * scale);
		return new Rectangle((getWidth() - vw) / 2, (getHeight() - vh) / 2, vw, vh);
	}

	@Override
	protected void paintComponent(Graphics graphics)
	{
		Graphics2D g = (Graphics2D) graphics.create();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setColor(Color.BLACK);
		g.fillRect(0, 0, getWidth(), getHeight());
		BufferedImage frame = frames.get(Background.pingPong(step, frames.size()));
		Rectangle box = crop.box();
		if (cropping)
		{
			Rectangle v = view(width, height);
			g.drawImage(frame, v.x, v.y, v.width, v.height, null);
			double scale = v.width / (double) width;
			Rectangle shown = new Rectangle(v.x + (int) (box.x * scale), v.y + (int) (box.y * scale), (int) (box.width * scale), (int) (box.height * scale));
			Area outside = new Area(v);
			outside.subtract(new Area(shown));
			g.setColor(new Color(0, 0, 0, 150));
			g.fill(outside);
			dummies(g, shown);
			g.setColor(Color.WHITE);
			g.setStroke(new BasicStroke(2));
			g.drawRect(shown.x, shown.y, shown.width - 1, shown.height - 1);
		}
		else
		{
			Rectangle v = view(Background.WIDTH, Background.HEIGHT);
			g.drawImage(frame, v.x, v.y, v.x + v.width, v.y + v.height, box.x, box.y, box.x + box.width, box.y + box.height, null);
			dummies(g, v);
		}
		g.dispose();
	}

	private void dummies(Graphics2D graphics, Rectangle photo)
	{
		Graphics2D g = (Graphics2D) graphics.create();
		g.translate(photo.x, photo.y);
		g.scale(photo.width / (double) Background.WIDTH, photo.height / (double) Background.HEIGHT);
		// The bot draws a nicer border of the same width
		g.setColor(new Color(62, 45, 26));
		g.setStroke(new BasicStroke(PhotoLayout.BORDER));
		g.drawRect(PhotoLayout.BORDER / 2, PhotoLayout.BORDER / 2, Background.WIDTH - PhotoLayout.BORDER, Background.HEIGHT - PhotoLayout.BORDER);
		int small = people > 16 ? 3 : 0;
		g.setStroke(new BasicStroke(2));
		int person = 0;
		for (Rectangle r : PhotoLayout.spots(people))
		{
			if (!townsfolk.isEmpty())
			{
				BufferedImage look = townsfolk.get(person++ % townsfolk.size());
				double scale = Math.min(r.height / (double) look.getHeight(), 115.0 / look.getWidth());
				int w = (int) (look.getWidth() * scale), h = (int) (look.getHeight() * scale);
				g.setColor(new Color(0, 0, 0, 90));
				g.fillOval((int) r.getCenterX() - w / 2, (int) r.getMaxY() - 7, w, 13);
				g.drawImage(look, (int) r.getCenterX() - w / 2, (int) r.getMaxY() - h, w, h, null);
				label(g, "Player " + person, r.getCenterX(), r.getMaxY() + 18, 15 - small, Color.WHITE);
				label(g, "[Level 3]", r.getCenterX(), r.getMaxY() + 32, 13 - small, new Color(255, 214, 120));
				continue;
			}
			g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.6f));
			double head = r.height * 0.17, middle = r.getCenterX();
			Area body = new Area(new Ellipse2D.Double(middle - head / 2, r.y, head, head));
			body.add(part(middle - r.width * 0.28, r.y + r.height * 0.18, r.width * 0.56, r.height * 0.4));
			body.add(part(middle - r.width * 0.45, r.y + r.height * 0.2, r.width * 0.15, r.height * 0.36));
			body.add(part(middle + r.width * 0.3, r.y + r.height * 0.2, r.width * 0.15, r.height * 0.36));
			body.add(part(middle - r.width * 0.26, r.y + r.height * 0.5, r.width * 0.23, r.height * 0.5));
			body.add(part(middle + r.width * 0.03, r.y + r.height * 0.5, r.width * 0.23, r.height * 0.5));
			g.setColor(new Color(120, 190, 255));
			g.fill(body);
			g.setColor(new Color(10, 30, 60));
			g.draw(body);
			g.fill(part(middle - 35, r.getMaxY() + 5, 70, 12)); // name
			g.fill(part(middle - 25, r.getMaxY() + 20, 50, 10)); // rank
		}
		g.dispose();
	}

	private static void label(Graphics2D g, String text, double middle, double y, int size, Color color)
	{
		g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, size));
		float x = (float) (middle - g.getFontMetrics().stringWidth(text) / 2.0);
		g.setColor(Color.BLACK);
		g.drawString(text, x + 1, (float) y + 1);
		g.setColor(color);
		g.drawString(text, x, (float) y);
	}

	private static Area part(double x, double y, double w, double h)
	{
		return new Area(new RoundRectangle2D.Double(x, y, w, h, 10, 10));
	}

	/** save and send get the chosen part of the captured pictures. */
	static void show(Component parent, List<BufferedImage> frames, List<BufferedImage> townsfolk,
		Consumer<Rectangle> save, Consumer<Rectangle> send, Runnable retake)
	{
		JDialog window = new JDialog(SwingUtilities.getWindowAncestor(parent), "Background preview");
		BackgroundPreview picture = new BackgroundPreview(frames, townsfolk);
		Timer timer = new Timer(Background.FRAME_MS, e -> picture.next());

		JSlider size = new JSlider(CropBox.SMALLEST, 100, 100);
		size.addChangeListener(e ->
		{
			picture.crop.size(size.getValue());
			picture.repaint();
		});
		picture.addMouseWheelListener(e ->
		{
			if (picture.cropping)
			{
				size.setValue(size.getValue() - 4 * e.getWheelRotation());
			}
		});
		JCheckBox cropping = new JCheckBox("Crop box", true);
		cropping.setToolTipText("Drag the box to move it. Untick to see only the finished photo");
		cropping.addActionListener(e ->
		{
			picture.cropping = cropping.isSelected();
			size.setEnabled(picture.cropping);
			picture.repaint();
		});
		JComboBox<Integer> people = new JComboBox<>(new Integer[]{0, 2, 4, 8, 12, 16, 24, PhotoLayout.MOST});
		people.setSelectedItem(picture.people);
		people.addActionListener(e ->
		{
			picture.people = (Integer) people.getSelectedItem();
			picture.repaint();
		});

		JPanel options = new JPanel(new FlowLayout());
		options.add(cropping);
		options.add(new JLabel("Size"));
		options.add(size);
		options.add(new JLabel("Dummy people"));
		options.add(people);
		JPanel buttons = new JPanel(new FlowLayout());
		buttons.add(new JLabel("Check for names, chat or overlays that should not be there."));
		buttons.add(button("Send to bot", window, () -> send.accept(picture.crop.box())));
		buttons.add(button("Only save", window, () -> save.accept(picture.crop.box())));
		buttons.add(button("Retake", window, retake));
		buttons.add(button("Cancel", window, () -> { }));
		JPanel below = new JPanel(new GridLayout(2, 1));
		below.add(options);
		below.add(buttons);

		window.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
		window.addWindowListener(new WindowAdapter()
		{
			@Override
			public void windowClosed(WindowEvent e)
			{
				timer.stop();
			}
		});
		window.add(picture, BorderLayout.CENTER);
		window.add(below, BorderLayout.SOUTH);
		window.setResizable(false);
		window.pack();
		window.setLocationRelativeTo(window.getOwner());
		window.setVisible(true);
		timer.start();
	}

	private static JButton button(String text, JDialog window, Runnable action)
	{
		JButton button = new JButton(text);
		button.addActionListener(e ->
		{
			window.dispose();
			action.run();
		});
		return button;
	}
}
