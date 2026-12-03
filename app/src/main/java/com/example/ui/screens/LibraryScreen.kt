package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.MediaHelper
import com.example.domain.AiStreamState
import com.example.domain.CommerceClass
import com.example.domain.CommerceCurriculum
import com.example.domain.DifficultyLevel
import com.example.domain.EducationBoard
import com.example.domain.NotesLength
import com.example.domain.StudyLanguage
import com.example.domain.StudyNote
import com.example.domain.UiState
import com.example.ui.CommerceViewModel
import com.example.ui.components.AccentPillBadge
import com.example.ui.components.AiStreamingIndicator
import com.example.ui.components.CommerceCard
import com.example.ui.components.EmptyStudyIllustrationCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LanguageChipRow
import com.example.ui.components.MarkdownText
import com.example.ui.components.SubjectChipRow
import com.example.ui.theme.LocalCommerceColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: CommerceViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val ext = LocalCommerceColors.current

    val subTab by viewModel.librarySubTab.collectAsStateWithLifecycle()
    val openGenSignal by viewModel.openNotesGeneratorSignal.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val notesState by viewModel.notesState.collectAsStateWithLifecycle()
    val notesGenState by viewModel.notesGenState.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val board = EducationBoard.fromCode(profile?.board ?: EducationBoard.HSC.code)
    val classLevel = CommerceClass.fromCode(profile?.classLevel ?: CommerceClass.CLASS_12.code)
    val defaultLang = StudyLanguage.fromCode(profile?.preferredLanguage ?: StudyLanguage.ENGLISH.code)

    var showGeneratorSheet by remember { mutableStateOf(false) }
    var viewingNote by remember { mutableStateOf<StudyNote?>(null) }
    var editingNote by remember { mutableStateOf<StudyNote?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(openGenSignal) {
        if (openGenSignal) {
            showGeneratorSheet = true
            viewModel.consumeNotesGeneratorSignal()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Study Library",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf("Notes", "PDF Lab", "Study Planner").forEachIndexed { index, label ->
                        SegmentedButton(
                            selected = subTab == index,
                            onClick = { viewModel.setLibrarySubTab(index) },
                            shape = SegmentedButtonDefaults.itemShape(index, 3),
                            modifier = Modifier.testTag("library_subtab_$index")
                        ) {
                            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            when (subTab) {
                0 -> {
                    val notes = (notesState as? UiState.Success)?.data.orEmpty()
                    val filtered = notes.filter {
                        searchQuery.isBlank() ||
                            it.title.contains(searchQuery, ignoreCase = true) ||
                            it.subject.contains(searchQuery, ignoreCase = true) ||
                            it.chapter.contains(searchQuery, ignoreCase = true)
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search saved notes, chapters, subjects...") },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("notes_search_input")
                            )
                        }

                        if (notesState is UiState.Error) {
                            item { ErrorBanner(message = (notesState as UiState.Error).message) }
                        } else if (filtered.isEmpty()) {
                            item {
                                EmptyStudyIllustrationCard(
                                    title = "Build Your Offline Notes Vault",
                                    subtitle = "Generate exam-ready revision notes, definitions, and formulas with Commerce AI. Saved notes stay available offline.",
                                    actionLabel = "Generate AI Notes",
                                    onAction = { showGeneratorSheet = true }
                                )
                            }
                        } else {
                            items(filtered, key = { it.id }) { note ->
                                CommerceCard(
                                    onClick = { viewingNote = note },
                                    elevated = note.pinned
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AccentPillBadge(text = "${note.subject} • ${note.language}")
                                        Row {
                                            IconButton(
                                                onClick = { viewModel.toggleNotePin(note) },
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.PushPin,
                                                    contentDescription = if (note.pinned) "Unpin" else "Pin",
                                                    tint = if (note.pinned) MaterialTheme.colorScheme.primary else ext.mutedText,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { viewModel.deleteNote(note.id) },
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.DeleteOutline,
                                                    contentDescription = "Delete note",
                                                    tint = ext.mutedText,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = note.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = note.chapter,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.mutedText
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> PdfLabTabContent(viewModel = viewModel)
                else -> StudyPlannerTabContent(viewModel = viewModel)
            }
        }

        if (subTab == 0) {
            FloatingActionButton(
                onClick = { showGeneratorSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
                    .testTag("open_notes_generator_fab")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = "AI Notes Generator")
                    Text("AI Notes", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    // AI Notes Generator Bottom Sheet
    if (showGeneratorSheet) {
        var subject by remember { mutableStateOf(CommerceCurriculum.subjects.first().name) }
        val chapters = CommerceCurriculum.findSubject(subject).chaptersFor(classLevel)
        var chapter by remember(subject) { mutableStateOf(chapters.firstOrNull() ?: "Overview") }
        var language by remember { mutableStateOf(defaultLang) }
        var length by remember { mutableStateOf(NotesLength.DETAILED) }
        var difficulty by remember { mutableStateOf(DifficultyLevel.EXAM_READY) }
        var focusText by remember { mutableStateOf("") }

        ModalBottomSheet(
            onDismissRequest = { showGeneratorSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "AI Commerce Notes Generator",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                SubjectChipRow(
                    subjects = CommerceCurriculum.subjects.map { it.name },
                    selectedSubject = subject,
                    onSelect = { subject = it }
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    chapters.forEach { chap ->
                        FilterChip(
                            selected = chapter == chap,
                            onClick = { chapter = chap },
                            label = { Text(chap, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
                LanguageChipRow(selectedLanguage = language, onSelect = { language = it })
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NotesLength.entries.forEach { len ->
                        FilterChip(
                            selected = length == len,
                            onClick = { length = len },
                            label = { Text(len.label) }
                        )
                    }
                    DifficultyLevel.entries.forEach { diff ->
                        FilterChip(
                            selected = difficulty == diff,
                            onClick = { difficulty = diff },
                            label = { Text(diff.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = focusText,
                    onValueChange = { focusText = it },
                    label = { Text("Optional focus (e.g. Goodwill valuation methods)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        viewModel.generateNotes(
                            board = board,
                            classLevel = classLevel,
                            subject = subject,
                            chapter = chapter,
                            language = language,
                            length = length,
                            difficulty = difficulty,
                            customFocus = focusText
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("generate_notes_submit_button")
                ) {
                    Text("Generate Notes")
                }

                when (val state = notesGenState) {
                    is AiStreamState.Loading -> AiStreamingIndicator("Writing structured study notes...")
                    is AiStreamState.Streaming -> {
                        CommerceCard {
                            MarkdownText(markdown = state.text)
                        }
                    }
                    is AiStreamState.Success -> {
                        CommerceCard(elevated = true) {
                            MarkdownText(markdown = state.text)
                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        viewModel.saveStudyNote(
                                            title = "$chapter (${length.label})",
                                            subject = subject,
                                            chapter = chapter,
                                            board = board,
                                            classLevel = classLevel,
                                            language = language,
                                            length = length,
                                            difficulty = difficulty,
                                            contentMarkdown = state.text,
                                            sourceType = "AI_GENERATED"
                                        )
                                        viewModel.clearGeneratedNotesState()
                                        showGeneratorSheet = false
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("save_generated_note_button")
                                ) {
                                    Text("Save to Library")
                                }
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(state.text))
                                        viewModel.showMessage("Copied generated notes.")
                                    }
                                ) {
                                    Text("Copy")
                                }
                            }
                        }
                    }
                    is AiStreamState.Error -> ErrorBanner(message = state.message)
                    AiStreamState.Idle -> Unit
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    // View Saved Note Sheet (Copy, Edit, Export)
    viewingNote?.let { note ->
        ModalBottomSheet(
            onDismissRequest = { viewingNote = null },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AccentPillBadge(text = "${note.subject} • ${note.board} • ${note.language}")
                Text(
                    text = note.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            editingNote = note
                            viewingNote = null
                        }
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Edit")
                    }
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(note.contentMarkdown))
                            viewModel.showMessage("Note copied to clipboard.")
                        }
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy")
                    }
                    OutlinedButton(
                        onClick = {
                            MediaHelper.shareText(
                                context,
                                note.title,
                                "${note.title}\n${note.subject} — ${note.chapter}\n\n${note.contentMarkdown}"
                            )
                        }
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export")
                    }
                }
                MarkdownText(markdown = note.contentMarkdown)
                Spacer(Modifier.height(28.dp))
            }
        }
    }

    // Edit Note Sheet
    editingNote?.let { note ->
        var editTitle by remember(note.id) { mutableStateOf(note.title) }
        var editBody by remember(note.id) { mutableStateOf(note.contentMarkdown) }
        ModalBottomSheet(
            onDismissRequest = { editingNote = null },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Edit Study Note", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = editTitle,
                    onValueChange = { editTitle = it },
                    label = { Text("Title") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = editBody,
                    onValueChange = { editBody = it },
                    label = { Text("Note Content (Markdown)") },
                    minLines = 8,
                    maxLines = 16,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        viewModel.saveStudyNote(
                            existingId = note.id,
                            title = editTitle,
                            subject = note.subject,
                            chapter = note.chapter,
                            board = EducationBoard.fromCode(note.board),
                            classLevel = CommerceClass.fromCode(note.classLevel),
                            language = StudyLanguage.fromCode(note.language),
                            length = NotesLength.fromCode(note.lengthMode),
                            difficulty = DifficultyLevel.fromCode(note.difficulty),
                            contentMarkdown = editBody,
                            sourceType = note.sourceType,
                            pinned = note.pinned
                        )
                        editingNote = null
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Save Changes")
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
