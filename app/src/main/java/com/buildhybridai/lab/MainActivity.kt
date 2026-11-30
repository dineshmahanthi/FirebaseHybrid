package com.buildhybridai.lab

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class MainActivity : ComponentActivity() {
    private val viewModel: LabViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Scaffold { padding ->
                    LabScreen(viewModel, Modifier.padding(padding))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LabScreen(viewModel: LabViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var prompt by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Hybrid Lab", style = MaterialTheme.typography.headlineMedium)
        }

        item {
            InfoCard {
                Text("${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}")
                if (state.firebaseReady) {
                    Text("On-device model: ${state.modelStatus}")
                    Text("Cloud model: ${state.cloudModel}")
                    if (state.canDownload) {
                        Button(onClick = viewModel::downloadModel) { Text("Download model") }
                    }
                    OutlinedButton(onClick = viewModel::checkModel) { Text("Check again") }
                } else {
                    Text(
                        "Firebase isn't set up. Put google-services.json in the app folder " +
                            "and rebuild.",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        item {
            Text("Routing", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RoutingMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.mode == mode,
                        onClick = { viewModel.selectMode(mode) },
                        label = { Text(mode.label) }
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text("Your own prompt (Text, Streaming, JSON)") },
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LabTest.entries.forEach { test ->
                    Button(
                        onClick = { viewModel.run(test, prompt) },
                        enabled = state.firebaseReady && !state.running
                    ) { Text(test.label) }
                }
            }
            if (state.running) LinearProgressIndicator(Modifier.fillMaxWidth())
        }

        items(state.results, key = { it.id }) { result -> ResultCard(result) }
    }
}

@Composable
private fun ResultCard(result: LabResult) {
    InfoCard {
        Text(
            "${result.test.label} · ${result.mode.label}",
            style = MaterialTheme.typography.titleSmall
        )
        val details = listOfNotNull(
            when {
                result.failed -> "FAILED"
                result.source != null -> "Ran: ${result.source.label}"
                else -> "Waiting"
            },
            result.firstChunkMs?.let { "first text $it ms" },
            result.totalMs?.let { "total $it ms" }
        )
        Text(
            details.joinToString(" · "),
            color = if (result.failed) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.primary
            }
        )
        if (result.output.isNotEmpty()) Text(result.output)
    }
}

@Composable
private fun InfoCard(content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            content()
        }
    }
}
