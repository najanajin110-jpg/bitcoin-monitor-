import json
import os
from datetime import datetime
from pathlib import Path
from zoneinfo import ZoneInfo

import requests

API_BASE = "https://botapi.rubika.ir/v3"
TEHRAN = ZoneInfo("Asia/Tehran")


def api_call(token, method, data=None):
    url = f"{API_BASE}/{token}/{method}"
    response = requests.post(url, json=data or {}, timeout=30)
    response.raise_for_status()
    payload = response.json()
    if payload.get("status") != "OK":
        status = payload.get("status", "UNKNOWN")
        detail = payload.get("status_det") or payload.get("dev_message") or ""
        raise RuntimeError(f"Rubika {method} failed: {status} {detail}".strip())
    return payload.get("data", {})


def main():
    token = os.environ.get("DOA110_TOKEN", "").strip()
    chat_id = os.environ.get("DOA110_CHAT_ID", "").strip()
    if not token:
        raise RuntimeError("GitHub Actions secret DOA110_TOKEN is missing or empty.")
    if not chat_id:
        raise RuntimeError("GitHub Actions secret DOA110_CHAT_ID is missing or empty.")

    api_call(token, "getMe", {})
    api_call(token, "getChat", {"chat_id": chat_id})

    posts_path = Path(__file__).with_name("content.json")
    with posts_path.open(encoding="utf-8") as file:
        posts = json.load(file)
    if not isinstance(posts, list) or not posts:
        raise RuntimeError("content.json must contain a non-empty list.")

    now = datetime.now(TEHRAN)
    day_index = now.timetuple().tm_yday - 1
    post = posts[(day_index // 7 * 3 + {1: 0, 3: 1, 6: 2}.get(now.weekday(), 0)) % len(posts)]
    api_call(token, "sendMessage", {"chat_id": chat_id, "text": post["text"]})
    print("Published one devotional post to the second channel.")


if __name__ == "__main__":
    main()
