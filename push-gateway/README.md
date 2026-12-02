# Push gateway

Registers each 360Nav Browser install with LW Notifications so announcements can be broadcast to everyone.
It exists only so the LW API key stays on a server instead of inside the app.

    LWN_API_KEY=<project key> APP_KEY=<long random string> node server.mjs

Put it behind HTTPS (the app refuses anything else), then in the Android project's `local.properties`:

    PUSH_URL=https://your-gateway-host
    PUSH_KEY=<the same APP_KEY>

and put the Firebase `google-services.json` in `app/`. Upload the Firebase service account key to the LW project under Keys.

Send a broadcast from the LW dashboard (New campaign, topic `default`). The optional `url` on a campaign opens
in the browser when the notification is tapped.
