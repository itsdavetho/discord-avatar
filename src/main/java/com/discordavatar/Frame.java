package com.discordavatar;

/** A copy of the model for one animation frame (the game reuses its own arrays). */
class Frame
{
	float[] x, y, z;
	int[] a, b, c, color1, color2, color3;
	byte[] alpha;
	byte[] priority, bias; // which face is on top when two share a surface; may be null
	short[] texture;
	int[] textureRgb; // per face, used only where texture != -1
	int delayMs;
}
