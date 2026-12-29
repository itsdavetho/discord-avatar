package com.discordavatar;

import java.awt.GridLayout;
import java.util.function.BiConsumer;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPasswordField;
import javax.swing.JSlider;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import net.runelite.client.ui.PluginPanel;

class DiscordAvatarPanel extends PluginPanel
{
	private final JButton button = new JButton("Send to Discord");
	private final JButton background = new JButton("Capture background");
	private final Runnable saveBoxes;
	private final JLabel status = new JLabel("Ready");

	DiscordAvatarPanel(DiscordAvatarConfig config, BiConsumer<String, Object> settings, Runnable onClick, Runnable onBackground)
	{
		setLayout(new GridLayout(0, 1, 0, 6));
		JTextField url = new JTextField(config.url());
		JPasswordField key = new JPasswordField(config.key());
		add(new JLabel("Bot URL"));
		add(url);
		add(new JLabel("Key or code (from /avatar in Discord)"));
		add(key);
		JComboBox<Pose> pose = new JComboBox<>(Pose.values());
		pose.setSelectedItem(config.pose());
		add(new JLabel("Animation"));
		add(pose);
		JCheckBox turning = new JCheckBox("Turn slowly from side to side", config.turning());
		JSlider angle = new JSlider(0, 359, Math.max(0, Math.min(359, config.angle())));
		angle.setToolTipText("180 shows the other side");
		JLabel angleText = new JLabel();
		Runnable describe = () -> angleText.setText((turning.isSelected() ? "Middle of the turn: " : "Fixed angle: ") + angle.getValue() + "°");
		describe.run();
		turning.addActionListener(e ->
		{
			settings.accept("turning", turning.isSelected());
			describe.run();
		});
		angle.addChangeListener(e ->
		{
			describe.run();
			if (!angle.getValueIsAdjusting())
			{
				settings.accept("angle", angle.getValue());
			}
		});
		add(turning);
		add(angleText);
		add(angle);
		add(new JLabel("<html>Sends your images and IP to this URL</html>"));
		saveBoxes = () ->
		{
			// A code from /avatar can hold the address too
			String[] code = Signer.split(new String(key.getPassword()));
			if (code[0] != null)
			{
				url.setText(code[0]);
			}
			key.setText(code[1]);
			settings.accept("url", url.getText().trim());
			settings.accept("key", new String(key.getPassword()).trim());
			settings.accept("pose", pose.getSelectedItem());
		};
		button.addActionListener(e ->
		{
			saveBoxes.run();
			onClick.run();
		});
		add(button);
		add(new JLabel("Hide in backgrounds"));
		for (Hide h : Hide.values())
		{
			JCheckBox box = new JCheckBox(h.label, h.on(config));
			box.addActionListener(e -> settings.accept(h.key, box.isSelected()));
			add(box);
		}
		background.setToolTipText("Records 3 seconds of the game view without the things ticked above");
		background.addActionListener(e ->
		{
			saveBoxes.run();
			onBackground.run();
		});
		add(background);
		add(status);
	}

	/** Keeps the address, key and animation as they are in the panel now. Use on the Swing thread. */
	void saveBoxes()
	{
		saveBoxes.run();
	}

	void status(String text, boolean busy)
	{
		SwingUtilities.invokeLater(() ->
		{
			status.setText("<html>" + text + "</html>");
			status.setToolTipText(text);
			button.setEnabled(!busy);
			background.setEnabled(!busy);
		});
	}
}
