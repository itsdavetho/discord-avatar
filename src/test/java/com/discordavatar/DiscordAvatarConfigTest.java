package com.discordavatar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JPasswordField;
import org.junit.Test;

public class DiscordAvatarConfigTest
{
	// RuneLite reads settings through a generated class in another package
	private static DiscordAvatarConfig config()
	{
		return (DiscordAvatarConfig) Proxy.newProxyInstance(DiscordAvatarConfig.class.getClassLoader(),
			new Class<?>[]{DiscordAvatarConfig.class},
			(proxy, method, args) -> method.getReturnType() == Pose.class ? Pose.WAVE
				: method.getReturnType() == int.class ? (Object) 1 : method.getReturnType() == boolean.class ? (Object) !method.getName().equals("hideNpcs") : "text");
	}

	@Test
	public void settingsCanBeReadByRuneLite()
	{
		assertEquals(Pose.WAVE, config().pose());
		for (Method m : DiscordAvatarConfig.class.getDeclaredMethods())
		{
			Class<?> type = m.getReturnType();
			assertTrue(m.getName(), type.isPrimitive() || Modifier.isPublic(type.getModifiers()));
		}
	}

	@Test
	public void bothButtonsKeepTheKeyInTheBoxFirst()
	{
		for (String name : new String[]{"Send to Discord", "Capture background"})
		{
			List<String> happened = new ArrayList<>();
			DiscordAvatarPanel panel = new DiscordAvatarPanel(config(), (key, value) -> happened.add(key + "=" + value),
				() -> happened.add("run"), () -> happened.add("run"));
			for (java.awt.Component c : panel.getComponents())
			{
				if (c instanceof JPasswordField)
				{
					((JPasswordField) c).setText("new- key");
				}
			}
			for (java.awt.Component c : panel.getComponents())
			{
				if (c instanceof JButton && name.equals(((JButton) c).getText()))
				{
					((JButton) c).doClick();
				}
			}
			assertEquals(name, Arrays.asList("url=text", "key=new-key", "pose=Wave", "run"), happened);
		}
	}

	@Test
	public void panelOpensWithTheSavedAnimation()
	{
		DiscordAvatarPanel panel = new DiscordAvatarPanel(config(), null, () -> { }, () -> { });
		boolean found = false;
		StringBuilder boxes = new StringBuilder();
		for (java.awt.Component c : panel.getComponents())
		{
			if (c instanceof JCheckBox)
			{
				boxes.append(((JCheckBox) c).isSelected() ? 'x' : '-');
			}
			if (c instanceof JComboBox)
			{
				found = true;
				assertEquals(Pose.WAVE, ((JComboBox<?>) c).getSelectedItem());
			}
		}
		assertTrue(found);
		assertEquals("xxx-xxxx", boxes.toString());
	}
}
