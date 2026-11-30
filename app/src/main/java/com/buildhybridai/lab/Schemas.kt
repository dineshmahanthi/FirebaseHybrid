package com.buildhybridai.lab

import com.google.firebase.ai.annotations.Generable
import com.google.firebase.ai.annotations.Guide
import kotlinx.serialization.Serializable

// Structured output for on-device and hybrid modes must come from @Generable classes.
@Serializable
@Generable(description = "Tasks extracted from a message")
data class TaskList(
    @Guide(description = "Every task mentioned in the message")
    val tasks: List<TaskItem>
) {
    companion object
}

@Serializable
@Generable(description = "One task")
data class TaskItem(
    @Guide(description = "What has to be done")
    val title: String,
    @Guide(description = "When it is due, or an empty string if no date is given")
    val due: String
) {
    companion object
}
