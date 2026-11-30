import FirebaseAppCheck
import FirebaseCore
import SwiftUI

@main
struct HybridLabApp: App {
  init() {
    // GoogleService-Info.plist isn't committed. Without it, the app shows a setup message
    // instead of crashing.
    guard Bundle.main.path(forResource: "GoogleService-Info", ofType: "plist") != nil else {
      return
    }

    // Firebase AI Logic requires App Check. The debug provider prints a token to the Xcode
    // console, which you register in the Firebase console. This must run before configure().
    #if DEBUG
      AppCheck.setAppCheckProviderFactory(AppCheckDebugProviderFactory())
    #endif
    FirebaseApp.configure()
  }

  var body: some Scene {
    WindowGroup {
      ContentView()
    }
  }
}
