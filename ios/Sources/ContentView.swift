import SwiftUI

struct ContentView: View {
  @State private var model = LabModel()
  @Environment(\.scenePhase) private var scenePhase

  private let columns = [GridItem(.flexible()), GridItem(.flexible())]

  var body: some View {
    @Bindable var model = model

    NavigationStack {
      ScrollView {
        VStack(alignment: .leading, spacing: 16) {
          statusCard

          Text("Routing").font(.headline)
          LazyVGrid(columns: columns, spacing: 8) {
            ForEach(RoutingMode.allCases) { mode in
              Button {
                model.mode = mode
              } label: {
                Label(mode.rawValue, systemImage: model.mode == mode ? "checkmark" : "circle")
                  .frame(maxWidth: .infinity)
              }
              .buttonStyle(.bordered)
              .tint(model.mode == mode ? .accentColor : .secondary)
            }
          }

          TextField(
            "Your own prompt (Text, Streaming, JSON)", text: $model.prompt, axis: .vertical
          )
          .textFieldStyle(.roundedBorder)

          LazyVGrid(columns: columns, spacing: 8) {
            ForEach(LabTest.allCases) { test in
              Button {
                model.run(test)
              } label: {
                Text(test.rawValue).frame(maxWidth: .infinity)
              }
              .buttonStyle(.borderedProminent)
              .disabled(!model.firebaseReady || model.isRunning)
            }
          }

          if model.isRunning {
            ProgressView().frame(maxWidth: .infinity)
          }

          ForEach(model.results) { result in
            ResultCard(result: result)
          }
        }
        .padding()
      }
      .scrollDismissesKeyboard(.interactively)
      .navigationTitle("Hybrid Lab")
    }
    .onAppear { model.refreshDeviceStatus() }
    // The user may turn on Apple Intelligence in Settings and come back.
    .onChange(of: scenePhase) { _, phase in
      if phase == .active { model.refreshDeviceStatus() }
    }
  }

  private var statusCard: some View {
    Card {
      Text("On-device model: \(model.deviceStatus)")
      if model.firebaseReady {
        Text("Cloud model: \(LabModel.cloudModelName)")
      } else {
        Text("Firebase isn't set up. Add GoogleService-Info.plist and run again.")
          .foregroundStyle(.red)
      }
      Button("Check again") { model.refreshDeviceStatus() }
    }
  }
}

private struct ResultCard: View {
  let result: LabResult

  var body: some View {
    Card {
      Text("\(result.test.rawValue) · \(result.mode.rawValue)").font(.subheadline.bold())
      Text(details).foregroundStyle(result.failed ? .red : .accentColor)
      if let reason = result.fallbackReason {
        Text(reason).font(.footnote).foregroundStyle(.orange)
      }
      if !result.output.isEmpty {
        Text(result.output).textSelection(.enabled)
      }
    }
  }

  private var details: String {
    var parts: [String] = []
    if result.failed {
      parts.append("FAILED")
    } else if let source = result.source {
      parts.append("Ran: \(source.rawValue)")
    } else {
      parts.append("Waiting")
    }
    if let firstTextMs = result.firstTextMs { parts.append("first text \(firstTextMs) ms") }
    if let totalMs = result.totalMs { parts.append("total \(totalMs) ms") }
    return parts.joined(separator: " · ")
  }
}

private struct Card<Content: View>: View {
  @ViewBuilder let content: Content

  var body: some View {
    VStack(alignment: .leading, spacing: 6) { content }
      .frame(maxWidth: .infinity, alignment: .leading)
      .padding(12)
      .background(.quaternary, in: RoundedRectangle(cornerRadius: 12))
  }
}
