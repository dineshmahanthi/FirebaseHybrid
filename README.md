# Hybrid Lab

A test app for Firebase AI Logic hybrid inference. Each result shows whether it
ran **on the device** or **in the cloud**, and how long it took.

This page covers the Android app. For the iPhone version, see
[ios/README.md](ios/README.md).

| Test | What it checks |
|---|---|
| Text | A single text prompt |
| Streaming | Time to the first piece of text |
| Image + text | One image with a question |
| Structured JSON | Typed output from a `@Generable` Kotlin class |
| Long input | Routing for a prompt above the on-device token limit |
| PDF | Routing for a file type the on-device model doesn't support |

Each test can run with any of four routing modes: prefer device, only device,
prefer cloud, or only cloud.

On-device inference needs a
[supported phone](https://developers.google.com/ml-kit/genai#prompt-device).
On other phones, use a mode that can reach the cloud.

## Setup

You need JDK 17 or newer, the Android SDK, and a phone with Android 8.0
(API 26) or newer.

1. Create a project in the [Firebase console](https://console.firebase.google.com/).
2. Open **AI Logic**, click **Get started**, and choose **Gemini Developer API**.
3. Add an Android app with the package name `com.buildhybridai.lab`.
4. Download `google-services.json` into the `app/` folder. Git ignores this file.
5. Build and install:

   ```sh
   ./gradlew :app:assembleDebug
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

6. Register the App Check debug token. Open the app, tap **Text**, then search
   the log for the line containing `debug secret`:

   ```sh
   adb logcat -d | grep "debug secret"
   ```

   In PowerShell, use `adb logcat -d | Select-String "debug secret"`.

   In the Firebase console, go to **App Check > Apps**, open your app's menu,
   choose **Manage debug tokens**, and add the token. Keep it private.

## Optional: change the cloud model remotely

The app uses `gemini-3.5-flash-lite`. To use another model without rebuilding,
add a Remote Config parameter named `cloud_model_name`, publish it, and restart
the app.
