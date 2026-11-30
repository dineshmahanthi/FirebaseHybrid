import FoundationModels

// Used for structured output by both the on-device model and Gemini.
// `nonisolated` is needed because new Xcode projects isolate types to the main actor by default.

@Generable(description: "Tasks extracted from a message")
nonisolated struct TaskList {
  @Guide(description: "Every task mentioned in the message")
  var tasks: [TaskItem]
}

@Generable(description: "One task")
nonisolated struct TaskItem {
  @Guide(description: "What has to be done")
  var title: String

  @Guide(description: "When it is due, or an empty string if no date is given")
  var due: String
}
