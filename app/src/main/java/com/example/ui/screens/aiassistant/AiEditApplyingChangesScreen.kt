package com.example.ui.screens.aiassistant

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.AiVideoAssistantViewModel

@Composable
fun AiEditApplyingChangesScreen(
    assistantViewModel: AiVideoAssistantViewModel,
    onCancelAndBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val allStrings = LocalAppStrings.current
    val strings = allStrings.videoStudio.aiAssistant
    val vsStrings = allStrings.videoStudio

    val phase by assistantViewModel.taskPhase.collectAsStateWithLifecycle()
    val completed by assistantViewModel.progressCompleted.collectAsStateWithLifecycle()
    val total by assistantViewModel.progressTotal.collectAsStateWithLifecycle()
    val label by assistantViewModel.progressLabel.collectAsStateWithLifecycle()

    BackHandler {
        assistantViewModel.cancelCurrentTask()
        onCancelAndBack()
    }

    val fraction = if (total > 0) (completed.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        AiAssistantTopBar(
            title = strings.applyingChangesTitle,
            backContentDescription = vsStrings.backContentDescription,
            onBack = {
                assistantViewModel.cancelCurrentTask()
                onCancelAndBack()
            }
        )

        Column(
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.CenterHorizontally)
                .padding(24.dp)
        ) {
            Text(
                text = phase.name.replace('_', ' '),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = label.ifBlank { "Applying approved timeline edits..." },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth().testTag("applying_progress_bar")
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "$completed / ${total.coerceAtLeast(1)}",
                style = MaterialTheme.typography.labelMedium
            )
            Spacer(modifier = Modifier.height(24.dp))
            OutlinedButton(
                onClick = {
                    assistantViewModel.cancelCurrentTask()
                    onCancelAndBack()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("applying_cancel_btn")
            ) {
                Text(strings.cancelAction)
            }
        }
    }
}
