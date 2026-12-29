package com.discordavatar;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import org.junit.Test;

public class SignerTest
{
	// The same values are in HotSpot67's test_avatar.py
	@Test
	public void matchesTheBot()
	{
		assertEquals("HS67 596a2409f7df87c13121bf1298def42a351bb6a2874072bad3fd64a227b29ee6:1700000000:11914c19a28a98c57d12f3cce6c32b7944784f4b4781a706c24eb1dc284e2856:e4057eb16c34af5b6e39d8d533be02ceb28d2a1ae9bd9f75563f7755c9bfe471",
			Signer.header("test-key", 1700000000L, Arrays.asList("one".getBytes(), "two".getBytes())));
	}

	@Test
	public void splitsCodes()
	{
		assertArrayEquals(new String[]{"http://1.2.3.4:8080/upload", "abc-_1"}, Signer.split(" http://1.2.3.4:8080/upload#abc-_1 "));
		assertArrayEquals(new String[]{null, "abc"}, Signer.split("abc"));
	}

	@Test
	public void cleansCopiedCodes()
	{
		String[] key = {null, "aB3-_xyz"};
		for (String copied : new String[]{"aB3- _xyz", " aB3-_xyz\n", "||`aB3-_xyz`||", "aB3-\r\n_xyz", "aB3-\u00a0_x\u200byz"})
		{
			assertArrayEquals(key, Signer.split(copied));
		}
		assertArrayEquals(new String[]{"http://1.2.3.4:8080/upload", "abc"}, Signer.split("||`http://1.2.3.4:8080/up load#a bc`||"));
		assertArrayEquals(new String[]{null, ""}, Signer.split("  "));
	}
}
