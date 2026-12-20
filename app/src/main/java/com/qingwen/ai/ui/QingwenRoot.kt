package com.qingwen.ai.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qingwen.ai.QingwenViewModel

@Composable
fun QingwenRoot(viewModel: QingwenViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var route by rememberSaveable { mutableStateOf("chat") }
    var editProviderId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(state.notice) {
        val notice = state.notice
        if (notice != null) {
            Toast.makeText(context, notice, Toast.LENGTH_SHORT).show()
            viewModel.consumeNotice()
        }
    }

    BackHandler(enabled = route != "chat") {
        route = if (route == "edit" || route == "changelog") "settings" else "chat"
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        if (state.loading) {
            LoadingScreen()
        } else {
            when (route) {
                "chat" -> ChatScreen(
                    state = state,
                    viewModel = viewModel,
                    onOpenSettings = { route = "settings" },
                )

                "settings" -> SettingsScreen(
                    state = state,
                    onBack = { route = "chat" },
                    onAddProvider = {
                        editProviderId = null
                        route = "edit"
                    },
                    onEditProvider = { id ->
                        editProviderId = id
                        route = "edit"
                    },
                    onSelectModel = { providerId, model -> viewModel.selectModel(providerId, model) },
                    onSetThinkingEnabled = viewModel::setThinkingEnabled,
                    onSetSearchEnabled = viewModel::setSearchEnabled,
                    onSetReasoningEffort = viewModel::setReasoningEffort,
                    onClearAll = viewModel::clearAllConversations,
                    onOpenChangelog = { route = "changelog" },
                    onCheckUpdate = viewModel::checkForUpdates,
                    onSaveUpdateUrl = viewModel::saveUpdateManifestUrl,
                )

                "changelog" -> ChangelogScreen(onBack = { route = "settings" })

                "edit" -> {
                    val editing = state.providers.firstOrNull { it.id == editProviderId }
                    ProviderEditScreen(
                        existing = editing,
                        hasExistingKey = editing?.id?.let { it in state.keysConfigured } == true,
                        onBack = { route = "settings" },
                        onSave = { input ->
                            val result = viewModel.saveProvider(input)
                            if (result == null) route = "settings"
                            result
                        },
                        onDelete = { id ->
                            val result = viewModel.deleteProvider(id)
                            if (result == null) route = "settings"
                            result
                        },
                    )
                }

                else -> ChatScreen(
                    state = state,
                    viewModel = viewModel,
                    onOpenSettings = { route = "settings" },
                )
            }
        }
    }
}

@Composable
private fun LoadingScreen() {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "轻问",
                style = MaterialTheme.typography.displayMedium,
                color = colors.onBackground,
            )
            Spacer(Modifier.height(16.dp))
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = colors.primary,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "正在整理你的对话…",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
        }
    }
}
