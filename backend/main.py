import os
import shutil
import sqlite3
import tempfile
import threading
import time
from pathlib import Path

import yt_dlp
from fastapi import BackgroundTasks, FastAPI, HTTPException, Request
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import FileResponse
from fastapi.staticfiles import StaticFiles
from pydantic import BaseModel
from yt_dlp.utils import match_filter_func

BASE = Path(__file__).resolve().parent
FRONTEND = BASE.parent / "frontend"
DB_PATH = BASE / "subscribers.db"

# ---- Limits (change these to suit your server) ----
MAX_PARALLEL = 2              # downloads at the same time
MAX_PER_HOUR = 15             # downloads per visitor per hour
MAX_FILE_MB = 500             # biggest file allowed
MAX_DURATION_SEC = 3600       # longest video allowed (1 hour)

app = FastAPI(title="BlackWhole API")

# The page and API share one address in production, so CORS is only needed
# while testing with Live Server. Add your site here if you ever split them.
origins = ["http://127.0.0.1:5500", "http://localhost:5500"]
if os.getenv("BW_ORIGIN"):
    origins.append(os.environ["BW_ORIGIN"])
app.add_middleware(CORSMiddleware, allow_origins=origins,
                   allow_methods=["*"], allow_headers=["*"])

slots = threading.BoundedSemaphore(MAX_PARALLEL)
hits: dict[str, list[float]] = {}
hits_lock = threading.Lock()


def visitor(request: Request) -> str:
    forwarded = request.headers.get("x-forwarded-for")
    return forwarded.split(",")[0].strip() if forwarded else request.client.host


def check_rate(ip: str):
    now = time.time()
    with hits_lock:
        recent = [t for t in hits.get(ip, []) if now - t < 3600]
        if len(recent) >= MAX_PER_HOUR:
            raise HTTPException(429, "Too many downloads. Try again in a while.")
        recent.append(now)
        hits[ip] = recent


def db():
    con = sqlite3.connect(DB_PATH)
    con.execute("""CREATE TABLE IF NOT EXISTS subscribers (
        email TEXT PRIMARY KEY, name TEXT, subscribed INTEGER, created REAL)""")
    return con


class DownloadRequest(BaseModel):
    url: str
    format: str = "mp4"      # mp4, mp3 or webm
    quality: str = "best"    # best, 1080, 720, 480, 360 or 240


class JoinRequest(BaseModel):
    email: str
    name: str = ""
    subscribe: bool = True


def build_options(fmt: str, quality: str, folder: str) -> dict:
    height = "" if quality == "best" else f"[height<={int(quality)}]"
    opts = {
        "outtmpl": os.path.join(folder, "%(title).80s.%(ext)s"),
        "restrictfilenames": True,
        "noplaylist": True,
        "quiet": True,
        "no_warnings": True,
        "max_filesize": MAX_FILE_MB * 1024 * 1024,
        "match_filter": match_filter_func(f"duration <=? {MAX_DURATION_SEC} & !is_live"),
    }
    if fmt == "mp3":
        opts["format"] = "bestaudio/best"
        opts["postprocessors"] = [{"key": "FFmpegExtractAudio",
                                   "preferredcodec": "mp3",
                                   "preferredquality": "192"}]
    elif fmt == "webm":
        opts["format"] = f"bestvideo{height}[ext=webm]+bestaudio[ext=webm]/best{height}"
        opts["merge_output_format"] = "webm"
    else:
        opts["format"] = f"bestvideo{height}[ext=mp4]+bestaudio[ext=m4a]/best{height}[ext=mp4]/best"
        opts["merge_output_format"] = "mp4"
    return opts


@app.get("/health")
def health():
    return {"status": "BlackWhole is hungry"}


@app.post("/subscribe")
def subscribe(req: JoinRequest, request: Request):
    check_rate("join:" + visitor(request))
    email = req.email.strip().lower()
    if "@" not in email or "." not in email.split("@")[-1] or len(email) > 254:
        raise HTTPException(400, "Enter a valid email address")
    con = db()
    con.execute("INSERT OR REPLACE INTO subscribers VALUES (?, ?, ?, ?)",
                (email, req.name.strip()[:100], int(req.subscribe), time.time()))
    con.commit()
    con.close()
    return {"ok": True}


@app.post("/download")
def download(req: DownloadRequest, request: Request, background: BackgroundTasks):
    if not req.url.startswith(("http://", "https://")):
        raise HTTPException(400, "Invalid link")
    if req.format not in ("mp4", "mp3", "webm"):
        raise HTTPException(400, "Unsupported format")
    if req.quality != "best" and not req.quality.isdigit():
        raise HTTPException(400, "Invalid quality")

    check_rate(visitor(request))
    if not slots.acquire(blocking=False):
        raise HTTPException(429, "BlackWhole is busy. Try again in a minute.")

    folder = tempfile.mkdtemp(prefix="bw_")
    try:
        with yt_dlp.YoutubeDL(build_options(req.format, req.quality, folder)) as ydl:
            ydl.download([req.url])
    except Exception as e:
        print("BlackWhole error:", e)
        shutil.rmtree(folder, ignore_errors=True)
        raise HTTPException(400, "Could not download this link")
    finally:
        slots.release()

    files = os.listdir(folder)
    if not files:
        shutil.rmtree(folder, ignore_errors=True)
        raise HTTPException(400, "This video cannot be downloaded (too long, live or too large)")

    path = os.path.join(folder, files[0])
    background.add_task(shutil.rmtree, folder, True)
    return FileResponse(path, filename=files[0], media_type="application/octet-stream")


# Serves your page. Keep this last so it does not swallow the routes above.
app.mount("/", StaticFiles(directory=str(FRONTEND), html=True), name="site")