# Discord Avatar

A RuneLite plugin that turns your character into an animated picture and sends it to your Discord server.

One click makes three images:

- `full.gif`: your whole character, gently turning
- `head.gif`: an animated headshot
- `head.png`: a still headshot

They are posted by the [HotSpot67](https://github.com/Dovahnow/HotSpot67) bot and also saved in
`.runelite/discord-avatar/` in your home folder.

## Setup

You need JDK 11 or newer, and a HotSpot67 bot that has the `/avatar` command.

1. **Turn it on in Discord (administrator, once):** run `/hs_social avatar_channel` and pick a channel.
   Run it again without a channel to turn it off.
2. **Get your key:** run `/avatar`. Only you can see the reply. Running it again replaces the old key.
3. **Start RuneLite with the plugin:** run `./gradlew run` in this folder (Windows: `gradlew.bat run`).
   A Jagex account needs extra setup for this: see "Using Jagex Accounts" on the RuneLite wiki.
4. **Open the Discord Avatar panel** (blue circle in the sidebar), then paste your key.
   Keep the URL `http://localhost:8080/upload` if the bot runs on the same computer.
5. **Stand still** and press **Send to Discord**.

Treat your key like a password. Anyone who has it can post pictures as you.

### If the bot runs on another computer

The bot only accepts uploads from its own computer. Its owner has to put an HTTPS tunnel or reverse proxy in
front of it and share that address, for example `https://your-host/upload`. The plugin refuses to upload over
plain `http` to anything except this computer.

## Settings

| Setting | What it does |
|---|---|
| View angle | Turns the character. Try 195 if it faces away. |
| Sway degrees | How far the full body turns each way. 0 keeps it still. |
| Head framing | Lower zooms in closer on the head. |

## If something goes wrong

| The panel says | What to do |
|---|---|
| Timed out. Stand still and try again | Stop moving, fighting or skilling, then press the button again. |
| Images saved... To upload, set your key | The key is empty, or the URL is not `https` or this computer. |
| Upload failed | The bot is not running, avatar uploads are off, or the URL is wrong. |
| Bot returned 401 | The key is wrong or was replaced. Run `/avatar` again. |
| Bot returned 403 | You are not in the bot's Discord server. |
| Bot returned 429 | Wait 30 seconds between uploads. |
| Bot returned 502 or 503 | The bot is still starting, or it cannot post in the channel. |

## Development

- `./gradlew test` runs the tests.
- `ModelRenderer` draws the character, `GifWriter` picks the GIF colours and writes the file, and
  `DiscordAvatarPlugin` captures one idle animation loop and uploads the images.
- `bot/bot.py` is the original small standalone bot. HotSpot67 replaces it, so you do not need it. It uses `/link`
  instead of `/avatar`.
