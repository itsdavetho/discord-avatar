package com.discordavatar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RecorderTest
{
	private static final int IDLE = 808, WALK = 819, CHOP = 879;
	private int copied;

	private Recorder.State step(Recorder r, int action, int actionFrame, int pose, int poseFrame)
	{
		return r.tick(action, actionFrame, pose, poseFrame, IDLE, () ->
		{
			copied++;
			Frame f = new Frame();
			f.delayMs = 100;
			return f;
		});
	}

	// Plays frames from..to-1, each for the given number of ticks, and returns the last state
	private Recorder.State play(Recorder r, int action, int pose, int from, int to, int ticks)
	{
		Recorder.State state = null;
		for (int frame = from; frame < to; frame++)
		{
			for (int t = 0; t < ticks; t++)
			{
				state = step(r, action, action == -1 ? 0 : frame, pose, action == -1 ? frame : 0);
			}
		}
		return state;
	}

	private void check(Recorder r, int count, int delay)
	{
		assertEquals(count, r.frames().size());
		for (Frame f : r.frames())
		{
			assertEquals(delay, f.delayMs);
		}
	}

	@Test
	public void standingRecordsOneWholeLoop()
	{
		Recorder r = new Recorder(Pose.IDLE);
		assertEquals(Recorder.State.WAITING, play(r, -1, IDLE, 3, 6, 5));
		assertEquals(Recorder.State.RECORDING, play(r, -1, IDLE, 0, 6, 5));
		assertEquals(Recorder.State.DONE, step(r, -1, 0, IDLE, 0));
		check(r, 6, 100);
	}

	@Test
	public void movingStartsStandingAgain()
	{
		Recorder r = new Recorder(Pose.IDLE);
		play(r, -1, IDLE, 3, 6, 5);
		play(r, -1, IDLE, 0, 3, 5);
		assertEquals(Recorder.State.WAITING, play(r, -1, WALK, 0, 4, 5));
		assertTrue(r.frames().isEmpty());
	}

	@Test
	public void emoteRecordsFromStartToEnd()
	{
		Recorder r = new Recorder(Pose.WAVE);
		assertTrue(r.wantsEmote(-1, IDLE, IDLE));
		assertFalse(r.wantsEmote(-1, WALK, IDLE));
		assertFalse(r.wantsEmote(CHOP, IDLE, IDLE));
		assertEquals(Recorder.State.RECORDING, play(r, Pose.WAVE.animation, IDLE, 0, 8, 4));
		assertFalse(r.wantsEmote(-1, IDLE, IDLE));
		assertEquals(Recorder.State.DONE, step(r, -1, 0, IDLE, 2));
		assertEquals(8, r.frames().size());
		assertEquals(80, r.frames().get(3).delayMs);
	}

	@Test
	public void liveWaitsForAnAction()
	{
		Recorder r = new Recorder(Pose.LIVE);
		assertEquals(Recorder.State.WAITING, play(r, -1, IDLE, 0, 6, 5));
		assertEquals(Recorder.State.RECORDING, play(r, CHOP, IDLE, 0, 5, 3));
		assertEquals(Recorder.State.DONE, step(r, CHOP, 0, IDLE, 0));
		check(r, 5, 60);
	}

	@Test
	public void liveSkipsHalfAnActionAlreadyRunning()
	{
		Recorder r = new Recorder(Pose.LIVE);
		assertEquals(Recorder.State.WAITING, play(r, CHOP, IDLE, 2, 5, 3));
		assertEquals(Recorder.State.RECORDING, play(r, CHOP, IDLE, 0, 5, 3));
		assertEquals(Recorder.State.DONE, step(r, CHOP, 0, IDLE, 0));
		check(r, 5, 60);
	}

	@Test
	public void liveRecordsWalking()
	{
		Recorder r = new Recorder(Pose.LIVE);
		play(r, -1, IDLE, 0, 2, 5);
		play(r, -1, WALK, 0, 4, 5);
		play(r, -1, WALK, 0, 4, 5);
		assertEquals(Recorder.State.DONE, step(r, -1, 0, WALK, 0));
		check(r, 4, 100);
	}

	@Test
	public void limits()
	{
		assertEquals(Recorder.State.TIMED_OUT, play(new Recorder(Pose.LIVE), -1, IDLE, 0, 501, 1));
		copied = 0;
		assertEquals(Recorder.State.DONE, play(new Recorder(Pose.DANCE), Pose.DANCE.animation, IDLE, 0, 600, 1));
		assertEquals(Recorder.MAX_TICKS, copied);
	}
}
