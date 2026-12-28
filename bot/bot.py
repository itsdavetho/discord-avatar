"""Discord bot + upload endpoint. pip install discord.py aiohttp
Set DISCORD_TOKEN and CHANNEL_ID, then: python bot.py"""
import io, json, os, secrets, time
import discord
from aiohttp import web

CHANNEL_ID = int(os.environ["CHANNEL_ID"])
PORT = int(os.environ.get("PORT", 8080))
KEY_FILE = "keys.json"
keys = json.load(open(KEY_FILE)) if os.path.exists(KEY_FILE) else {}  # key -> user id
last_upload = {}

class Bot(discord.Client):
    def __init__(self):
        super().__init__(intents=discord.Intents.default())
        self.tree = discord.app_commands.CommandTree(self)

    async def setup_hook(self):
        app = web.Application(client_max_size=4 * 1024 * 1024)
        app.router.add_post("/upload", upload)
        runner = web.AppRunner(app)
        await runner.setup()
        await web.TCPSite(runner, "127.0.0.1", PORT).start()  # put an HTTPS tunnel/proxy in front
        await self.tree.sync()

bot = Bot()

@bot.tree.command(description="Get your personal key for the RuneLite plugin")
@discord.app_commands.guild_only()
async def link(interaction: discord.Interaction):
    for old in [k for k, v in keys.items() if v == interaction.user.id]:
        del keys[old]
    key = secrets.token_urlsafe(24)
    keys[key] = interaction.user.id
    with open(KEY_FILE, "w") as f:
        json.dump(keys, f)
    await interaction.response.send_message(f"Paste into the plugin: `{key}`", ephemeral=True)

async def upload(request):
    user_id = keys.get(request.headers.get("Authorization", "").removeprefix("Bearer "))
    if user_id is None:
        return web.Response(status=401)
    if time.time() - last_upload.get(user_id, 0) < 30:
        return web.Response(status=429)
    files = []
    for part in (await request.post()).getall("file", [])[:3]:
        if not hasattr(part, "file"):
            return web.Response(status=400)
        content = part.file.read()
        if content.startswith((b"GIF87a", b"GIF89a")):
            ext = "gif"
        elif content.startswith(b"\x89PNG"):
            ext = "png"
        else:
            return web.Response(status=415)
        name = os.path.splitext(os.path.basename(part.filename))[0]
        name = name if name in ("full", "head") else "avatar"
        files.append(discord.File(io.BytesIO(content), f"{name}.{ext}"))
    if not files:
        return web.Response(status=400)
    await bot.wait_until_ready()
    channel = bot.get_channel(CHANNEL_ID) or await bot.fetch_channel(CHANNEL_ID)
    await channel.send(f"<@{user_id}>'s character", files=files)
    last_upload[user_id] = time.time()
    return web.Response(text="ok")

bot.run(os.environ["DISCORD_TOKEN"])
