import FirebaseAILogic
import FirebaseCore
import Foundation
import FoundationModels
import Observation

enum Source: String {
  case device = "ON DEVICE"
  case cloud = "CLOUD"
}

enum RoutingMode: String, CaseIterable, Identifiable {
  case preferDevice = "Prefer device"
  case onlyDevice = "Only device"
  case preferCloud = "Prefer cloud"
  case onlyCloud = "Only cloud"

  var id: Self { self }

  /// The models to try, in order. A later entry is the fallback for an earlier one.
  var order: [Source] {
    switch self {
    case .preferDevice: [.device, .cloud]
    case .onlyDevice: [.device]
    case .preferCloud: [.cloud, .device]
    case .onlyCloud: [.cloud]
    }
  }
}

enum LabTest: String, CaseIterable, Identifiable {
  case text = "Text"
  case stream = "Streaming"
  case image = "Image + text"
  case json = "Structured JSON"
  case long = "Long input"
  case pdf = "PDF"

  var id: Self { self }
}

struct LabResult: Identifiable {
  let id = UUID()
  let test: LabTest
  let mode: RoutingMode
  var source: Source?
  var output = ""
  /// Why the first choice wasn't used.
  var fallbackReason: String?
  var firstTextMs: Int?
  var totalMs: Int?
  var failed = false
}

struct RouteError: Error, CustomStringConvertible {
  let description: String
}

/// Runs each test and decides whether it goes to Apple's on-device model or to Gemini in the
/// cloud through Firebase AI Logic. Both are used through `LanguageModelSession`.
@MainActor
@Observable
final class LabModel {
  static let cloudModelName = "gemini-3.5-flash-lite"

  let firebaseReady = FirebaseApp.app() != nil
  var mode = RoutingMode.preferDevice
  var prompt = ""
  private(set) var results: [LabResult] = []
  private(set) var isRunning = false
  private(set) var deviceStatus = "Not checked"

  private var firebaseAI: FirebaseAI {
    FirebaseAI.firebaseAI(backend: .googleAI(), useLimitedUseAppCheckTokens: true)
  }

  func refreshDeviceStatus() {
    let model = SystemLanguageModel.default
    switch model.availability {
    case .available:
      deviceStatus = "Available (context: \(model.contextSize) tokens)"
    case .unavailable(.deviceNotEligible):
      deviceStatus = "This device isn't eligible"
    case .unavailable(.appleIntelligenceNotEnabled):
      deviceStatus = "Turn on Apple Intelligence in Settings"
    case .unavailable(.modelNotReady):
      deviceStatus = "Model not ready. It may still be downloading"
    case .unavailable(let reason):
      deviceStatus = "Unavailable: \(reason)"
    }
  }

  func run(_ test: LabTest) {
    guard firebaseReady, !isRunning else { return }
    isRunning = true

    let pending = LabResult(test: test, mode: mode)
    results.insert(pending, at: 0)
    let id = pending.id
    let order = pending.mode.order
    let customPrompt = prompt

    Task {
      let start = ContinuousClock.now
      var failures: [String] = []
      var succeeded = false

      for source in order {
        // Discard any partial text left by a model that failed partway through.
        update(id) {
          $0.output = ""
          $0.source = nil
          $0.firstTextMs = nil
        }
        do {
          try checkSupport(for: test, on: source)
          let output = try await perform(
            test, on: source, customPrompt: customPrompt, id: id, start: start)
          update(id) {
            $0.output = output
            $0.source = source
            $0.fallbackReason = failures.isEmpty ? nil : failures.joined(separator: "\n")
          }
          succeeded = true
          break
        } catch {
          failures.append("\(source.rawValue) failed: \(String(describing: error))")
        }
      }

      update(id) {
        $0.totalMs = Self.milliseconds(since: start)
        if !succeeded {
          $0.failed = true
          $0.output = failures.joined(separator: "\n")
        }
      }
      log(id)
      isRunning = false
    }
  }

  private func checkSupport(for test: LabTest, on source: Source) throws {
    guard source == .device else { return }
    if test == .pdf {
      throw RouteError(description: "This app sends PDF files only to the cloud.")
    }
    guard case .available = SystemLanguageModel.default.availability else {
      refreshDeviceStatus()
      throw RouteError(description: "On-device model: \(deviceStatus)")
    }
  }

  /// A new session for every request keeps each test single-turn.
  private func makeSession(_ source: Source) -> LanguageModelSession {
    switch source {
    case .device:
      LanguageModelSession(model: SystemLanguageModel.default)
    case .cloud:
      LanguageModelSession(model: firebaseAI.geminiLanguageModel(name: Self.cloudModelName))
    }
  }

  private func perform(
    _ test: LabTest,
    on source: Source,
    customPrompt: String,
    id: UUID,
    start: ContinuousClock.Instant
  ) async throws -> String {
    let userPrompt = customPrompt.isEmpty ? TestInputs.shortText : customPrompt

    switch test {
    case .text:
      let session = makeSession(source)
      return try await session.respond(to: userPrompt).content

    case .stream:
      let session = makeSession(source)
      var latest = ""
      for try await snapshot in session.streamResponse(to: userPrompt) {
        // Each snapshot holds all the text generated so far.
        latest = snapshot.content
        update(id) {
          $0.output = latest
          $0.source = source
          if $0.firstTextMs == nil { $0.firstTextMs = Self.milliseconds(since: start) }
        }
      }
      return latest

    case .image:
      let receipt = try TestInputs.receiptImage()
      let session = makeSession(source)
      let response = try await session.respond {
        "What is the shop name and the total on this receipt?"
        Attachment(receipt)
      }
      return response.content

    case .json:
      let message = customPrompt.isEmpty ? TestInputs.messageWithTasks : customPrompt
      let session = makeSession(source)
      let response = try await session.respond(
        to: "Extract the tasks from this message:\n\(message)",
        generating: TaskList.self
      )
      return response.content.tasks
        .map { $0.due.isEmpty ? "• \($0.title)" : "• \($0.title) (due \($0.due))" }
        .joined(separator: "\n")

    case .long:
      // Sized from the device's own limit, so the prompt is always too long for it.
      let entries = max(500, SystemLanguageModel.default.contextSize / 8)
      let session = makeSession(source)
      return try await session.respond(to: TestInputs.longText(entries: entries)).content

    case .pdf:
      // The Gemini adapter for LanguageModelSession accepts images but not PDF data,
      // so this uses the standard Firebase AI Logic model.
      let model = firebaseAI.generativeModel(modelName: Self.cloudModelName)
      let response = try await model.generateContent(
        InlineDataPart(data: TestInputs.reportPDF(), mimeType: "application/pdf"),
        "What needs fixing according to this report?"
      )
      return response.text ?? ""
    }
  }

  private func update(_ id: UUID, _ change: (inout LabResult) -> Void) {
    guard let index = results.firstIndex(where: { $0.id == id }) else { return }
    change(&results[index])
  }

  private func log(_ id: UUID) {
    #if DEBUG
      guard let result = results.first(where: { $0.id == id }) else { return }
      let fields: [String] = [
        "test=\(result.test)",
        "mode=\(result.mode)",
        "source=\(result.source?.rawValue ?? "none")",
        "failed=\(result.failed)",
        "firstMs=\(result.firstTextMs ?? -1)",
        "totalMs=\(result.totalMs ?? -1)",
        "fallback=\(result.fallbackReason ?? "none")",
        "output=\(result.output.prefix(300))",
      ]
      print("RESULT " + fields.joined(separator: " "))
    #endif
  }

  private static func milliseconds(since start: ContinuousClock.Instant) -> Int {
    let elapsed = (ContinuousClock.now - start).components
    return Int(elapsed.seconds * 1000 + elapsed.attoseconds / 1_000_000_000_000_000)
  }
}
