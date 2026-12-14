"""Authenticated, fixed-route proxy. Never expose the upstream API key to Android."""
import os
import time
from collections import defaultdict, deque
from threading import Lock
import firebase_admin
from firebase_admin import auth
from flask import Flask, request, jsonify
import requests

app = Flask(__name__)
app.config["MAX_CONTENT_LENGTH"] = 8192
firebase_admin.initialize_app(options={"projectId": os.environ["FIREBASE_PROJECT_ID"]})
UPSTREAM = "https://api.freeastroapi.com/api/v3/horoscope"
KEY = os.environ["FREEASTRO_API_KEY"]
limits = defaultdict(deque)
lock = Lock()

def permitted(uid):
    now = time.monotonic()
    with lock:
        # Local per-worker limit; use a shared durable limiter in a multi-instance production deployment.
        expired = [k for k, q in limits.items() if not q or now - q[-1] >= 3600]
        for k in expired:
            del limits[k]
        q = limits[uid]
        while q and now - q[0] >= 3600:
            q.popleft()
        if len(q) >= 20:
            return False
        q.append(now)
        return True

@app.get("/health")
def health():
    return jsonify(status="ok")

@app.post("/forecast/<period>")
def forecast(period):
    if period not in ("daily", "weekly"):
        return jsonify(error="Unknown period"), 404
    authorization = request.headers.get("Authorization", "")
    if not authorization.startswith("Bearer "):
        return jsonify(error="Authentication required"), 401
    try:
        claims = auth.verify_id_token(authorization[7:], check_revoked=True)
    except Exception:
        return jsonify(error="Invalid authentication"), 401
    payload = request.get_json(silent=True)
    date_field = "date" if period == "daily" else "week_start"
    if not isinstance(payload, dict) or not isinstance(payload.get("birth"), dict) or not isinstance(payload.get(date_field), str):
        return jsonify(error="Invalid forecast request"), 400
    birth = payload["birth"]
    required = ("year", "month", "day", "hour", "minute", "city", "lat", "lng", "tz_str", "time_known")
    if any(k not in birth for k in required):
        return jsonify(error="Incomplete birth data"), 400
    if not permitted(claims["uid"]):
        return jsonify(error="Forecast request limit reached"), 429
    safe_payload = {"birth": {k: birth[k] for k in required}, date_field: payload[date_field], "include_interpretation_blocks": True}
    try:
        response = requests.post(f"{UPSTREAM}/{period}/personal", json=safe_payload,
                                 headers={"x-api-key": KEY}, timeout=(10, 35), allow_redirects=False)
        if not response.ok:
            return jsonify(error="Forecast provider unavailable"), 502
        data = response.json()
        if not isinstance(data, dict):
            return jsonify(error="Invalid provider response"), 502
        return jsonify(data)
    except (requests.RequestException, ValueError):
        return jsonify(error="Forecast provider unavailable"), 502
