# Discord Avatar

A RuneLite plugin that turns your character into an animated picture and sends it to your Discord server.

Pick an animation, then one click makes the pictures:

- `full.gif`: your whole character, gently turning
- `head.gif`: an animated headshot (Standing only)
- `head.png`: a still headshot (Standing only)

They are posted by the [HotSpot67](https://github.com/Dovahnow/HotSpot67) bot and also saved in
`.runelite/discord-avatar/` in your home folder.

## Setup

You need JDK 11 or newer, and a HotSpot67 bot that has the `/avatar` command.

1. **Turn it on in Discord (administrator, once):** run `/hs_social avatar_channel` and pick a channel.
   Run it again without a channel to turn it off.
2. **Get your key:** run `/avatar`. Only you can see the reply. Running it again replaces the old key.
3. **Start RuneLite with the plugin:** run `./gradlew run` in this folder (Windows: `gradlew.bat run`).
   A Jagex account needs extra setup for this: see "Using Jagex Accounts" on the RuneLite wiki.
4. **Open the Discord Avatar panel** (blue circle in the sidebar), then paste the code from `/avatar`
   into the key box. If the code holds an address, the URL box fills itself in when you press the button.
5. **Pick an animation**, then press **Send to Discord**:
   - **Standing**: stand still.
   - **An emote** such as Wave, Laugh or Dance: stand still, and your character does it. It only plays on your screen.
   - **Whatever I'm doing**: start chopping, fighting or walking within 10 seconds. One round of it is recorded,
     up to 8 seconds.

Treat your key like a password. Anyone who has it can post pictures as you.

### If the bot runs on another computer

The bot's host has to open uploads once:

1. Add `HS67_AVATAR_ADDRESS=http://your-public-address:8080` to the bot's `.env`.
2. Forward TCP port 8080 on the router to the bot's computer, and allow it in the firewall.
3. Restart the bot. Everyone then runs `/avatar` again and pastes the new code.

An `https` address from a tunnel or reverse proxy works too, and then no port has to be forwarded.

The plugin never sends your key. It signs each upload with it, and the bot checks the signature. Over plain `http`
your pictures and IP address can be seen on the way.

## Capture a background

**Capture background** records about 3 seconds of the game view for use behind the clan photo. Tick what to
hide in the panel: yourself, other players, NPCs, ground items, hitsplats and text above heads, the interface and other plugins' overlays. They disappear only on your screen,
and come back when it is done. If you keep the interface or players, their chat and names are in the picture.

1. Use resizable mode, stand somewhere nice and point the camera low and level.
2. Press the button and leave the camera alone until the preview opens.
3. In the preview, drag the **crop box** to choose what goes behind the photo, and change its size with the slider or
   mouse wheel. Untick **Crop box** to see the finished photo.
4. The Men and Women show where members will stand. Drag one to move them. Click one, then drag the square to resize
   or the dot to tilt, or use the mouse wheel (with Shift to tilt). Player 1 is the highest-ranking member: click a person and use the **Rank** slider to choose who gets that place. If you move nobody,
   the bot arranges everyone itself. If more members join than you placed, it puts them in the free spots.
5. Check that nothing is showing that should not be, then press **Send to bot**, **Only save** or
   **Retake**. Only administrators of the Discord server can send one.

Backgrounds are also saved in `.runelite/discord-avatar/backgrounds/`.

**Turn slowly** and the angle slider below the animation are in the panel. Without turning, the picture stays at that
angle. Try 195 if the character faces away.

## Settings

| Setting | What it does |
|---|---|
| Sway degrees | How far the full body turns each way. 0 keeps it still. |
| Head framing | Lower zooms in closer on the head. |

## If something goes wrong

| The panel says | What to do |
|---|---|
| Timed out. Stand still and try again | Stop moving, fighting or skilling, then press the button again. |
| Images saved... To upload, paste your code | The key is empty or the URL is not valid. |
| Timed out. Start doing something | Start an action or walk within 10 seconds of pressing the button. |
| Upload failed | The bot is not running, avatar uploads are off, or the URL is wrong. |
| Key not accepted | The key is wrong or was replaced, or the bot is an older version. Run `/avatar` again. |
| Your computer's clock is wrong | It is off by more than five minutes. Turn on automatic time. |
| Bot returned 502 or 503 | The bot is still starting, or it cannot post in the channel. |

## Development

- `./gradlew test` runs the tests.
- `ModelRenderer` draws the character, `GifWriter` picks the GIF colours and writes the file, `Signer`
  signs uploads, `Pose` lists the animations, `Recorder` decides which game ticks make up one whole animation, and
  `DiscordAvatarPlugin` copies the character and uploads the images.
- `bot/bot.py` is the original small standalone bot. HotSpot67 replaces it, so you do not need it. It uses `/link`
  instead of `/avatar`.
