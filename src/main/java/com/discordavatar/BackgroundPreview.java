package com.discordavatar;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.WindowConstants;

/** Plays the captured background the way it will loop, before anything is kept. */
class BackgroundPreview
{
	static void show(Component parent, List<BufferedImage> frames, Runnable save, Runnable retake)
	{
		JDialog window = new JDialog(SwingUtilities.getWindowAncestor(parent), "Background preview");
		int[] step = {0};
		JComponent picture = new JComponent()
		{
			@Override
			protected void paintComponent(Graphics g)
			{
				((Graphics2D) g).setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
				g.drawImage(frames.get(Background.pingPong(step[0], frames.size())), 0, 0, getWidth(), getHeight(), null);
			}
		};
		picture.setPreferredSize(new Dimension(Background.WIDTH * 3 / 4, Background.HEIGHT * 3 / 4));
		Timer timer = new Timer(Background.FRAME_MS, e ->
		{
			step[0]++;
			picture.repaint();
		});

		JPanel buttons = new JPanel(new FlowLayout());
		buttons.add(new JLabel("Check for names, chat or overlays that should not be there."));
		buttons.add(button("Save", window, save));
		buttons.add(button("Retake", window, retake));
		buttons.add(button("Cancel", window, () -> { }));

		window.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
		window.addWindowListener(new java.awt.event.WindowAdapter()
		{
			@Override
			public void windowClosed(java.awt.event.WindowEvent e)
			{
				timer.stop();
			}
		});
		window.add(picture, BorderLayout.CENTER);
		window.add(buttons, BorderLayout.SOUTH);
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
