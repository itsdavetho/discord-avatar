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
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiConsumer;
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
	private static final int HANDLE = 14, TURN_ABOVE = 16;

	private final List<BufferedImage> frames;
	private final List<BufferedImage> townsfolk;
	private final CropBox crop;
	private final int width, height; // of the captured pictures
	private int step;
	boolean cropping = true;
	private List<Place> places = new ArrayList<>(); // highest rank first
	private boolean arranged; // someone was moved by hand
	private Place selected;
	Runnable onSelect = () -> { };

	/** townsfolk stand in for the members. Plain figures are drawn when there are none. */
	BackgroundPreview(List<BufferedImage> frames, List<BufferedImage> townsfolk)
	{
		this.frames = frames;
		this.townsfolk = townsfolk;
		width = frames.get(0).getWidth();
		height = frames.get(0).getHeight();
		crop = new CropBox(width, height);
		people(8);
		double scale = LONGEST / (double) Math.max(width, height);
		setPreferredSize(new Dimension((int) (width * scale), (int) (height * scale)));
		MouseAdapter mouse = new MouseAdapter()
		{
			private int x, y;
			private Grip grip;

			@Override
			public void mousePressed(MouseEvent e)
			{
				x = e.getX();
				y = e.getY();
				grip = grip(e.getPoint());
				onSelect.run();
				repaint();
			}

			@Override
			public void mouseDragged(MouseEvent e)
			{
				if (grip != Grip.NOBODY)
				{
					drag(grip, new Point(x, y), e.getPoint());
				}
				else if (cropping)
				{
					double scale = view(width, height).width / (double) width;
					crop.move((e.getX() - x) / scale, (e.getY() - y) / scale);
				}
				repaint();
				x = e.getX();
				y = e.getY();
			}
		};
		addMouseListener(mouse);
		addMouseMotionListener(mouse);
	}

	/** What the mouse holds. */
	enum Grip
	{
		NOBODY, BODY, SIZE, TURN
	}

	void people(int count)
	{
		places = arranged ? PhotoLayout.complete(places, count) : count == 0 ? new ArrayList<>() : PhotoLayout.automatic(count);
		for (int n = 0; n < places.size(); n++)
		{
			if (places.get(n).look < 0)
			{
				places.get(n).look = n;
			}
		}
		selected = null;
		onSelect.run();
		repaint();
	}

	/** Everyone back to the automatic places. */
	void reset()
	{
		arranged = false;
		people(places.size());
	}

	/** The chosen places for the bot, or null to let it arrange people itself. */
	String arrangement()
	{
		return arranged && !places.isEmpty() ? Place.json(places) : null;
	}

	/** 1 is the highest rank, 0 when nobody is selected. */
	int rank()
	{
		return places.indexOf(selected) + 1;
	}

	/** Gives the selected person this rank. The others keep their order. */
	void rank(int rank)
	{
		if (selected != null && rank != rank())
		{
			arranged = true;
			places.remove(selected);
			places.add(Math.max(0, Math.min(places.size(), rank - 1)), selected);
			repaint();
		}
	}

	int people()
	{
		return places.size();
	}

	Place selected()
	{
		return selected;
	}

	// The part of this window that becomes the photo
	private Rectangle photo()
	{
		if (!cropping)
		{
			return view(Background.WIDTH, Background.HEIGHT);
		}
		Rectangle v = view(width, height), box = crop.box();
		double scale = v.width / (double) width;
		return new Rectangle(v.x + (int) (box.x * scale), v.y + (int) (box.y * scale), (int) (box.width * scale), (int) (box.height * scale));
	}

	private Point2D inPhoto(Point p)
	{
		Rectangle photo = photo();
		return new Point2D.Double((p.x - photo.x) * (double) Background.WIDTH / photo.width, (p.y - photo.y) * (double) Background.HEIGHT / photo.height);
	}

	/** Selects whoever is at this point of the window, front person first. */
	Grip grip(Point point)
	{
		Point2D p = inPhoto(point);
		if (selected != null)
		{
			Point2D at = selected.from(p.getX(), p.getY());
			if (at.distance(0, -selected.size / 2 - TURN_ABOVE) < HANDLE)
			{
				return Grip.TURN;
			}
			if (at.distance(wide(selected) / 2, selected.size / 2) < HANDLE)
			{
				return Grip.SIZE;
			}
		}
		selected = null;
		for (Place place : standing())
		{
			Point2D at = place.from(p.getX(), p.getY());
			if (Math.abs(at.getX()) <= wide(place) / 2 && Math.abs(at.getY()) <= place.size / 2)
			{
				selected = place; // the last one is in front
			}
		}
		return selected == null ? Grip.NOBODY : Grip.BODY;
	}

	void drag(Grip grip, Point before, Point now)
	{
		Point2D a = inPhoto(before), b = inPhoto(now);
		arranged = true;
		if (grip == Grip.BODY)
		{
			selected.move(selected.x + b.getX() - a.getX(), selected.feet + b.getY() - a.getY());
		}
		else if (grip == Grip.SIZE)
		{
			double middle = selected.middle();
			selected.size(2 * Math.abs(selected.from(b.getX(), b.getY()).getY()));
			selected.move(selected.x, middle + selected.size / 2);
		}
		else
		{
			selected.turn(Math.toDegrees(Math.atan2(b.getX() - selected.x, selected.middle() - b.getY())));
		}
	}

	/** Mouse wheel over a selected person. */
	void wheel(int notches, boolean turn)
	{
		arranged = true;
		if (turn)
		{
			selected.turn(selected.turn + 5 * notches);
		}
		else
		{
			selected.size(selected.size * Math.pow(0.95, notches));
		}
		repaint();
	}

	// Back to front, the order the bot draws them in
	private List<Place> standing()
	{
		List<Place> all = new ArrayList<>(places);
		all.sort(Comparator.comparingDouble(p -> p.feet));
		return all;
	}

	private BufferedImage look(Place place)
	{
		return townsfolk.isEmpty() ? null : townsfolk.get(place.look % townsfolk.size());
	}

	private double wide(Place place)
	{
		BufferedImage look = look(place);
		return Math.max(24, place.size * (look == null ? 0.4 : look.getWidth() / (double) look.getHeight()));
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
			Rectangle v = view(width, height), shown = photo();
			g.drawImage(frame, v.x, v.y, v.width, v.height, null);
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
			Rectangle v = photo();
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
		g.clipRect(0, 0, Background.WIDTH, Background.HEIGHT);
		for (Place place : standing())
		{
			dummy(g, place);
		}
		if (selected != null)
		{
			g.setClip(null);
			g.translate(selected.x, selected.middle());
			g.rotate(Math.toRadians(selected.turn));
			double w = wide(selected), h = selected.size;
			g.setStroke(new BasicStroke(2));
			g.setColor(Color.YELLOW);
			g.draw(new Rectangle2D.Double(-w / 2, -h / 2, w, h));
			g.draw(new Line2D.Double(0, -h / 2, 0, -h / 2 - TURN_ABOVE));
			g.fill(new Ellipse2D.Double(-6, -h / 2 - TURN_ABOVE - 6, 12, 12));
			g.fill(new Rectangle2D.Double(w / 2 - 6, h / 2 - 6, 12, 12));
		}
		g.dispose();
	}

	private void dummy(Graphics2D graphics, Place place)
	{
		Graphics2D g = (Graphics2D) graphics.create();
		BufferedImage look = look(place);
		double w = wide(place), h = place.size;
		if (Math.abs(place.turn) <= 20)
		{
			g.setColor(new Color(0, 0, 0, 90));
			g.fill(new Ellipse2D.Double(place.x - w / 2, place.feet - 7, w, 13));
		}
		AffineTransform upright = g.getTransform();
		g.translate(place.x, place.middle());
		g.rotate(Math.toRadians(place.turn));
		if (look != null)
		{
			g.drawImage(look, new AffineTransform(w / look.getWidth(), 0, 0, h / look.getHeight(), -w / 2, -h / 2), null);
		}
		else
		{
			g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.6f));
			double head = h * 0.17, top = -h / 2;
			Area body = new Area(new Ellipse2D.Double(-head / 2, top, head, head));
			body.add(part(-w * 0.28, top + h * 0.18, w * 0.56, h * 0.4));
			body.add(part(-w * 0.45, top + h * 0.2, w * 0.15, h * 0.36));
			body.add(part(w * 0.3, top + h * 0.2, w * 0.15, h * 0.36));
			body.add(part(-w * 0.26, top + h * 0.5, w * 0.23, h * 0.5));
			body.add(part(w * 0.03, top + h * 0.5, w * 0.23, h * 0.5));
			g.setColor(new Color(120, 190, 255));
			g.fill(body);
		}
		g.setTransform(upright);
		g.setComposite(AlphaComposite.SrcOver);
		// Names stay level, below the lowest part of the body
		double r = Math.toRadians(place.turn), low = place.middle() + (Math.abs(w * Math.sin(r)) + Math.abs(h * Math.cos(r))) / 2;
		low = Math.min(low, Background.HEIGHT - PhotoLayout.BOTTOM - PhotoLayout.NAMES);
		int small = h < 100 ? 3 : 0;
		label(g, "Player " + (places.indexOf(place) + 1), place.x, low + 18, 15 - small, Color.WHITE);
		label(g, place == places.get(0) ? "[Highest rank]" : "[Level 3]", place.x, low + 32, 13 - small, new Color(255, 214, 120));
		g.dispose();
	}

	private static void label(Graphics2D g, String text, double middle, double y, int size, Color color)
	{
		g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, size));
		double half = g.getFontMetrics().stringWidth(text) / 2.0, edge = PhotoLayout.BORDER + 4 + half;
		float x = (float) (Math.max(edge, Math.min(Background.WIDTH - edge, middle)) - half);
		g.setColor(Color.BLACK);
		g.drawString(text, x + 1, (float) y + 1);
		g.setColor(color);
		g.drawString(text, x, (float) y);
	}

	private static Area part(double x, double y, double w, double h)
	{
		return new Area(new RoundRectangle2D.Double(x, y, w, h, 10, 10));
	}

	/** save and send get the chosen part of the captured pictures, and the layout or null. */
	static void show(Component parent, List<BufferedImage> frames, List<BufferedImage> townsfolk,
		BiConsumer<Rectangle, String> save, BiConsumer<Rectangle, String> send, Runnable retake)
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
			if (picture.selected() != null)
			{
				picture.wheel(e.getWheelRotation(), e.isShiftDown());
			}
			else if (picture.cropping)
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
		people.setSelectedItem(picture.places.size());
		people.addActionListener(e ->
		{
			picture.people((Integer) people.getSelectedItem());
		});

		JPanel options = new JPanel(new FlowLayout());
		options.add(cropping);
		options.add(new JLabel("Size"));
		options.add(size);
		options.add(new JLabel("Dummy people"));
		options.add(people);
		JButton reset = new JButton("Reset people");
		reset.addActionListener(e -> picture.reset());
		options.add(reset);
		JLabel rankText = new JLabel();
		JSlider rank = new JSlider(1, 2, 1);
		rank.setSnapToTicks(true);
		rank.setMajorTickSpacing(1);
		rank.addChangeListener(e ->
		{
			if (rank.isEnabled())
			{
				picture.rank(rank.getValue());
				rankText.setText("Rank: " + picture.rank() + " of " + picture.people());
			}
		});
		picture.onSelect = () ->
		{
			int now = picture.rank();
			rank.setEnabled(false); // so that showing the rank does not change it
			rank.setMaximum(Math.max(1, picture.people()));
			rank.setValue(Math.max(1, now));
			rankText.setText(now == 0 ? "Click a person to set their rank" : "Rank: " + now + " of " + picture.people());
			rank.setEnabled(now > 0);
		};
		picture.onSelect.run();
		JPanel ranks = new JPanel(new FlowLayout());
		ranks.add(rankText);
		ranks.add(rank);
		ranks.add(new JLabel("1 is the highest-ranking member"));
		JLabel help = new JLabel("Drag a person to move them. Click one, then use the square to resize or the dot to tilt.", JLabel.CENTER);
		JPanel buttons = new JPanel(new FlowLayout());
		buttons.add(new JLabel("Check for names, chat or overlays that should not be there."));
		buttons.add(button("Send to bot", window, () -> send.accept(picture.crop.box(), picture.arrangement())));
		buttons.add(button("Only save", window, () -> save.accept(picture.crop.box(), picture.arrangement())));
		buttons.add(button("Retake", window, retake));
		buttons.add(button("Cancel", window, () -> { }));
		JPanel below = new JPanel(new GridLayout(4, 1));
		below.add(help);
		below.add(ranks);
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
