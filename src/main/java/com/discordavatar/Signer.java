package com.discordavatar;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.List;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Proves an upload comes from the key's owner without sending the key. HotSpot67's hs67_avatar.py checks it. */
class Signer
{
	static String header(String key, long seconds, List<byte[]> files)
	{
		try
		{
			String secret = hex(sha256(utf8(key)));
			MessageDigest all = MessageDigest.getInstance("SHA-256");
			for (byte[] file : files)
			{
				all.update(sha256(file));
			}
			String listed = hex(all.digest());
			Mac mac = Mac.getInstance("HmacSHA256");
			mac.init(new SecretKeySpec(utf8(secret), "HmacSHA256"));
			String signature = hex(mac.doFinal(utf8("v1\n" + seconds + "\n" + listed)));
			return "HS67 " + hex(sha256(utf8(secret))) + ":" + seconds + ":" + listed + ":" + signature;
		}
		catch (GeneralSecurityException e)
		{
			throw new IllegalStateException(e);
		}
	}

	/**
	 * Splits a code from /avatar into {address, key}. The address is null when the code is only a key.
	 * Removes spaces, line breaks and Discord's | and ` marks, which are easily copied along and never part of a code.
	 */
	static String[] split(String code)
	{
		String text = code.replaceAll("[\\s\\p{Z}\\p{C}|`]", "");
		int hash = text.lastIndexOf('#');
		return hash < 0 ? new String[]{null, text} : new String[]{text.substring(0, hash), text.substring(hash + 1)};
	}

	private static byte[] utf8(String text)
	{
		return text.getBytes(StandardCharsets.UTF_8);
	}

	private static byte[] sha256(byte[] data) throws GeneralSecurityException
	{
		return MessageDigest.getInstance("SHA-256").digest(data);
	}

	private static String hex(byte[] data)
	{
		StringBuilder out = new StringBuilder();
		for (byte b : data)
		{
			out.append(String.format("%02x", b));
		}
		return out.toString();
	}
}
