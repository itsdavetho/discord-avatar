package com.discordavatar;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Decides which game ticks to copy so the picture holds one whole animation. Fed once per client tick (20 ms). */
class Recorder
{
	enum State
	{
		WAITING, RECORDING, DONE, TIMED_OUT
	}

	static final int WAIT_TICKS = 500; // 10 seconds
	static final int MAX_TICKS = 400; // 8 seconds
	private static final int NONE = -1;

	private final Pose pose;
	private final List<Frame> frames = new ArrayList<>();
	private State state = State.WAITING;
	private boolean started, action;
	private int animation = NONE, last = NONE, held, waited, length;

	Recorder(Pose pose)
	{
		this.pose = pose;
	}

	List<Frame> frames()
	{
		return frames;
	}

	/** True when the plugin should start the emote: standing still and not in the middle of something. */
	boolean wantsEmote(int actionId, int poseId, int idleId)
	{
		return pose.emote() && state == State.WAITING && actionId == NONE && poseId == idleId;
	}

	/** actionId is an action or emote, or -1. poseId is standing, walking or running. */
	State tick(int actionId, int actionFrame, int poseId, int poseFrame, int idleId, Supplier<Frame> copy)
	{
		if (state == State.DONE || state == State.TIMED_OUT)
		{
			return state;
		}
		boolean isAction = actionId != NONE;
		boolean wanted;
		switch (pose)
		{
			case IDLE:
				wanted = !isAction && poseId == idleId;
				break;
			case LIVE:
				wanted = isAction || poseId != idleId;
				break;
			default:
				wanted = actionId == pose.animation;
		}
		int now = wanted ? (isAction ? actionId : poseId) : NONE;
		int frame = isAction ? actionFrame : poseFrame;

		if (now != animation || (wanted && isAction != action))
		{
			if (state == State.RECORDING && action && frames.size() > 1)
			{
				return finish(); // an action that plays once has ended
			}
			// A change we saw happen starts at the beginning. Anything already running has to come round first.
			boolean fresh = started && wanted && isAction || pose.emote() && wanted;
			frames.clear();
			held = length = 0;
			last = NONE;
			animation = now;
			action = isAction;
			state = fresh ? State.RECORDING : State.WAITING;
		}
		started = true;
		if (state == State.WAITING && ++waited > WAIT_TICKS)
		{
			return state = State.TIMED_OUT;
		}
		if (!wanted)
		{
			return state;
		}
		if (state == State.RECORDING && ++length > MAX_TICKS && frames.size() > 1)
		{
			return finish();
		}
		held++;
		if (frame == last)
		{
			return state;
		}
		boolean wrapped = last != NONE && frame < last;
		last = frame;
		if (!frames.isEmpty())
		{
			frames.get(frames.size() - 1).delayMs = held * 20;
		}
		held = 0;
		if (wrapped)
		{
			if (state == State.RECORDING)
			{
				return state = State.DONE;
			}
			state = State.RECORDING;
		}
		if (state == State.RECORDING)
		{
			Frame copied = copy.get();
			if (copied != null)
			{
				frames.add(copied);
			}
		}
		return state;
	}

	private State finish()
	{
		frames.get(frames.size() - 1).delayMs = Math.max(20, held * 20);
		return state = State.DONE;
	}
}
