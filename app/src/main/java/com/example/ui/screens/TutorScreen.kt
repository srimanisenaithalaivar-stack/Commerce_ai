package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.MediaHelper
import com.example.domain.AiStreamState
import com.example.domain.ChatMessage
import com.example.domain.CommerceClass
import com.example.domain.CommerceCurriculum
import com.example.domain.DifficultyLevel
import com.example.domain.EducationBoard
import com.example.domain.NotesLength
import com.example.domain.StudyLanguage
import com.example.domain.UiState
import com.example.ui.CommerceViewModel
import com.example.ui.TutorMode
import com.example.ui.components.AccentPillBadge
import com.example.ui.components.AiStreamingIndicator
import com.example.ui.components.CommerceCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LanguageChipRow
import com.example.ui.components.MarkdownText
import com.example.ui.components.SubjectChipRow
import com.example.ui.theme.LocalCommerceColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TutorScreen(
    viewModel: CommerceViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val ext = LocalCommerceColors.current

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val tutorMode by viewModel.tutorMode.collectAsStateWithLifecycle()
    val tutorSubject by viewModel.tutorSubject.collectAsStateWithLifecycle()
    val tutorLanguage by viewModel.tutorLanguage.collectAsStateWithLifecycle()
    val solverStyle by viewModel.solverStyle.collectAsStateWithLifecycle()
    val solverMarks by viewModel.solverMarks.collectAsStateWithLifecycle()
    val messages by viewModel.activeMessagesState.collectAsStateWithLifecycle()
    val streamState by viewModel.tutorStreamState.collectAsStateWithLifecycle()
    val pendingBitmaps by viewModel.pendingBitmaps.collectAsStateWithLifecycle()
    val pendingLabel by viewModel.pendingAttachmentLabel.collectAsStateWithLifecycle()
    val attachedDoc by viewModel.attachedDocument.collectAsStateWithLifecycle()
    val sessionsState by viewModel.chatSessionsState.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val board = EducationBoard.fromCode(profile?.board ?: EducationBoard.HSC.code)
    val classLevel = CommerceClass.fromCode(profile?.classLevel ?: CommerceClass.CLASS_12.code)
    val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()

    var inputText by remember { mutableStateOf("") }
    var showHistorySheet by remember { mutableStateOf(false) }
    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.attachImageFromUri(context, uri, "Question Photo")
        }
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.attachPdfForSolver(context, uri)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = tempCameraUri
        if (success && uri != null) {
            viewModel.attachImageFromUri(context, uri, "Camera Capture")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val (uri, _) = MediaHelper.createTempCameraUri(context)
            tempCameraUri = uri
            cameraLauncher.launch(uri)
        } else {
            viewModel.showMessage("Camera permission denied. You can still pick photos from your gallery.")
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size, streamState) {
        val total = messages.size + if (streamState !is AiStreamState.Idle) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter)
        ) {
            // Header & Mode Switcher
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "AI Tutor & Solver",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row {
                        IconButton(
                            onClick = { showHistorySheet = true },
                            modifier = Modifier.testTag("tutor_history_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = "Conversation History",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = { viewModel.startNewChatSession() },
                            modifier = Modifier.testTag("tutor_new_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddComment,
                                contentDescription = "New Chat",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    TutorMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = tutorMode == mode,
                            onClick = { viewModel.setTutorMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = TutorMode.entries.size
                            ),
                            modifier = Modifier.testTag("tutor_mode_${mode.code}")
                        ) {
                            Text(mode.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                SubjectChipRow(
                    subjects = CommerceCurriculum.subjects.map { it.name },
                    selectedSubject = tutorSubject,
                    onSelect = { viewModel.setTutorSubject(it) }
                )

                LanguageChipRow(
                    selectedLanguage = tutorLanguage,
                    onSelect = { viewModel.setTutorLanguage(it) }
                )

                if (tutorMode == TutorMode.SOLVER) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf("AUTO" to "Auto", "NUMERICAL" to "Numerical", "THEORY" to "Theory").forEach { (code, label) ->
                            FilterChip(
                                selected = solverStyle == code,
                                onClick = { viewModel.setSolverStyle(code) },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("solver_style_$code")
                            )
                        }
                        if (solverStyle != "NUMERICAL") {
                            CommerceCurriculum.markSchemes.forEach { m ->
                                FilterChip(
                                    selected = solverMarks == m,
                                    onClick = { viewModel.setSolverMarks(m) },
                                    label = { Text("${m}M") },
                                    modifier = Modifier.testTag("solver_marks_$m")
                                )
                            }
                        }
                    }
                }

                attachedDoc?.let { doc ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Grounded PDF: ${doc.fileName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { viewModel.detachDocumentContext() },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Detach Document",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Messages Feed
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (messages.isEmpty() && streamState is AiStreamState.Idle) {
                    item {
                        CommerceCard {
                            Text(
                                text = if (tutorMode == TutorMode.SOLVER) {
                                    "Intelligent Commerce Question Solver"
                                } else {
                                    "Ask Commerce AI Anything"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Supports Accountancy journal/ledger entries, Balance Sheet adjustments, Cash Flow, Economics graphs, OCM case studies, and Maths & Stats numericals in English, Hindi, or Marathi.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.mutedText
                            )
                            Spacer(Modifier.height(12.dp))
                            val prompts = listOf(
                                "Explain Golden Rules of Accounting with journal entry examples",
                                "Solve: Current Ratio is 2.5, Working Capital is ₹60,000. Find Current Assets & Current Liabilities.",
                                "Explain Law of Diminishing Marginal Utility for 4 marks",
                                "Difference between Operating and Investing Activities in Cash Flow"
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                prompts.forEachIndexed { idx, sample ->
                                    Surface(
                                        onClick = { viewModel.sendTutorPrompt(sample) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, ext.cardBorder),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("sample_prompt_$idx")
                                    ) {
                                        Text(
                                            text = sample,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                items(messages, key = { it.id.ifBlank { it.hashCode() } }) { msg ->
                    ChatBubbleCard(
                        message = msg,
                        onCopy = {
                            clipboard.setText(AnnotatedString(msg.text))
                            viewModel.showMessage("Copied to clipboard.")
                        },
                        onSaveAsNote = {
                            viewModel.saveStudyNote(
                                title = "$tutorSubject — AI Explanation",
                                subject = tutorSubject,
                                chapter = "AI Tutor Note",
                                board = board,
                                classLevel = classLevel,
                                language = tutorLanguage,
                                length = NotesLength.DETAILED,
                                difficulty = DifficultyLevel.EXAM_READY,
                                contentMarkdown = msg.text,
                                sourceType = "AI_GENERATED"
                            )
                        }
                    )
                }

                when (val s = streamState) {
                    is AiStreamState.Loading -> {
                        item { AiStreamingIndicator("Analyzing your Commerce query...") }
                    }
                    is AiStreamState.Streaming -> {
                        item {
                            CommerceCard(elevated = true) {
                                AccentPillBadge(text = "Streaming response...")
                                Spacer(Modifier.height(8.dp))
                                MarkdownText(markdown = s.text)
                            }
                        }
                    }
                    is AiStreamState.Error -> {
                        item {
                            ErrorBanner(message = s.message)
                        }
                    }
                    else -> Unit
                }
            }

            // Attachment Preview Strip
            if (pendingBitmaps.isNotEmpty() || pendingLabel != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pendingBitmaps.firstOrNull()?.let { bmp ->
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Attached question",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        }
                        Text(
                            text = pendingLabel ?: "Attachment ready",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { viewModel.clearPendingAttachment() },
                            modifier = Modifier.testTag("clear_attachment_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove attachment",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Input & Multimodal Attachment Composer
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.testTag("attach_photo_button")
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Photo")
                        }
                        TextButton(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    val (uri, _) = MediaHelper.createTempCameraUri(context)
                                    tempCameraUri = uri
                                    cameraLauncher.launch(uri)
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            modifier = Modifier.testTag("attach_camera_button")
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Camera")
                        }
                        TextButton(
                            onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                            modifier = Modifier.testTag("attach_pdf_button")
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PDF Paper")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = {
                                Text(
                                    if (tutorMode == TutorMode.SOLVER) "Type numerical or theory question..."
                                    else "Ask a Commerce concept or follow-up..."
                                )
                            },
                            maxLines = 4,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = ext.cardBorder
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tutor_input_field")
                        )
                        Surface(
                            onClick = {
                                val prompt = inputText
                                if (prompt.isNotBlank() || pendingBitmaps.isNotEmpty()) {
                                    inputText = ""
                                    viewModel.sendTutorPrompt(prompt)
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(50.dp)
                                .testTag("tutor_send_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Send prompt",
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showHistorySheet) {
        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Recent Tutor Sessions",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (sessions.isEmpty()) {
                    Text(
                        text = "No saved conversations yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.mutedText,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    sessions.forEach { sess ->
                        CommerceCard(
                            onClick = {
                                viewModel.selectChatSession(sess)
                                showHistorySheet = false
                            }
                        ) {
                            Text(
                                text = "${sess.subject} • ${sess.mode}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = sess.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun ChatBubbleCard(
    message: ChatMessage,
    onCopy: () -> Unit,
    onSaveAsNote: () -> Unit
) {
    val isUser = message.role == "USER"
    val ext = LocalCommerceColors.current

    if (isUser) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            Surface(
                shape = RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.widthIn(max = 340.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    if (message.hasAttachment && message.attachmentLabel.isNotBlank()) {
                        AccentPillBadge(
                            text = message.attachmentLabel,
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    } else {
        CommerceCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AccentPillBadge(text = "COMMERCE AI")
                Row {
                    IconButton(onClick = onCopy, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy answer",
                            tint = ext.mutedText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onSaveAsNote, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.BookmarkAdd,
                            contentDescription = "Save as note",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            MarkdownText(markdown = message.text)
        }
    }
}
