# AstraLite forecast proxy

The Flask service exposes a fixed HTTPS API for personalized daily and weekly forecasts. It verifies Firebase ID tokens using Firebase Admin SDK and sends requests to FreeAstroAPI with a server-only API key. The Android application never receives that key.

## Existing deployment

Public origin: https://astralite-api.onrender.com

Health endpoint: https://astralite-api.onrender.com/health

The existing deployment is configured for Firebase project `astralite-fc90f`. A client with a different Firebase project must use its own corresponding proxy configuration.

## Deploy on Render

1. Create a Python Web Service from the `endterm` branch of this repository. Set **Root Directory** to `Endterm/server`.
2. Set **Build Command** to `pip install -r requirements.txt`.
3. Set **Start Command** to `gunicorn --workers 1 --threads 4 --bind 0.0.0.0:$PORT app:app`.
4. Configure these environment variables privately:

   | Variable | Description |
   | --- | --- |
   | `FIREBASE_PROJECT_ID` | Firebase project used by the Android client |
   | `FREEASTRO_API_KEY` | Your FreeAstroAPI key |
   | `GOOGLE_APPLICATION_CREDENTIALS` | Path to a privately mounted Firebase Admin credential JSON, e.g. `/etc/secrets/firebase-admin.json` |

   In Firebase Console, obtain a service-account credential authorized to verify ID tokens and check revocation. Upload it as a Render Secret File named `firebase-admin.json` (not to GitHub). A trusted hosting environment with an attached authorized service account can instead use Application Default Credentials.

5. Deploy. Set the public HTTPS origin in Android's `app/src/main/res/values/forecast_config.xml` and rebuild. The Firebase Android configuration must belong to the same Firebase project specified in the server.

## Endpoints

| Method and route | Purpose |
| --- | --- |
| GET /health | Public service health check; returns `{"status":"ok"}` |
| POST /forecast/daily | Authenticated daily personalized forecast |
| POST /forecast/weekly | Authenticated weekly personalized forecast |

Forecast calls require `Authorization: Bearer <Firebase ID token>` and a JSON request containing a `birth` object (year, month, day, hour, minute, city, lat, lng, tz_str, time_known) plus `date` for daily or `week_start` for weekly forecasts. The proxy forwards the supported fields and requests interpretation blocks. The provider response is returned as JSON.

The proxy rejects missing or invalid authentication (401), malformed inputs (400), unsupported periods (404), too many requests (429), and unavailable or invalid provider responses (502).

For a basic deployment check, request `/health` and confirm it returns status ok. POST to `/forecast/daily` without a token should return 401. A valid forecast request can be tested directly through the configured Android app after registering and saving birth details.

The prototype rate limiter allows up to 20 requests per verified UID per hour in one process. It is in memory and resets upon process restart; external API quotas remain separate. Deploy one worker/instance for the university demonstration and use shared durable rate limits before production. Never log request bodies or tokens or commit credentials. The server does not store journal data.
