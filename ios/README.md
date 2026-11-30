# Hybrid Lab for iPhone

The iOS version of Hybrid Lab. It runs requests on Apple's on-device model or on
Gemini through Firebase AI Logic. Both are used through Apple's
`LanguageModelSession`. The app chooses between them, and shows the reason
whenever it falls back.

> **Status:** this code was written against Apple's documentation and the Firebase
> iOS SDK 13.2.0 source, but it hasn't been built or run yet.

Firebase iOS SDK 13.0.0 removed `HybridModel`, so samples that use it don't
compile with current versions. See
[Gemini through Apple's Foundation Models framework](https://firebase.google.com/docs/ai-logic/apple-foundation-models-framework/get-started).

## What you need

- A Mac with Apple silicon, running macOS Tahoe 26.6 or later
- Xcode 27, with the iOS platform installed
- An iPhone that
  [supports Apple Intelligence](https://support.apple.com/121115), running iOS 27
- An Apple Account and a Firebase project with AI Logic enabled

## 1. Prepare the iPhone

1. Update to iOS 27.
2. In Settings, turn on Apple Intelligence. The iPhone and Siri must use the same
   supported language, such as English. Wait for the model to download.

## 2. Create the Xcode project

1. Choose **File > New > Project > iOS > App**.
2. Set the product name to `HybridLab`, the interface to **SwiftUI**, and the
   language to **Swift**. Save the project inside this `ios/` folder.
3. In Finder, move all five files from `ios/Sources/` into
   `ios/HybridLab/HybridLab/`. Replace the two files that Xcode created.
4. Select the app target. Set **Minimum Deployments** to **iOS 27.0**.
5. Under **Signing & Capabilities**, choose your team and set the bundle
   identifier to `com.buildhybridai.lab`. If Xcode says the identifier is taken,
   choose another and use it in step 3 below.
6. Choose **File > Add Package Dependencies**, enter
   `https://github.com/firebase/firebase-ios-sdk`, and select version 13.2.0 or
   later. Add **FirebaseAILogic** and **FirebaseAppCheck** to the app target.

## 3. Connect Firebase

1. In the [Firebase console](https://console.firebase.google.com/), open your
   project and add an **iOS** app with the same bundle identifier.
2. Download `GoogleService-Info.plist` and put it in
   `ios/HybridLab/HybridLab/`. Git ignores this file.

## 4. Run on the iPhone

1. Connect the iPhone and select it as the run destination.
2. If asked, turn on **Developer Mode** on the iPhone under
   **Settings > Privacy & Security**.
3. Press **Run**. If the iPhone says the developer isn't trusted, trust your
   account under **Settings > General > VPN & Device Management**.

## 5. Register the App Check debug token

1. Tap **Only cloud**, then **Text**.
2. In the Xcode console, find the line containing `App Check debug token`.
3. In the Firebase console, go to **App Check > Apps**, open the iOS app's menu,
   choose **Manage debug tokens**, and add the token. Keep it private.

## 6. Prove it runs on the device

1. Tap **Only device**, then **Text**. The result should say `Ran: ON DEVICE`.
2. Turn on airplane mode and run it again.
3. With airplane mode still on, try **Image + text** and **Structured JSON**.
4. Turn airplane mode off, select **Prefer device**, and tap **Long input**. The
   result should show why the device failed and say `Ran: CLOUD`.

## How routing works

| Mode | Order tried |
|---|---|
| Prefer device | Device, then cloud |
| Only device | Device |
| Prefer cloud | Cloud, then device |
| Only cloud | Cloud |

The fallback happens after any error. This differs from the Android SDK, where
**Prefer cloud** uses the device only when the phone is offline. PDF files go only
to the cloud.
