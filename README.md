# Gold Rate Chennai (Android)

Home-screen widget and app showing the Chennai 22K gold price per gram.

- **Widget:** 22K / 1 g, change vs yesterday, 30-day graph in the background. Tap it to open the app.
- **App:** 22K and 24K (1 g and 10 g) for today, yesterday, 1 week ago and 1 month ago; 1W / 1M / 3M / 1Y graph (touch it to see a day's prices); price alert.
- **Background:** refreshes about every 30 minutes. The alert notifies you even when the app is closed.
- **Data:** today's rate from goodreturns.in, past days from livechennai.com monthly history.

No third-party libraries; only the Android framework. Min Android 8.0.

## Getting the APK (built by GitHub)

1. Push this folder to a **private** repository on your personal GitHub account.
2. Open the repository → **Actions** → **Build APK**. A build starts on every push (or press **Run workflow**).
3. When it finishes (about 3–5 minutes), open the run and download **GoldRate-apk** under *Artifacts*. It is a zip containing `app-debug.apk`.
4. Copy `app-debug.apk` to your phone and open it. Allow **Install unknown apps** when asked. Play Protect may warn because the app is not from the Play Store.
5. Open the app once (allow notifications), then add the widget: long-press the home screen → **Widgets** → **Gold Rate Chennai**.

To update the app later, install the new APK over the old one; saved history and the alert are kept.
