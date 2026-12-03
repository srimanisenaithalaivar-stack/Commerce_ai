package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.signOut
import com.example.domain.CommerceClass
import com.example.domain.CommerceCurriculum
import com.example.domain.EducationBoard
import com.example.domain.ResponseDepth
import com.example.domain.StudyLanguage
import com.example.domain.UiState
import com.example.ui.CommerceViewModel
import com.example.ui.components.AccentPillBadge
import com.example.ui.components.CommerceCard
import com.example.ui.components.LanguageChipRow
import com.example.ui.theme.LocalCommerceColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    viewModel: CommerceViewModel,
    userEmail: String?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val ext = LocalCommerceColors.current

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data

    var nameInput by remember(profile?.displayName) {
        mutableStateOf(profile?.displayName ?: "Commerce Student")
    }
    var newWeakTopic by remember { mutableStateOf("") }
    var goalMinutesSlider by remember(profile?.dailyGoalMinutes) {
        mutableFloatStateOf((profile?.dailyGoalMinutes ?: 90L).toFloat())
    }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    val selectedBoard = EducationBoard.fromCode(profile?.board ?: EducationBoard.HSC.code)
    val selectedClass = CommerceClass.fromCode(profile?.classLevel ?: CommerceClass.CLASS_12.code)
    val selectedLang = StudyLanguage.fromCode(profile?.preferredLanguage ?: StudyLanguage.ENGLISH.code)
    val selectedDepth = ResponseDepth.fromCode(profile?.responseDepth ?: ResponseDepth.STEP_BY_STEP.code)
    val themeMode = profile?.themeMode ?: "DARK"
    val selectedSubjects = profile?.selectedSubjects ?: CommerceCurriculum.defaultSelectedSubjectNames
    val weakTopics = profile?.weakTopics.orEmpty()

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "Profile & Settings",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Student Identity & Name
            item {
                CommerceCard(elevated = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            AccentPillBadge(text = "${selectedBoard.shortLabel} • ${selectedClass.shortLabel}")
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = profile?.displayName ?: "Commerce Student",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (!userEmail.isNullOrBlank()) {
                                Text(
                                    text = userEmail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.mutedText
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { signOut(credentialManager, scope) },
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "Sign out",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Sign Out")
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            label = { Text("Student Name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { viewModel.updateAcademicProfile(displayName = nameInput) },
                            modifier = Modifier.height(52.dp).testTag("save_name_button")
                        ) {
                            Text("Save")
                        }
                    }
                }
            }

            // Academic Board, Class & Language Memory
            item {
                CommerceCard {
                    Text("Academic Profile & Memory", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(10.dp))
                    Text("Education Board", style = MaterialTheme.typography.labelMedium, color = ext.mutedText)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EducationBoard.entries.forEach { b ->
                            FilterChip(
                                selected = selectedBoard == b,
                                onClick = { viewModel.updateAcademicProfile(board = b.code) },
                                label = { Text(b.label) },
                                modifier = Modifier.testTag("profile_board_${b.code}")
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Class", style = MaterialTheme.typography.labelMedium, color = ext.mutedText)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CommerceClass.entries.forEach { c ->
                            FilterChip(
                                selected = selectedClass == c,
                                onClick = { viewModel.updateAcademicProfile(classLevel = c.code) },
                                label = { Text(c.label) },
                                modifier = Modifier.testTag("profile_class_${c.code}")
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Preferred Language", style = MaterialTheme.typography.labelMedium, color = ext.mutedText)
                    LanguageChipRow(
                        selectedLanguage = selectedLang,
                        onSelect = { viewModel.updateAcademicProfile(preferredLanguage = it.code) }
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Daily Study Goal: ${goalMinutesSlider.toInt()} mins",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Slider(
                        value = goalMinutesSlider,
                        onValueChange = { goalMinutesSlider = it },
                        onValueChangeFinished = {
                            viewModel.updateAcademicProfile(dailyGoalMinutes = goalMinutesSlider.toLong())
                        },
                        valueRange = 15f..360f,
                        steps = 22
                    )
                }
            }

            // Subjects & Weak Topics Memory
            item {
                CommerceCard {
                    Text("Enrolled Subjects", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CommerceCurriculum.subjects.forEach { subj ->
                            val active = selectedSubjects.contains(subj.name)
                            FilterChip(
                                selected = active,
                                onClick = {
                                    val updated = if (active && selectedSubjects.size > 1) {
                                        selectedSubjects - subj.name
                                    } else if (!active) {
                                        selectedSubjects + subj.name
                                    } else {
                                        selectedSubjects
                                    }
                                    viewModel.updateAcademicProfile(selectedSubjects = updated)
                                },
                                label = { Text(subj.shortName) }
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("Weak Topics Memory", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Detected automatically from quizzes or added manually for Study Planner priority.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newWeakTopic,
                            onValueChange = { newWeakTopic = it },
                            label = { Text("Add weak topic") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                val clean = newWeakTopic.trim()
                                if (clean.isNotEmpty()) {
                                    viewModel.updateAcademicProfile(weakTopics = weakTopics + clean)
                                    newWeakTopic = ""
                                }
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add weak topic", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    if (weakTopics.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            weakTopics.forEach { topic ->
                                InputChip(
                                    selected = true,
                                    onClick = { viewModel.updateAcademicProfile(weakTopics = weakTopics - topic) },
                                    label = { Text(topic) },
                                    trailingIcon = {
                                        Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(16.dp))
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Theme & AI Preferences
            item {
                CommerceCard {
                    Text("Theme & AI Preferences", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(8.dp))
                    Text("App Theme", style = MaterialTheme.typography.labelMedium, color = ext.mutedText)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("DARK" to "Obsidian Dark", "LIGHT" to "Light", "SYSTEM" to "System").forEach { (code, label) ->
                            FilterChip(
                                selected = themeMode == code,
                                onClick = { viewModel.updateAcademicProfile(themeMode = code) },
                                label = { Text(label) },
                                modifier = Modifier.testTag("theme_chip_$code")
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("AI Explanation Style", style = MaterialTheme.typography.labelMedium, color = ext.mutedText)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ResponseDepth.entries.forEach { depth ->
                            FilterChip(
                                selected = selectedDepth == depth,
                                onClick = { viewModel.updateAcademicProfile(responseDepth = depth.code) },
                                label = { Text(depth.label) }
                            )
                        }
                    }
                }
            }

            // Data Management
            item {
                CommerceCard {
                    Text("Data Management", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { viewModel.exportAllStudyData(context) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("export_study_data_button")
                    ) {
                        Icon(Icons.Rounded.FileDownload, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Export Study Data (Notes, Scores & Plan)")
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { showClearHistoryDialog = true },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("clear_history_button")
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Clear AI Conversation History")
                    }
                }
            }
        }
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text("Clear Conversation History?") },
            text = { Text("This permanently deletes all saved AI Tutor and Question Solver chat sessions. Your saved notes and quiz scores are kept.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearConversationHistory()
                        showClearHistoryDialog = false
                    }
                ) {
                    Text("Clear All", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
