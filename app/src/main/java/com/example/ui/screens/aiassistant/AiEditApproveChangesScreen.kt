package com.example.ui.screens.aiassistant

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
fun AiEditApproveChangesScreen(
    assistantViewModel: AiVideoAssistantViewModel,
    onBack: () -> Unit,
    onStartApplying: () -> Unit,
    onCompleted: () -> Unit,
    onError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val allStrings = LocalAppStrings.current
    val strings = allStrings.videoStudio.aiAssistant
    val vsStrings = allStrings.videoStudio

    val plan by assistantViewModel.currentPlan.collectAsStateWithLifecycle()
    val selectedIds by assistantViewModel.selectedActionIds.collectAsStateWithLifecycle()
    val userOverrides by assistantViewModel.userInputOverrides.collectAsStateWithLifecycle()

    BackHandler { onBack() }

    val activePlan = plan
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        AiAssistantTopBar(
            title = strings.approveChangesTitle,
            subtitle = "${selectedIds.size} selected",
            backContentDescription = vsStrings.backContentDescription,
            onBack = onBack
        )

        if (activePlan == null) {
            Column(
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxSize().padding(24.dp)
            ) {
                Text("No editing plan awaiting approval.")
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(onClick = onBack) { Text(vsStrings.backContentDescription) }
            }
            return
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.CenterHorizontally)
        ) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.approvalRequiredNote,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            item {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Select Actions to Apply",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row {
                        TextButton(onClick = assistantViewModel::selectAllValidActions) { Text("Select All") }
                        TextButton(onClick = assistantViewModel::clearSelectedActions) { Text("Clear") }
                    }
                }
            }

            items(activePlan.actions, key = { it.actionId }) { action ->
                ProposedActionItemCard(
                    action = action,
                    selectable = true,
                    selected = action.actionId in selectedIds,
                    onToggleSelect = { assistantViewModel.toggleActionSelected(action.actionId) },
                    userOverrideText = userOverrides[action.actionId],
                    onUserOverrideChange = { newVal ->
                        assistantViewModel.updateUserInputOverride(action.actionId, newVal)
                    }
                )
            }

            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = onBack,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("approve_cancel_btn")
                    ) {
                        Text(strings.cancelAction)
                    }
                    Button(
                        onClick = {
                            assistantViewModel.approveAndApplySelected(
                                onApplyingStarted = onStartApplying,
                                onCompleted = onCompleted,
                                onError = onError
                            )
                        },
                        enabled = selectedIds.isNotEmpty(),
                        modifier = Modifier
                            .weight(1.5f)
                            .minimumInteractiveComponentSize()
                            .testTag("approve_apply_selected_btn")
                    ) {
                        Text("${strings.applySelectedCta} (${selectedIds.size})")
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
