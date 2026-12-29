package com.discordavatar;

import net.runelite.api.gameval.AnimationID;

/** What the character does in the picture. Emotes only play on your own screen. */
public enum Pose
{
	IDLE("Standing", -1),
	LIVE("Whatever I'm doing", -1),
	WAVE("Wave", AnimationID.EMOTE_WAVE),
	LAUGH("Laugh", AnimationID.EMOTE_LAUGH),
	DANCE("Dance", AnimationID.EMOTE_DANCE),
	SPIN("Spin", AnimationID.EMOTE_DANCE_SPIN),
	HEADBANG("Headbang", AnimationID.EMOTE_DANCE_HEADBANG),
	JIG("Jig", AnimationID.EMOTE_DANCE_SCOTTISH),
	CHICKEN("Chicken dance", AnimationID.HUMAN_CHICKEN_DANCE),
	AIR_GUITAR("Air guitar", AnimationID.EMOTE_AIR_GUITAR),
	CHEER("Cheer", AnimationID.EMOTE_CHEER),
	CLAP("Clap", AnimationID.EMOTE_CLAP),
	JOY("Jump for joy", AnimationID.EMOTE_JUMP_WITH_JOY),
	BOW("Bow", AnimationID.EMOTE_BOW),
	SALUTE("Salute", AnimationID.EMOTE_FREMMENIK_SALUTE),
	KISS("Blow kiss", AnimationID.EMOTE_BLOW_KISS),
	BECKON("Beckon", AnimationID.EMOTE_BECKON),
	FLEX("Flex", AnimationID.EMOTE_FLEX),
	THINK("Think", AnimationID.EMOTE_THINK),
	SHRUG("Shrug", AnimationID.EMOTE_SHRUG),
	YAWN("Yawn", AnimationID.EMOTE_YAWN),
	ANGRY("Angry", AnimationID.EMOTE_ANGRY),
	CRY("Cry", AnimationID.EMOTE_CRY),
	PANIC("Panic", AnimationID.EMOTE_PANIC),
	RASPBERRY("Raspberry", AnimationID.EMOTE_YA_BOO_SUCKS);

	final String label;
	final int animation;

	Pose(String label, int animation)
	{
		this.label = label;
		this.animation = animation;
	}

	boolean emote()
	{
		return animation != -1;
	}

	@Override
	public String toString()
	{
		return label;
	}
}
