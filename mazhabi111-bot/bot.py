import json
import os
from datetime import datetime
from pathlib import Path
from zoneinfo import ZoneInfo

import requests

API_BASE = "https://botapi.rubika.ir/v3"
TEHRAN = ZoneInfo("Asia/Tehran")


def load_posts():
    path = Path(__file__).with_name("content.json")
    with path.open(encoding="utf-8") as file:
        posts = json.load(file)
    if not isinstance(posts, list) or not posts:
        raise RuntimeError("content.json must contain a non-empty list")
    return posts


def send_message(token, chat_id, text):
    url = f"{API_BASE}/{token}/sendMessage"
    response = requests.post(
        url,
        json={"chat_id": chat_id, "text": text},
        timeout=30,
    )
    response.raise_for_status()
    payload = response.json()
    if payload.get("status") != "OK":
        raise RuntimeError(f"Rubika API returned an error: {payload}")
    return payload.get("data", {}).get("message_id")


def main():
    token = os.environ.get("RUBIKA_TOKEN", "").strip()
    chat_id = os.environ.get("RUBIKA_CHAT_ID", "").strip()
    if not token:
        raise RuntimeError("GitHub Actions secret RUBIKA_TOKEN is missing or empty.")
    if not chat_id:
        raise RuntimeError("GitHub Actions secret RUBIKA_CHAT_ID is missing or empty.")

    now = datetime.now(TEHRAN)
    slot = max(0, min(3, (now.hour - 8) // 4))
    posts = load_posts()
    day_index = now.timetuple().tm_yday - 1
    post = posts[(day_index * 4 + slot) % len(posts)]
    message_id = send_message(token, chat_id, post["text"])
    print(f"Published scheduled post. message_id={message_id or 'not returned'}")


if __name__ == "__main__":
    main()
