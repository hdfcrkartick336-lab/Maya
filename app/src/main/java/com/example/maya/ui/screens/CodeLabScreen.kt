package com.example.maya.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.maya.data.AndroidBlueprint
import com.example.maya.data.GeneratedAndroidScaffold
import com.example.maya.data.UiState
import com.example.maya.ui.MayaViewModel
import com.example.maya.ui.components.FormattedAiText
import com.example.maya.ui.components.MayaSectionHeader
import com.example.maya.util.DeviceControlHelper
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun CodeLabScreen(
    viewModel: MayaViewModel,
    onShowMessage: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        stringResource(R.string.code_tab_assistant),
        stringResource(R.string.code_tab_builder),
        stringResource(R.string.code_tab_saved)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .widthIn(max = 720.dp)
    ) {
        MayaSectionHeader(
            title = stringResource(R.string.code_title),
            subtitle = "Kotlin, Java, Python, Flutter, Web, Termux & Android scaffolding."
        )
        Spacer(modifier = Modifier.height(14.dp))

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            tabs.forEachIndexed { index, title ->
                SegmentedButton(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
                    modifier = Modifier.testTag("code_tab_$index")
                ) {
                    Text(
                        text = title,
                        maxLines = 1,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        when (selectedTab) {
            0 -> CodingAssistantPane(viewModel, onShowMessage)
            1 -> AndroidBuilderPane(viewModel, onShowMessage)
            else -> SavedProjectsPane(viewModel, onShowMessage)
        }
    }
}

@Composable
private fun CodingAssistantPane(
    viewModel: MayaViewModel,
    onShowMessage: (String) -> Unit
) {
    val isBusy by viewModel.isCodeBusy.collectAsStateWithLifecycle()
    val output by viewModel.codeOutput.collectAsStateWithLifecycle()
    val error by viewModel.codeError.collectAsStateWithLifecycle()

    val languages = listOf("Kotlin", "Java", "Python", "Flutter", "HTML/CSS/JS", "Termux")
    val modes = listOf("Generate", "Fix Bug", "Explain")

    var selectedLanguage by remember { mutableStateOf("Kotlin") }
    var selectedMode by remember { mutableStateOf("Generate") }
    var prompt by remember { mutableStateOf("") }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            languages.forEach { lang ->
                FilterChip(
                    selected = selectedLanguage == lang,
                    onClick = { selectedLanguage = lang },
                    label = { Text(lang) }
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            modes.forEach { mode ->
                FilterChip(
                    selected = selectedMode == mode,
                    onClick = { selectedMode = mode },
                    label = { Text(mode) }
                )
            }
        }

        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            label = { Text("Describe code task or paste snippet") },
            placeholder = { Text("e.g., Write a Termux script to set up Python & venv") },
            minLines = 3,
            maxLines = 8,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("code_prompt_input")
        )

        Button(
            enabled = !isBusy && prompt.isNotBlank(),
            onClick = { viewModel.askCodeAssistant(selectedLanguage, selectedMode, prompt) },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("code_generate_button")
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Writing code…")
            } else {
                Icon(
                    imageVector = Icons.Rounded.Code,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.code_generate))
            }
        }

        AnimatedVisibility(visible = !error.isNullOrBlank()) {
            Text(
                text = error.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        AnimatedVisibility(visible = output.isNotBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                FormattedAiText(
                    text = output,
                    onCopied = onShowMessage,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun AndroidBuilderPane(
    viewModel: MayaViewModel,
    onShowMessage: (String) -> Unit
) {
    val isBusy by viewModel.isBuilderBusy.collectAsStateWithLifecycle()
    val scaffold by viewModel.latestScaffold.collectAsStateWithLifecycle()
    val error by viewModel.builderError.collectAsStateWithLifecycle()

    var appName by remember { mutableStateOf("") }
    var packageName by remember { mutableStateOf("com.example.mayaapp") }
    var appIdea by remember { mutableStateOf("") }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        OutlinedTextField(
            value = appName,
            onValueChange = { appName = it },
            label = { Text("App Name (optional)") },
            placeholder = { Text("e.g., Bangla Notes") },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = packageName,
            onValueChange = { packageName = it },
            label = { Text("Package Name") },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = appIdea,
            onValueChange = { appIdea = it },
            label = { Text("What should this Android app do?") },
            placeholder = { Text("e.g., Daily habit tracker with Compose cards and reminders") },
            minLines = 3,
            maxLines = 6,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("builder_idea_input")
        )

        Button(
            enabled = !isBusy && appIdea.isNotBlank(),
            onClick = { viewModel.generateAndroidProject(appIdea, appName, packageName) },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("builder_generate_button")
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Scaffolding project…")
            } else {
                Icon(
                    imageVector = Icons.Rounded.Build,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.builder_generate))
            }
        }

        AnimatedVisibility(visible = !error.isNullOrBlank()) {
            Text(
                text = error.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        val current = scaffold
        if (current != null) {
            ScaffoldResultCards(current, onShowMessage)
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun ScaffoldResultCards(
    scaffold: GeneratedAndroidScaffold,
    onShowMessage: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Android,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = scaffold.appName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Text(
                    text = scaffold.packageName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = scaffold.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
        BlueprintCodeCard("Folder Structure", scaffold.folderTree, onShowMessage)
        BlueprintCodeCard("AndroidManifest.xml", scaffold.manifestXml, onShowMessage)
        BlueprintCodeCard("app/build.gradle.kts", scaffold.gradleKts, onShowMessage)
        BlueprintCodeCard("MainActivity.kt", scaffold.mainActivityKt, onShowMessage)
        BlueprintCodeCard("APK Build Guide", scaffold.buildGuide, onShowMessage)
    }
}

@Composable
private fun BlueprintCodeCard(
    title: String,
    body: String,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                IconButton(
                    onClick = {
                        DeviceControlHelper.copyToClipboard(context, title, body)
                        onShowMessage("Copied $title")
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy $title",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
            ) {
                Text(
                    text = body,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun SavedProjectsPane(
    viewModel: MayaViewModel,
    onShowMessage: (String) -> Unit
) {
    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    var expandedId by remember { mutableStateOf<String?>(null) }

    when (val state = projectsState) {
        is UiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }

        is UiState.Error -> {
            Text(
                text = state.message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        is UiState.Success -> {
            val projects = state.data
            if (projects.isEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderCopy,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "No saved Android blueprints yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Generate a project in Android Builder to save it here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    projects.forEach { proj ->
                        SavedProjectCard(
                            project = proj,
                            expanded = expandedId == proj.id,
                            onToggle = {
                                expandedId = if (expandedId == proj.id) null else proj.id
                            },
                            onDelete = { viewModel.deleteProject(proj.id) },
                            onShowMessage = onShowMessage
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun SavedProjectCard(
    project: AndroidBlueprint,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        onClick = onToggle,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Android,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = project.appName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = project.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete project blueprint",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = project.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            AnimatedVisibility(visible = expanded) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 12.dp)
                ) {
                    BlueprintCodeCard("Folder Structure", project.folderTree, onShowMessage)
                    BlueprintCodeCard("AndroidManifest.xml", project.manifestXml, onShowMessage)
                    BlueprintCodeCard("app/build.gradle.kts", project.gradleKts, onShowMessage)
                    BlueprintCodeCard("MainActivity.kt", project.mainActivityKt, onShowMessage)
                    BlueprintCodeCard("APK Build Guide", project.buildGuide, onShowMessage)
                }
            }
        }
    }
}
