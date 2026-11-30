# Notes for Claude Code

Read this first. It's for a new session, possibly on another computer, that has
none of the earlier conversations. Facts and status are as of **2026-11-30**.
Update this file when they change.

## Goal

An entry for the Firebase **#BuildHybridAI** hackathon: an app that runs AI on the
device and in the cloud. The contest pages are in `hackathoninfo/`.

The user's plan: **first prove the capabilities in working code, then shape them
into a use case that is valuable and worth marketing.** They need a working system
they can record. It must be a mobile app.

To submit, they need:

- a public repository with an open-source license, setup instructions and the
  value proposition, where the code actually calls Firebase AI Logic
- a text description, including how Firebase AI Logic is used
- a public YouTube video, no longer than 3 minutes, in English or with English
  subtitles

## How to work with the user

- **Commit after every code change** without asking. The user gave this permission.
- **Ask before pushing, merging or deleting branches.** On 2026-11-30 they asked
  once for the `hybrid-lab` branch to be pushed, merged into `main` and deleted.
  That wasn't permission for later pushes.
- They asked to set the deadline date aside.
- On a borrowed computer, check `git config user.name` and `user.email` before
  committing, so commits aren't made under the owner's name.
- A cloud command-line login already on a computer may belong to a different
  account. Check with the user before running cloud commands.

## Devices

| Device | Role |
|---|---|
| Windows laptop (about 8 GB RAM) | Builds the Android app. Can't run on-device models |
| Nothing Phone (3a) | Android testing. **No on-device AI**: AICore isn't installed |
| iPhone 16 | The planned on-device demo |
| MacBook Air M1 (a friend's) | Builds the iOS app |

## Status

### Android (`app/`, Kotlin and Jetpack Compose)

The `.kts` files are Android build scripts. Package: `com.buildhybridai.lab`.
Build with `./gradlew :app:assembleDebug`. It needs `app/google-services.json`.
Setup is in `README.md`.

Results on the Nothing Phone (3a):

| Mode | Result |
|---|---|
| Prefer device | All 6 tests passed through the cloud fallback, 1.8 to 3.7 s, one run each |
| Only cloud, Prefer cloud | Text passed. Other tests weren't run |
| Only device | All 6 failed with `FirebaseAIOnDeviceNotAvailableException` |

Not tested: airplane mode, changing the model through Remote Config, and anything
on-device.

### iOS (`ios/`, Swift and SwiftUI)

The source is in `ios/Sources/`. **It has never been compiled or run.** It was
written on Windows against Apple's documentation and the Firebase iOS SDK 13.2.0
source. There's no Xcode project yet. `ios/README.md` explains how to create it.

## Next steps

1. Check versions. The Mac needs macOS 26.6 or later (`sw_vers`) and Xcode 27
   (`xcodebuild -version`). The iPhone needs iOS 27 with Apple Intelligence on.
2. Create the Xcode project by following `ios/README.md`. Fix build errors. To
   check compilation from the terminal:

   ```sh
   xcodebuild -project ios/HybridLab/HybridLab.xcodeproj -scheme HybridLab \
     -destination 'generic/platform=iOS' CODE_SIGNING_ALLOWED=NO build
   ```

   Commit the Xcode project once it builds, and update `ios/README.md` to match.
3. In Firebase, add the iOS app, download `GoogleService-Info.plist`, and register
   the iPhone's App Check debug token.
4. **Prove on-device AI:** in airplane mode, use **Only device** for Text, then
   Streaming, Image + text and Structured JSON. Then reconnect and use **Prefer
   device** with Long input to show the fallback. Record the real results here.
5. Add a test for **a photo with structured output**. No current test combines
   them, and the proposed use case depends on it.
6. Choose the use case. The proposal is a **field repair reporter**: a
   technician's note or photo becomes a work order, offline when possible, and PDF
   reports go to the cloud. **The user hasn't agreed to it yet.** The need for
   offline use is an assumption that needs a real example.
7. Before submitting: add a `LICENSE` file, put the value proposition in
   `README.md`, write the text description and record the video. The Android and
   iOS apps together would count as multi-platform.

## Checked facts

These products change quickly, so check again before relying on them. Adding
`.md.txt` to a `firebase.google.com/docs` URL returns the page as plain text.

### iOS

- Firebase iOS SDK **13.0.0 removed `HybridModel`**, `GenerativeModelSession` and
  Firebase's `SystemLanguageModel`. The Firebase page `ai-logic/hybrid/ios` is
  out of date. Don't write code from it.
- The current route is Apple's `LanguageModelSession`, with either Apple's
  `SystemLanguageModel.default` or `firebaseAI.geminiLanguageModel(name:)`. It
  needs iOS 27 and Xcode 27, and Firebase's part is a public preview. See
  `ai-logic/apple-foundation-models-framework/get-started`.
- This route has no automatic fallback. The routing is in
  `ios/Sources/LabModel.swift`.
- Apple documents image input for its on-device model from iOS 27.
- The 13.2.0 Gemini adapter rejects PDF data, although Firebase's guide mentions
  PDFs. The app sends PDFs with `generativeModel` and `InlineDataPart`.

### Android

- On-device AI works only on
  [listed devices](https://developers.google.com/ml-kit/genai#prompt-device).
- On-device requests support single-turn text, one image and structured output
  from `@Generable` classes, under 4,000 tokens.
- `PREFER_IN_CLOUD` uses the device only when the phone is offline.
- Flutter's `firebase_ai` changelog showed no on-device support, which is why the
  app is native.

### Firebase

- The cloud model is `gemini-3.5-flash-lite`. Don't use Gemini 1.x or 2.x names.
- App Check is required. Both apps use the debug provider and limited-use tokens.
  Each new app installation can create a new debug token to register.
- `APINotConfiguredException` on Android meant AI Logic wasn't set up. The fix was
  **AI Logic > Get started** with the Gemini Developer API in the console.

## Accounts and secrets

- **This repository is public.** Never commit `google-services.json`,
  `GoogleService-Info.plist` or App Check debug tokens. The two config files are
  ignored by Git and don't travel with a clone. Download them from the Firebase
  console.
- The contest Google account lasts 4 days from when it's issued. It arrived around
  2026-11-28, so assume it ends 2026-12-01. Don't enable billing on it. If it has
  expired, a new Firebase project needs new config files and debug tokens. The
  code doesn't change.
