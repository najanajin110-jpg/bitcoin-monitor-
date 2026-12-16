import os
import requests

token = os.environ.get("DOA110_TOKEN", "").strip()
if not token:
    raise SystemExit("DOA110_TOKEN is missing")

url = f"https://botapi.rubika.ir/v3/{token}/getUpdates"
response = requests.post(url, json={"limit": 20}, timeout=30)
response.raise_for_status()
payload = response.json()

if payload.get("status") != "OK":
    raise SystemExit(f"getUpdates failed: {payload.get('status')}")

data = payload.get("data") or {}
updates = data.get("updates") or []

print(f"Updates received: {len(updates)}")
for index, update in enumerate(updates, 1):
    if not isinstance(update, dict):
        continue
    chat_id = update.get("chat_id")
    new_message = update.get("new_message") or {}
    if not chat_id and isinstance(new_message, dict):
        chat_id = new_message.get("chat_id")
    print(f"Update {index}: type={update.get('type', 'unknown')}, chat_id={chat_id or 'not provided'}")
