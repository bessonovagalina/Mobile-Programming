# Forecast proxy

Android uses Retrofit to call this HTTPS server with a Firebase ID token. The server verifies the token and forwards only the daily or weekly personal horoscope route. The FreeAstroAPI key remains server-side. No actual key or service-account JSON belongs in Git.

## Deployment
1. Use a trusted Python hosting environment supporting HTTPS and environment variables. Set FIREBASE_PROJECT_ID to astralite-fc90f and FREEASTRO_API_KEY to your existing provider key.
2. Configure Firebase Admin application default credentials in that environment (for example an attached service account, or GOOGLE_APPLICATION_CREDENTIALS pointing to a privately mounted credential file). Grant only the permissions needed to verify tokens/check revocation.
3. Install requirements: pip install -r requirements.txt
4. Start: gunicorn --workers 1 --threads 4 --bind 0.0.0.0:$PORT app:app
5. Verify GET /health returns status ok; POST /forecast/daily without a token must return 401.
6. Put the deployed HTTPS origin in app/src/main/res/values/forecast_config.xml (only the public URL). Rebuild Android.

The prototype rate limiter is per process (20 requests/user/hour); deploy one worker/instance for the university demonstration, and use shared rate limits and provider quotas before a wider release. Do not log request bodies or tokens. Birth details are transmitted to the forecast provider only when fetching a forecast. A cached response stays in private Android storage; it is keyed by UID, birth input and date, bounded to 60 entries. Android does not transmit journal content. No real forecast is available until the proxy is configured. No hosting resource is provisioned by this commit.
