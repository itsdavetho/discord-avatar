package com.discordavatar;

import java.awt.GridLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.ui.PluginPanel;

class DiscordAvatarPanel extends PluginPanel
{
	private final JButton button = new JButton("Send to Discord");
	private final JButton background = new JButton("Capture background");
	private final JLabel status = new JLabel("Ready");

	DiscordAvatarPanel(DiscordAvatarConfig config, ConfigManager configManager, Runnable onClick, Runnable onBackground)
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
		add(new JLabel("<html>Sends your images and IP to this URL</html>"));
		button.addActionListener(e ->
		{
			// A code from /avatar can hold the address too
			String[] code = Signer.split(new String(key.getPassword()));
			if (code[0] != null)
			{
				url.setText(code[0]);
			}
			key.setText(code[1]);
			// Save what's in the boxes, then capture
			configManager.setConfiguration("discordavatar", "url", url.getText().trim());
			configManager.setConfiguration("discordavatar", "key", new String(key.getPassword()).trim());
			configManager.setConfiguration("discordavatar", "pose", (Pose) pose.getSelectedItem());
			onClick.run();
		});
		add(button);
		add(new JLabel("Hide in backgrounds"));
		for (Hide h : Hide.values())
		{
			JCheckBox box = new JCheckBox(h.label, h.on(config));
			box.addActionListener(e -> configManager.setConfiguration("discordavatar", h.key, box.isSelected()));
			add(box);
		}
		background.setToolTipText("Records 3 seconds of the game view without the things ticked above");
		background.addActionListener(e -> onBackground.run());
		add(background);
		add(status);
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
