package com.example.ui

import com.example.BuildConfig
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.*
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.DraftEntity
import com.example.data.GeneratedHistoryEntity
import java.text.SimpleDateFormat
import java.util.*
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.os.Bundle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(viewModel: DraftViewModel) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val savedDrafts by viewModel.savedDrafts.collectAsStateWithLifecycle()
    val generatedHistory by viewModel.generatedHistory.collectAsStateWithLifecycle()
    val promptInput by viewModel.promptInput.collectAsStateWithLifecycle()
    val selectedContentType by viewModel.selectedContentType.collectAsStateWithLifecycle()
    val selectedTone by viewModel.selectedTone.collectAsStateWithLifecycle()
    val selectedLanguage by viewModel.selectedLanguage.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(0) }
    var historySubTab by remember { mutableStateOf(0) } // 0 = Saved Library, 1 = Auto-History Logs
    var searchQuery by remember { mutableStateOf("") }

    var showToneSheet by remember { mutableStateOf(false) }
    var showFormatSheet by remember { mutableStateOf(false) }
    var showWhatsAppSheet by remember { mutableStateOf(false) }
    var showEmailSheet by remember { mutableStateOf(false) }
    var showLanguageSheet by remember { mutableStateOf(false) }

    val toneSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val formatSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val whatsAppSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val emailSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val languageSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    data class LanguageInfo(val name: String, val flag: String, val localName: String)
    val appLanguages = listOf(
        LanguageInfo("English", "🇺🇸", "English"),
        LanguageInfo("Hindi", "🇮🇳", "हिंदी (Hindi)"),
        LanguageInfo("Marathi", "🇮🇳", "मराठी (Marathi)")
    )

    var hasContactsPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasContactsPermission = isGranted
        if (isGranted) {
            Toast.makeText(context, "Contacts Permission Granted!", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Contacts Access is needed to search contacts.", Toast.LENGTH_LONG).show()
        }
    }

    // Google Voice Assistant States
    var showVoiceSheet by remember { mutableStateOf(false) }
    val voiceSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    
    var hasRecordAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }

    val voicePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasRecordAudioPermission = isGranted
        if (isGranted) {
            Toast.makeText(context, "Voice Recording Access Granted!", Toast.LENGTH_SHORT).show()
            showVoiceSheet = true
        } else {
            Toast.makeText(context, "Microphone permission is required for Google Voice Assistant.", Toast.LENGTH_LONG).show()
        }
    }

    var voiceTextResult by remember { mutableStateOf("") }
    var voiceIsListening by remember { mutableStateOf(false) }
    var voiceRmsDb by remember { mutableStateOf(0f) }
    var voiceAutoSubmit by remember { mutableStateOf(false) }

    var whatsAppPhoneNumber by remember { mutableStateOf("") }
    var contactsSearchQuery by remember { mutableStateOf("") }
    var emailContactsSearchQuery by remember { mutableStateOf("") }
    var activeSendDraftText by remember { mutableStateOf("") }
    var emailRecipientAddress by remember { mutableStateOf("") }
    var emailSubjectText by remember { mutableStateOf("") }
    var connectedEmailAddress by remember { mutableStateOf("atharvsabnis26@gmail.com") }
    var isEmailConnected by remember { mutableStateOf(true) }

    var deviceContactsList by remember { mutableStateOf<List<ContactInfo>>(emptyList()) }
    var deviceEmailContactsList by remember { mutableStateOf<List<EmailContactInfo>>(emptyList()) }

    LaunchedEffect(contactsSearchQuery, hasContactsPermission) {
        if (hasContactsPermission) {
            val contacts = withContext(Dispatchers.IO) {
                try {
                    fetchContacts(context, contactsSearchQuery)
                } catch (e: Throwable) {
                    emptyList()
                }
            }
            deviceContactsList = contacts
        } else {
            deviceContactsList = emptyList()
        }
    }

    LaunchedEffect(emailContactsSearchQuery, hasContactsPermission) {
        if (hasContactsPermission) {
            val emailContacts = withContext(Dispatchers.IO) {
                try {
                    fetchEmailContacts(context, emailContactsSearchQuery)
                } catch (e: Throwable) {
                    emptyList()
                }
            }
            deviceEmailContactsList = emailContacts
        } else {
            deviceEmailContactsList = emptyList()
        }
    }

    // Instagram direct DM auto sender states
    var showInstagramSheet by remember { mutableStateOf(false) }
    val instagramSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var instagramUsername by remember { mutableStateOf("") }

    // Twitter direct DM auto sender states
    var showTwitterSheet by remember { mutableStateOf(false) }
    val twitterSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var twitterHandle by remember { mutableStateOf("") }

    // Constants for content types with icons
    val contentTypes = listOf(
        ContentTypeInfo("Email", Icons.Default.Email, "📧"),
        ContentTypeInfo("WhatsApp Reply", Icons.AutoMirrored.Filled.Chat, "💬"),
        ContentTypeInfo("Message", Icons.AutoMirrored.Filled.Send, "✉️"),
        ContentTypeInfo("Caption", Icons.Default.Tag, "🏷️")
    )

    // Tones with emojis
    val tones = listOf(
        ToneInfo("Professional", "👔"),
        ToneInfo("Friendly", "😊"),
        ToneInfo("Formal", "💼"),
        ToneInfo("Polite", "🙏"),
        ToneInfo("Confident", "💪"),
        ToneInfo("Casual", "🤙")
    )

    // Templates for quick entry
    val templates = listOf(
        QuickTemplate("Leave Request", "Professional request for leave from college or work on Monday due to family function.", "Email", "Professional"),
        QuickTemplate("Internship Ask", "Express interest for a summer internship role in Software Engineering.", "Email", "Confident"),
        QuickTemplate("Late Arrival", "Sorry for arriving late at the office this morning. Traffic was bad.", "WhatsApp Reply", "Polite"),
        QuickTemplate("Thank You note", "Thank you message to the recruiter for scheduling the interview today.", "Message", "Polite"),
        QuickTemplate("Event Caption", "Captivating short post greeting users on the success of our product launch event.", "Caption", "Casual")
    )

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = MultiLang.get(selectedLanguage, "app_title"),
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("app_title")
                        )
                        Text(
                            text = MultiLang.get(selectedLanguage, "app_subtitle"),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            showLanguageSheet = true
                        },
                        modifier = Modifier.testTag("top_bar_language_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = "Switch Language",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    IconButton(
                        onClick = {
                            activeSendDraftText = promptInput
                            emailSubjectText = if (promptInput.isNotEmpty()) {
                                "Draftly Draft: ${promptInput.take(25)}..."
                            } else {
                                "Draftly Draft"
                            }
                            showEmailSheet = true
                        },
                        modifier = Modifier.testTag("top_bar_email_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Email,
                            contentDescription = "Open Email Sender",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    IconButton(
                        onClick = {
                            activeSendDraftText = promptInput
                            showWhatsAppSheet = true
                        },
                        modifier = Modifier.testTag("top_bar_whatsapp_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Chat,
                            contentDescription = "Open WhatsApp Sender",
                            tint = Color(0xFF25D366)
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    IconButton(
                        onClick = {
                            activeSendDraftText = promptInput
                            showInstagramSheet = true
                        },
                        modifier = Modifier.testTag("top_bar_instagram_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = "Open Instagram Sender",
                            tint = Color(0xFFE1306C)
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    IconButton(
                        onClick = {
                            activeSendDraftText = promptInput
                            showTwitterSheet = true
                        },
                        modifier = Modifier.testTag("top_bar_twitter_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Open Twitter Sender",
                            tint = Color(0xFF1DA1F2)
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Elegant M3 Tabs
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxWidth()
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Create, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(MultiLang.get(selectedLanguage, "tab_write"))
                        }
                    },
                    modifier = Modifier.testTag("writer_tab")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(MultiLang.get(selectedLanguage, "tab_chat"))
                        }
                    },
                    modifier = Modifier.testTag("chat_tab")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(MultiLang.get(selectedLanguage, "tab_history"))
                            if (savedDrafts.isNotEmpty()) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Badge { Text(savedDrafts.size.toString()) }
                            }
                        }
                    },
                    modifier = Modifier.testTag("history_tab")
                )
            }

            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    if (targetState > initialState) {
                        slideInHorizontally { width -> width } + fadeIn() togetherWith
                                slideOutHorizontally { width -> -width } + fadeOut()
                    } else {
                        slideInHorizontally { width -> -width } + fadeIn() togetherWith
                                slideOutHorizontally { width -> width } + fadeOut()
                    }
                },
                label = "tab_transitions"
            ) { targetTab ->
                if (targetTab == 0) {
                    // TAB 1: GENERATION SCREEN (BENTO GRID STYLE)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Section: Headline block / Prompt card
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Text(
                                    text = MultiLang.get(selectedLanguage, "input_label").uppercase(),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    letterSpacing = 1.sp
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = promptInput,
                                    onValueChange = { viewModel.updatePromptInput(it) },
                                    placeholder = {
                                        Text(
                                            MultiLang.get(selectedLanguage, "input_placeholder"),
                                            fontSize = 14.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                        )
                                    },
                                    trailingIcon = {
                                        IconButton(
                                            onClick = {
                                                if (hasRecordAudioPermission) {
                                                    showVoiceSheet = true
                                                } else {
                                                    voicePermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                                                }
                                            },
                                            modifier = Modifier.testTag("voice_assistant_mic_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Mic,
                                                contentDescription = "Speak with Google Voice Assistant",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(120.dp)
                                        .testTag("prompt_input_field"),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                        unfocusedBorderColor = Color.Transparent,
                                        focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                    )
                                )

                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Google Voice Assistant entry button
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                                            .clickable {
                                                if (hasRecordAudioPermission) {
                                                    showVoiceSheet = true
                                                } else {
                                                    voicePermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                                                }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Mic,
                                            contentDescription = "Google Assistant Voice Typing",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                             text = MultiLang.get(selectedLanguage, "voice_intro_title"),
                                             fontSize = 11.sp,
                                             fontWeight = FontWeight.Bold,
                                             color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        // Google logo colors small dots
                                        Box(modifier = Modifier.size(4.dp).clip(RoundedCornerShape(50)).background(Color(0xFF4285F4)))
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Box(modifier = Modifier.size(4.dp).clip(RoundedCornerShape(50)).background(Color(0xFFEA4335)))
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Box(modifier = Modifier.size(4.dp).clip(RoundedCornerShape(50)).background(Color(0xFFFBBC05)))
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Box(modifier = Modifier.size(4.dp).clip(RoundedCornerShape(50)).background(Color(0xFF34A853)))
                                    }

                                    Text(
                                        text = "${promptInput.length} characters",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                    )
                                }
                            }
                        }

                         // Section 2: Quick starters (inline bento-styled container or row)
                        Column {
                            Text(
                                text = MultiLang.get(selectedLanguage, "quick_templates").uppercase(),
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 4.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                templates.forEach { template ->
                                    Card(
                                        modifier = Modifier
                                            .clickable {
                                                viewModel.updatePromptInput(template.prompt)
                                                viewModel.updateContentType(template.contentType)
                                                viewModel.updateTone(template.tone)
                                            },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                        ),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    ) {
                                        Text(
                                            text = "${template.title} (${template.tone})",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        // Section 3: Row of Bento Selection Boxes
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Format selector tile
                            Card(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { showFormatSheet = true }
                                    .testTag("content_type_selector"),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = MultiLang.get(selectedLanguage, "format_label").uppercase(),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        letterSpacing = 1.sp
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val curFormat = contentTypes.find { it.name == selectedContentType }
                                        Text(
                                            text = "${curFormat?.emoji ?: "📧"} $selectedContentType",
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                        Icon(
                                            imageVector = Icons.Default.ArrowDropDown,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                            // Tone selector tile
                            Card(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { showToneSheet = true }
                                    .testTag("tone_selector"),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = MultiLang.get(selectedLanguage, "tone_label").uppercase(),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        letterSpacing = 1.sp
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val curTone = tones.find { it.name == selectedTone }
                                        Text(
                                            text = "${curTone?.emoji ?: "👔"} $selectedTone",
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                        Icon(
                                            imageVector = Icons.Default.ArrowDropDown,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                            // Language selector tile
                            Card(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { showLanguageSheet = true }
                                    .testTag("language_selector"),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = MultiLang.get(selectedLanguage, "language_label").uppercase(),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        letterSpacing = 1.sp
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val curLang = appLanguages.find { it.name == selectedLanguage }
                                        Text(
                                            text = "${curLang?.flag ?: "🌐"} $selectedLanguage",
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                        Icon(
                                            imageVector = Icons.Default.ArrowDropDown,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Generate Button
                        val hasApiKey = BuildConfig.GEMINI_API_KEY.isNotEmpty() && (BuildConfig.GEMINI_API_KEY != "MY_GEMINI_API_KEY")

                        Button(
                            onClick = {
                                if (!hasApiKey) {
                                    Toast.makeText(context, "API Key is missing! Go to Secrets panel to set GEMINI_API_KEY", Toast.LENGTH_LONG).show()
                                } else {
                                    viewModel.generateDraft()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("generate_button"),
                            shape = RoundedCornerShape(28.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (hasApiKey) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.error,
                                contentColor = if (hasApiKey) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onError
                            )
                        ) {
                            if (uiState is UiState.Loading) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.5.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(MultiLang.get(selectedLanguage, "generating_btn"), fontWeight = FontWeight.Bold)
                            } else {
                                Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = if (hasApiKey) MultiLang.get(selectedLanguage, "generate_btn") else "⚠️ API Key Configuration Needed",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    letterSpacing = 0.2.sp
                                )
                            }
                        }

                        // Direct WhatsApp Messenger Button/Card
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    activeSendDraftText = promptInput
                                    showWhatsAppSheet = true
                                }
                                .testTag("whatsapp_direct_card"),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(Color(0xFF25D366), RoundedCornerShape(20.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Chat,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "DIRECT WHATSAPP SENDER",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        letterSpacing = 1.sp
                                    )
                                    Text(
                                        text = "Draft and send messages to device contacts",
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.ArrowForward,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Direct Email Sender Button/Card
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    activeSendDraftText = promptInput
                                    emailSubjectText = if (promptInput.isNotEmpty()) {
                                        "Draftly Email: ${promptInput.take(25)}..."
                                    } else {
                                        "Draftly Auto Email"
                                    }
                                    showEmailSheet = true
                                }
                                .testTag("email_direct_card"),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f)
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(MaterialTheme.colorScheme.tertiary, RoundedCornerShape(20.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Email,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onTertiary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "DIRECT EMAIL SENDER",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.tertiary,
                                            letterSpacing = 1.sp
                                        )
                                        if (isEmailConnected) {
                                            Box(
                                                modifier = Modifier
                                                    .background(Color(0xFF25D366).copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .background(Color(0xFF25D366), RoundedCornerShape(3.dp))
                                                    )
                                                    Text(
                                                        text = "CONNECTED",
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color(0xFF1E8E42)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Text(
                                        text = "Send automatically generated emails to contacts",
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.ArrowForward,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Direct Instagram Direct Messenger Card
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    activeSendDraftText = promptInput
                                    showInstagramSheet = true
                                }
                                .testTag("instagram_direct_card"),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(Color(0xFFE1306C), RoundedCornerShape(20.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CameraAlt,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "DIRECT INSTAGRAM DM SENDER",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = Color(0xFFE1306C),
                                        letterSpacing = 1.sp
                                    )
                                    Text(
                                        text = "Automatically generated sends messages directly on Instagram DMs",
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.ArrowForward,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Direct Twitter DM Sender Card
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    activeSendDraftText = promptInput
                                    showTwitterSheet = true
                                }
                                .testTag("twitter_direct_card"),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f)
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(Color(0xFF1DA1F2), RoundedCornerShape(20.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "DIRECT TWITTER DM SENDER",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = Color(0xFF1DA1F2),
                                        letterSpacing = 1.sp
                                    )
                                    Text(
                                        text = "Automatically generated sends messages directly on Twitter DMs",
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.ArrowForward,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // API Key missing hint
                        if (!hasApiKey) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "To start generating drafts, please input your real API Key inside the platform secrets panel using the variable name GEMINI_API_KEY or consult setting guidelines.",
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(14.dp),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        // UI Result Section
                        AnimatedContent(
                            targetState = uiState,
                            transitionSpec = {
                                slideInVertically { height -> height / 2 } + fadeIn() togetherWith
                                        slideOutVertically { height -> -height / 2 } + fadeOut()
                            },
                            label = "result_animation"
                        ) { state ->
                            when (state) {
                                is UiState.Success -> {
                                    var editedText by remember { mutableStateOf(state.text) }
                                    var isEditing by remember { mutableStateOf(false) }

                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("output_card"),
                                        shape = RoundedCornerShape(28.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.primary // Bold Lavender Bento Color (#D0BCFF)
                                        )
                                    ) {
                                        Column(modifier = Modifier.padding(20.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "GENERATED DRAFT",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f),
                                                    letterSpacing = 1.sp
                                                )
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    val typeEmoji = contentTypes.find { it.name == selectedContentType }?.emoji ?: "📧"
                                                    val toneEmoji = tones.find { it.name == selectedTone }?.emoji ?: "👔"
                                                    Text(
                                                        text = "$typeEmoji $selectedContentType  •  $toneEmoji $selectedTone",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                                                    )
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(14.dp))

                                            if (isEditing) {
                                                OutlinedTextField(
                                                    value = editedText,
                                                    onValueChange = { editedText = it },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(min = 160.dp)
                                                        .testTag("edit_output_field"),
                                                    shape = RoundedCornerShape(16.dp),
                                                    colors = OutlinedTextFieldDefaults.colors(
                                                        focusedContainerColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.05f),
                                                        unfocusedContainerColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.05f),
                                                        focusedBorderColor = MaterialTheme.colorScheme.onPrimary,
                                                        unfocusedBorderColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.4f),
                                                        focusedTextColor = MaterialTheme.colorScheme.onPrimary,
                                                        unfocusedTextColor = MaterialTheme.colorScheme.onPrimary
                                                    )
                                                )
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.End
                                                ) {
                                                    Button(
                                                        onClick = {
                                                            isEditing = false
                                                            viewModel.setEditState(editedText)
                                                        },
                                                        colors = ButtonDefaults.buttonColors(
                                                            containerColor = MaterialTheme.colorScheme.onPrimary,
                                                            contentColor = MaterialTheme.colorScheme.primary
                                                        ),
                                                        shape = RoundedCornerShape(12.dp)
                                                    ) {
                                                        Text("Done Editing", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                    }
                                                }
                                            } else {
                                                SelectionContainer {
                                                    Text(
                                                        text = editedText,
                                                        fontSize = 15.sp,
                                                        color = MaterialTheme.colorScheme.onPrimary,
                                                        fontWeight = FontWeight.Medium,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .background(
                                                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.08f),
                                                                shape = RoundedCornerShape(16.dp)
                                                            )
                                                            .padding(16.dp)
                                                            .testTag("generated_output_text"),
                                                        lineHeight = 22.sp
                                                    )
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(16.dp))

                                            // Action Buttons Toolbar
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier.weight(1f, fill = false).horizontalScroll(rememberScrollState())
                                                ) {
                                                    // 1. Copy Action Button with visual feedback
                                                    var isCopied by remember { mutableStateOf(false) }

                                                    LaunchedEffect(isCopied) {
                                                        if (isCopied) {
                                                            delay(2000)
                                                            isCopied = false
                                                        }
                                                    }

                                                    Button(
                                                        onClick = {
                                                            clipboardManager.setText(AnnotatedString(editedText))
                                                            isCopied = true
                                                            Toast.makeText(context, "Copied to clipboard!", Toast.LENGTH_SHORT).show()
                                                        },
                                                        colors = ButtonDefaults.buttonColors(
                                                            containerColor = if (isCopied) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onPrimary,
                                                            contentColor = if (isCopied) Color.White else MaterialTheme.colorScheme.primary
                                                        ),
                                                        shape = RoundedCornerShape(20.dp),
                                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                                        modifier = Modifier
                                                            .height(40.dp)
                                                            .testTag("copy_button")
                                                    ) {
                                                        AnimatedContent(
                                                            targetState = isCopied,
                                                            transitionSpec = {
                                                                fadeIn() togetherWith fadeOut()
                                                            },
                                                            label = "copy_animation"
                                                        ) { copied ->
                                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                                Icon(
                                                                    imageVector = if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                                                                    contentDescription = "Copy text to clipboard",
                                                                    modifier = Modifier.size(16.dp)
                                                                )
                                                                Spacer(modifier = Modifier.width(6.dp))
                                                                Text(
                                                                    text = if (copied) "Copied!" else "Copy to Clipboard",
                                                                    fontWeight = FontWeight.Bold,
                                                                    fontSize = 12.sp
                                                                )
                                                            }
                                                        }
                                                    }

                                                    // 2. Edit Action
                                                    IconButton(
                                                        onClick = { isEditing = !isEditing },
                                                        modifier = Modifier
                                                            .size(40.dp)
                                                            .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.1f), RoundedCornerShape(20.dp))
                                                            .testTag("edit_button")
                                                    ) {
                                                        Icon(
                                                            imageVector = if (isEditing) Icons.Default.Check else Icons.Default.Edit,
                                                            contentDescription = "Edit Toggle",
                                                            tint = MaterialTheme.colorScheme.onPrimary,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }

                                                    // 3. Save draft to history
                                                    var isSaved by remember { mutableStateOf(false) }
                                                    IconButton(
                                                        onClick = {
                                                            viewModel.saveDraft(editedText)
                                                            isSaved = true
                                                            Toast.makeText(context, "Draft Saved to Library!", Toast.LENGTH_SHORT).show()
                                                        },
                                                        enabled = !isSaved,
                                                        modifier = Modifier
                                                            .size(40.dp)
                                                            .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.1f), RoundedCornerShape(20.dp))
                                                            .testTag("save_button")
                                                    ) {
                                                        Icon(
                                                            imageVector = if (isSaved) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                                            contentDescription = "Save draft",
                                                            tint = if (isSaved) Color(0xFFFF4081) else MaterialTheme.colorScheme.onPrimary,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }

                                                    // 4. Regenerate Option
                                                    IconButton(
                                                        onClick = {
                                                            viewModel.generateDraft()
                                                        },
                                                        modifier = Modifier
                                                            .size(40.dp)
                                                            .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.1f), RoundedCornerShape(20.dp))
                                                            .testTag("regenerate_button")
                                                    ) {
                                                        Icon(Icons.Default.Refresh, contentDescription = "Regenerate text", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                                                     }

                                                     // Email option
                                                     IconButton(
                                                         onClick = {
                                                             activeSendDraftText = editedText
                                                             emailSubjectText = if (promptInput.isNotEmpty()) {
                                                                 "Draftly Email: ${promptInput.take(25)}..."
                                                             } else {
                                                                 "Draftly Generated Email"
                                                             }
                                                             showEmailSheet = true
                                                         },
                                                         modifier = Modifier
                                                             .size(40.dp)
                                                             .background(MaterialTheme.colorScheme.tertiary, RoundedCornerShape(20.dp))
                                                             .testTag("email_button")
                                                     ) {
                                                         Icon(
                                                             imageVector = Icons.Default.Email,
                                                             contentDescription = "Send via Email",
                                                             tint = MaterialTheme.colorScheme.onTertiary,
                                                             modifier = Modifier.size(18.dp)
                                                         )
                                                     }

                                                     Spacer(modifier = Modifier.width(6.dp))

                                                     // WhatsApp option
                                                     IconButton(
                                                         onClick = {
                                                             activeSendDraftText = editedText
                                                             showWhatsAppSheet = true
                                                         },
                                                         modifier = Modifier
                                                             .size(40.dp)
                                                             .background(Color(0xFF25D366), RoundedCornerShape(20.dp))
                                                             .testTag("whatsapp_button")
                                                     ) {
                                                         Icon(
                                                             imageVector = Icons.AutoMirrored.Filled.Chat,
                                                             contentDescription = "Send via WhatsApp",
                                                             tint = Color.White,
                                                             modifier = Modifier.size(18.dp)
                                                         )
                                                    }

                                                    Spacer(modifier = Modifier.width(6.dp))

                                                    // Instagram option
                                                    IconButton(
                                                        onClick = {
                                                            activeSendDraftText = editedText
                                                            showInstagramSheet = true
                                                        },
                                                        modifier = Modifier
                                                            .size(40.dp)
                                                            .background(Color(0xFFE1306C), RoundedCornerShape(20.dp))
                                                            .testTag("instagram_button")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.CameraAlt,
                                                            contentDescription = "Send via Instagram",
                                                            tint = Color.White,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }

                                                    Spacer(modifier = Modifier.width(6.dp))

                                                    // Twitter option
                                                    IconButton(
                                                        onClick = {
                                                            activeSendDraftText = editedText
                                                            showTwitterSheet = true
                                                        },
                                                        modifier = Modifier
                                                            .size(40.dp)
                                                            .background(Color(0xFF1DA1F2), RoundedCornerShape(20.dp))
                                                            .testTag("twitter_button")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                                            contentDescription = "Send via Twitter DM",
                                                            tint = Color.White,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }

                                                // 5. Shared Pitch Button
                                                Button(
                                                    onClick = {
                                                        val sendIntent = Intent().apply {
                                                            action = Intent.ACTION_SEND
                                                            putExtra(Intent.EXTRA_TEXT, editedText)
                                                            type = "text/plain"
                                                        }
                                                        val shareIntent = Intent.createChooser(sendIntent, "Share Draft")
                                                        context.startActivity(shareIntent)
                                                    },
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = MaterialTheme.colorScheme.onPrimary,
                                                        contentColor = MaterialTheme.colorScheme.primary
                                                    ),
                                                    shape = RoundedCornerShape(16.dp),
                                                    modifier = Modifier.testTag("share_button")
                                                ) {
                                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Share Draft", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                }
                                            }
                                        }
                                    }
                                }

                                is UiState.Error -> {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.errorContainer
                                        ),
                                        shape = RoundedCornerShape(24.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(18.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.Error,
                                                    contentDescription = "Error icon",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = "Response Failed",
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onErrorContainer
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = (state as UiState.Error).message,
                                                fontSize = 13.sp,
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        }
                                    }
                                }

                                else -> {
                                    // Idle: Suggest action in a minimal Bento box
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(24.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surface
                                        ),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 24.dp, vertical = 32.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.AutoAwesome,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                                    modifier = Modifier.size(36.dp)
                                                )
                                                Text(
                                                    "Draftly will automatically build your message",
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }


                } else if (targetTab == 1) {
                    // TAB 2: GEMINI CHATBOT (MULTI-TURN AI ASSISTANT)
                    GeminiChatScreen(
                        viewModel = viewModel,
                        onUseAsDraft = { text ->
                            viewModel.setEditState(text)
                            selectedTab = 0
                        }
                    )
                } else {
                    // TAB 3: LIBRARY / HISTORIC GENERATIONS
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search drafts, prompts, types...") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_history_field"),
                            shape = RoundedCornerShape(12.dp),
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true
                        )

                        // Segmented buttons for Favorites vs Automatic Gen History Logs
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                    .padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                // Favorites Tab Button
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (historySubTab == 0) MaterialTheme.colorScheme.primary else Color.Transparent)
                                        .clickable { historySubTab = 0 }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Favorite,
                                            contentDescription = null,
                                            tint = if (historySubTab == 0) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = MultiLang.get(selectedLanguage, "tab_sub_saved"),
                                            color = if (historySubTab == 0) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                // Auto Gen Logs Tab Button
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (historySubTab == 1) MaterialTheme.colorScheme.primary else Color.Transparent)
                                        .clickable { historySubTab = 1 }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = if (historySubTab == 1) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = MultiLang.get(selectedLanguage, "tab_sub_history"),
                                            color = if (historySubTab == 1) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            // Show Quick Clear Log button for automatic history log
                            if (historySubTab == 1 && generatedHistory.isNotEmpty()) {
                                Spacer(modifier = Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = {
                                        viewModel.clearAllHistory()
                                        Toast.makeText(context, "Cleared generation logs!", Toast.LENGTH_SHORT).show()
                                    },
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Clear all log", modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text(MultiLang.get(selectedLanguage, "clear_logs_btn"), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        if (historySubTab == 1) {
                            // Splendid informative banner highlighting duplicate prevention rule is working live
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.06f)
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp).padding(top = 2.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = MultiLang.get(selectedLanguage, "dup_prevent_active"),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = MultiLang.get(selectedLanguage, "dup_prevent_desc"),
                                            fontSize = 9.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            lineHeight = 13.sp
                                        )
                                    }
                                }
                            }
                        }

                        if (historySubTab == 0) {
                            val filteredDrafts = savedDrafts.filter {
                            it.prompt.contains(searchQuery, ignoreCase = true) ||
                                    it.generatedText.contains(searchQuery, ignoreCase = true) ||
                                    it.contentType.contains(searchQuery, ignoreCase = true) ||
                                    it.tone.contains(searchQuery, ignoreCase = true)
                        }

                        if (filteredDrafts.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Default.HistoryToggleOff,
                                        contentDescription = null,
                                        modifier = Modifier.size(50.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = if (searchQuery.isNotEmpty()) MultiLang.get(selectedLanguage, "search_no_match") else MultiLang.get(selectedLanguage, "empty_history"),
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(filteredDrafts, key = { it.id }) { draft ->
                                    val formattedDate = remember(draft.timestamp) {
                                        val sdf = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
                                        sdf.format(Date(draft.timestamp))
                                    }

                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("saved_draft_card_${draft.id}"),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                        ),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    SuggestionChip(
                                                        onClick = {},
                                                        label = { Text(draft.contentType, fontSize = 11.sp) },
                                                        shape = RoundedCornerShape(6.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    SuggestionChip(
                                                        onClick = {},
                                                        label = { Text(draft.tone, fontSize = 11.sp) },
                                                        shape = RoundedCornerShape(6.dp)
                                                    )
                                                }
                                                Text(
                                                    text = formattedDate,
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                                )
                                            }

                                            if (draft.prompt.isNotEmpty()) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = "Prompt: ${draft.prompt}",
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 12.sp,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1,
                                                    modifier = Modifier.padding(horizontal = 4.dp)
                                                )
                                            }

                                            Spacer(modifier = Modifier.height(10.dp))

                                            SelectionContainer {
                                                Text(
                                                    text = draft.generatedText,
                                                    fontSize = 14.sp,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .background(
                                                            color = MaterialTheme.colorScheme.surface,
                                                            shape = RoundedCornerShape(6.dp)
                                                        )
                                                        .padding(10.dp),
                                                    lineHeight = 20.sp
                                                )
                                            }

                                            Spacer(modifier = Modifier.height(10.dp))

                                            // History card actions
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.End
                                            ) {
                                                var isDraftCopied by remember { mutableStateOf(false) }
                                                LaunchedEffect(isDraftCopied) {
                                                    if (isDraftCopied) {
                                                        delay(2000)
                                                        isDraftCopied = false
                                                    }
                                                }
                                                IconButton(
                                                    onClick = {
                                                        clipboardManager.setText(AnnotatedString(draft.generatedText))
                                                        isDraftCopied = true
                                                        Toast.makeText(context, "Copied to clipboard!", Toast.LENGTH_SHORT).show()
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = if (isDraftCopied) Icons.Default.Check else Icons.Default.ContentCopy,
                                                        contentDescription = "Copy text",
                                                        tint = if (isDraftCopied) Color(0xFF2E7D32) else LocalContentColor.current,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }

                                                IconButton(
                                                    onClick = {
                                                        val sendIntent = Intent().apply {
                                                            action = Intent.ACTION_SEND
                                                            putExtra(Intent.EXTRA_TEXT, draft.generatedText)
                                                            type = "text/plain"
                                                        }
                                                        context.startActivity(Intent.createChooser(sendIntent, "Share Draft"))
                                                    }
                                                ) {
                                                    Icon(Icons.Default.Share, contentDescription = "Share text", modifier = Modifier.size(20.dp))
                                                 }

                                                 IconButton(
                                                     onClick = {
                                                         activeSendDraftText = draft.generatedText
                                                         emailSubjectText = if (draft.prompt.isNotEmpty()) {
                                                             "Draftly Email: ${draft.prompt.take(25)}..."
                                                         } else {
                                                             "Draftly Generated Email"
                                                         }
                                                         showEmailSheet = true
                                                     }
                                                 ) {
                                                     Icon(
                                                         imageVector = Icons.Default.Email,
                                                         contentDescription = "Send via Email",
                                                         tint = MaterialTheme.colorScheme.primary,
                                                         modifier = Modifier.size(20.dp)
                                                     )
                                                }

                                                IconButton(
                                                    onClick = {
                                                        activeSendDraftText = draft.generatedText
                                                        showWhatsAppSheet = true
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.Chat,
                                                        contentDescription = "Send via WhatsApp",
                                                        tint = Color(0xFF25D366),
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }

                                                IconButton(
                                                    onClick = {
                                                        activeSendDraftText = draft.generatedText
                                                        showInstagramSheet = true
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.CameraAlt,
                                                        contentDescription = "Send via Instagram",
                                                        tint = Color(0xFFE1306C),
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }

                                                IconButton(
                                                    onClick = {
                                                        activeSendDraftText = draft.generatedText
                                                        showTwitterSheet = true
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                                        contentDescription = "Send via Twitter DM",
                                                        tint = Color(0xFF1DA1F2),
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }

                                                IconButton(
                                                    onClick = {
                                                        viewModel.deleteDraft(draft)
                                                        Toast.makeText(context, "Deleted draft", Toast.LENGTH_SHORT).show()
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Delete,
                                                        contentDescription = "Delete",
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        
                        } // Closures of historySubTab == 0

                        if (historySubTab == 1) {
                            val filteredHistory = generatedHistory.filter {
                                it.prompt.contains(searchQuery, ignoreCase = true) ||
                                        it.generatedText.contains(searchQuery, ignoreCase = true) ||
                                        it.contentType.contains(searchQuery, ignoreCase = true) ||
                                        it.tone.contains(searchQuery, ignoreCase = true)
                            }

                            if (filteredHistory.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(
                                            imageVector = Icons.Default.HistoryToggleOff,
                                            contentDescription = null,
                                            modifier = Modifier.size(50.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = if (searchQuery.isNotEmpty()) MultiLang.get(selectedLanguage, "search_no_match") else MultiLang.get(selectedLanguage, "empty_logs"),
                                            fontSize = 14.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(filteredHistory, key = { it.id }) { log ->
                                        val formattedDate = remember(log.timestamp) {
                                            val sdf = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
                                            sdf.format(Date(log.timestamp))
                                        }

                                        Card(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("history_log_card_${log.id}"),
                                            shape = RoundedCornerShape(14.dp),
                                            colors = CardDefaults.cardColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                            ),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                        ) {
                                            Column(modifier = Modifier.padding(14.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        SuggestionChip(
                                                            onClick = {},
                                                            label = { Text(log.contentType, fontSize = 11.sp) },
                                                            shape = RoundedCornerShape(6.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        SuggestionChip(
                                                            onClick = {},
                                                            label = { Text(log.tone, fontSize = 11.sp) },
                                                            shape = RoundedCornerShape(6.dp)
                                                        )
                                                    }
                                                    Text(
                                                        text = formattedDate,
                                                        fontSize = 11.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                                    )
                                                }

                                                if (log.prompt.isNotEmpty()) {
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text(
                                                        text = "Prompt: ${log.prompt}",
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = 12.sp,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        maxLines = 1,
                                                        modifier = Modifier.padding(horizontal = 4.dp)
                                                    )
                                                }

                                                Spacer(modifier = Modifier.height(10.dp))

                                                SelectionContainer {
                                                    Text(
                                                        text = log.generatedText,
                                                        fontSize = 14.sp,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .background(
                                                                color = MaterialTheme.colorScheme.surface,
                                                                shape = RoundedCornerShape(6.dp)
                                                            )
                                                            .padding(10.dp),
                                                        lineHeight = 20.sp
                                                    )
                                                }

                                                Spacer(modifier = Modifier.height(10.dp))

                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.End
                                                ) {
                                                    var isLogCopied by remember { mutableStateOf(false) }
                                                    LaunchedEffect(isLogCopied) {
                                                        if (isLogCopied) {
                                                            delay(2000)
                                                            isLogCopied = false
                                                        }
                                                    }
                                                    IconButton(
                                                        onClick = {
                                                            clipboardManager.setText(AnnotatedString(log.generatedText))
                                                            isLogCopied = true
                                                            Toast.makeText(context, "Copied to clipboard!", Toast.LENGTH_SHORT).show()
                                                        }
                                                    ) {
                                                        Icon(
                                                            imageVector = if (isLogCopied) Icons.Default.Check else Icons.Default.ContentCopy,
                                                            contentDescription = "Copy text",
                                                            tint = if (isLogCopied) Color(0xFF2E7D32) else LocalContentColor.current,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }

                                                    IconButton(
                                                        onClick = {
                                                            val sendIntent = Intent().apply {
                                                                action = Intent.ACTION_SEND
                                                                putExtra(Intent.EXTRA_TEXT, log.generatedText)
                                                                type = "text/plain"
                                                            }
                                                            context.startActivity(Intent.createChooser(sendIntent, "Share Draft"))
                                                        }
                                                    ) {
                                                        Icon(Icons.Default.Share, contentDescription = "Share text", modifier = Modifier.size(20.dp))
                                                    }

                                                    IconButton(
                                                        onClick = {
                                                            activeSendDraftText = log.generatedText
                                                            emailSubjectText = if (log.prompt.isNotEmpty()) {
                                                                "Draftly Email: ${log.prompt.take(25)}..."
                                                            } else {
                                                                "Draftly Generated Email"
                                                            }
                                                            showEmailSheet = true
                                                        }
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Email,
                                                            contentDescription = "Send via Email",
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }

                                                    IconButton(
                                                        onClick = {
                                                            activeSendDraftText = log.generatedText
                                                            showWhatsAppSheet = true
                                                        }
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.AutoMirrored.Filled.Chat,
                                                            contentDescription = "Send via WhatsApp",
                                                            tint = Color(0xFF25D366),
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }

                                                    IconButton(
                                                        onClick = {
                                                            activeSendDraftText = log.generatedText
                                                            showInstagramSheet = true
                                                        }
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.CameraAlt,
                                                            contentDescription = "Send via Instagram",
                                                            tint = Color(0xFFE1306C),
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }

                                                    IconButton(
                                                        onClick = {
                                                            activeSendDraftText = log.generatedText
                                                            showTwitterSheet = true
                                                        }
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                                            contentDescription = "Send via Twitter DM",
                                                            tint = Color(0xFF1DA1F2),
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }

                                                    IconButton(
                                                        onClick = {
                                                            viewModel.deleteHistory(log)
                                                            Toast.makeText(context, "Deleted history log", Toast.LENGTH_SHORT).show()
                                                        }
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Delete,
                                                            contentDescription = "Delete",
                                                            tint = MaterialTheme.colorScheme.error,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showToneSheet) {
        ModalBottomSheet(
            onDismissRequest = { showToneSheet = false },
            sheetState = toneSheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp, start = 20.dp, end = 20.dp)
            ) {
                Text(
                    text = "CHOOSE COMMUNICATION TONE",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 16.dp),
                    letterSpacing = 1.sp
                )
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(tones) { tone ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.updateTone(tone.name)
                                    showToneSheet = false
                                },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (selectedTone == tone.name)
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                else
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (selectedTone == tone.name) MaterialTheme.colorScheme.primary else Color.Transparent
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(tone.emoji, fontSize = 20.sp, modifier = Modifier.padding(end = 12.dp))
                                Text(
                                    text = tone.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = if (selectedTone == tone.name) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFormatSheet) {
        ModalBottomSheet(
            onDismissRequest = { showFormatSheet = false },
            sheetState = formatSheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp, start = 20.dp, end = 20.dp)
            ) {
                Text(
                    text = "CHOOSE FORMAT STRUCTURE",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 16.dp),
                    letterSpacing = 1.sp
                )
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(contentTypes) { format ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.updateContentType(format.name)
                                    showFormatSheet = false
                                },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (selectedContentType == format.name)
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                else
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (selectedContentType == format.name) MaterialTheme.colorScheme.primary else Color.Transparent
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = format.icon,
                                    contentDescription = null,
                                    tint = if (selectedContentType == format.name) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "${format.emoji} ${format.name}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = if (selectedContentType == format.name) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLanguageSheet) {
        ModalBottomSheet(
            onDismissRequest = { showLanguageSheet = false },
            sheetState = languageSheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp, start = 20.dp, end = 20.dp)
            ) {
                Text(
                    text = "SELECT APPLICATION & OUTPUT LANGUAGE",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 16.dp),
                    letterSpacing = 1.sp
                )
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(appLanguages) { lang ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.updateLanguage(lang.name)
                                    showLanguageSheet = false
                                },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (selectedLanguage == lang.name)
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                else
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (selectedLanguage == lang.name) MaterialTheme.colorScheme.primary else Color.Transparent
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(lang.flag, fontSize = 24.sp, modifier = Modifier.padding(end = 12.dp))
                                Column {
                                    Text(
                                        text = lang.localName,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = if (selectedLanguage == lang.name) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (lang.name != lang.localName) {
                                        Text(
                                            text = lang.name,
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showVoiceSheet) {
        val micActivityContext = LocalContext.current
        var voiceStatusMessage by remember { mutableStateOf("") }
        var isRecognizerInitError by remember { mutableStateOf(false) }

        // Initialize SpeechRecognizer safely inside DisposableEffect
        DisposableEffect(key1 = showVoiceSheet) {
            val speechRecognizer = try {
                if (SpeechRecognizer.isRecognitionAvailable(micActivityContext)) {
                    SpeechRecognizer.createSpeechRecognizer(micActivityContext)
                } else {
                    null
                }
            } catch (e: Throwable) {
                null
            }

            if (speechRecognizer == null) {
                isRecognizerInitError = true
                voiceStatusMessage = "Google speech assistant service not currently active. Typing simulator enabled."
            } else {
                val recognitionListener = object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        voiceIsListening = true
                        voiceStatusMessage = MultiLang.get(selectedLanguage, "voice_listening")
                    }

                    override fun onBeginningOfSpeech() {
                        voiceIsListening = true
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        voiceRmsDb = (rmsdB + 2f).coerceIn(0f, 15f)
                    }

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        voiceIsListening = false
                        voiceStatusMessage = MultiLang.get(selectedLanguage, "voice_stopped")
                    }

                    override fun onError(error: Int) {
                        voiceIsListening = false
                        val errorString = when (error) {
                            SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
                            SpeechRecognizer.ERROR_CLIENT -> "Client-side error"
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permission missing"
                            SpeechRecognizer.ERROR_NETWORK -> "Network error"
                            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network timeout"
                            SpeechRecognizer.ERROR_NO_MATCH -> "No speech matched"
                            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Google assistant is busy"
                            SpeechRecognizer.ERROR_SERVER -> "Cloud server error"
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Speech timeout. Speak closer to your microphone."
                            else -> "Assistant connection error"
                        }
                        voiceStatusMessage = "Notification: $errorString"
                    }

                    override fun onResults(results: Bundle?) {
                        voiceIsListening = false
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        if (!matches.isNullOrEmpty()) {
                            val finalSpeech = matches[0]
                            voiceTextResult = if (voiceTextResult.isEmpty()) finalSpeech else "$voiceTextResult $finalSpeech"
                            
                            if (voiceAutoSubmit) {
                                viewModel.updatePromptInput(voiceTextResult)
                                viewModel.generateDraft()
                                showVoiceSheet = false
                            }
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        if (!matches.isNullOrEmpty()) {
                            val currentInput = matches[0]
                            if (currentInput.isNotEmpty()) {
                                voiceTextResult = currentInput
                            }
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                }

                speechRecognizer.setRecognitionListener(recognitionListener)

                try {
                    val recognizerIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        val langTag = when (selectedLanguage) {
                            "Hindi" -> "hi-IN"
                            "Marathi" -> "mr-IN"
                            else -> "en-US"
                        }
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag)
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, langTag)
                        putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, langTag)
                        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                    }
                    speechRecognizer.startListening(recognizerIntent)
                    voiceIsListening = true
                } catch (e: Throwable) {
                    isRecognizerInitError = true
                    voiceStatusMessage = "Google Assistant is unavailable. Simulator keyboard enabled."
                }
            }

            onDispose {
                try {
                    speechRecognizer?.stopListening()
                } catch (t: Throwable) {
                    t.printStackTrace()
                }
                try {
                    speechRecognizer?.destroy()
                } catch (t: Throwable) {
                    t.printStackTrace()
                }
            }
        }

        ModalBottomSheet(
            onDismissRequest = { showVoiceSheet = false },
            sheetState = voiceSheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp, start = 20.dp, end = 20.dp)
            ) {
                // Header of Google assistant voice
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp).padding(end = 4.dp)
                        )
                        Text(
                            text = MultiLang.get(selectedLanguage, "voice_sheet_title"),
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    // Google voice colored circles
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(modifier = Modifier.size(6.dp).clip(RoundedCornerShape(50)).background(Color(0xFF4285F4)))
                        Box(modifier = Modifier.size(6.dp).clip(RoundedCornerShape(50)).background(Color(0xFFEA4335)))
                        Box(modifier = Modifier.size(6.dp).clip(RoundedCornerShape(50)).background(Color(0xFFFBBC05)))
                        Box(modifier = Modifier.size(6.dp).clip(RoundedCornerShape(50)).background(Color(0xFF34A853)))
                    }
                }

                Text(
                    text = MultiLang.get(selectedLanguage, "voice_intro_desc"),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                // Real-time audio pulsating circular visualizer
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (voiceIsListening) "🎙️ ACTIVE RECORDING" else "🔇 LOCAL RECORDER PAUSED",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (voiceIsListening) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        // Wave animation Row or Pulsing Circles
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.height(64.dp)
                        ) {
                            val pulseLevel = if (voiceIsListening) voiceRmsDb else 2f
                            // 5 colorful bars styled like assistant
                            val heights = listOf(pulseLevel * 3 + 8, pulseLevel * 4 + 14, pulseLevel * 2 + 18, pulseLevel * 4 + 10, pulseLevel * 3 + 6)
                            val colors = listOf(Color(0xFF4285F4), Color(0xFFEA4335), Color(0xFFFBBC05), Color(0xFF34A853), Color(0xFF4285F4))
                            
                            heights.forEachIndexed { idx, h ->
                                val animatedHeight by animateDpAsState(
                                    targetValue = h.coerceIn(4f, 60f).dp,
                                    label = "amplitude_wave_$idx"
                                )
                                Box(
                                    modifier = Modifier
                                        .width(6.dp)
                                        .height(animatedHeight)
                                        .clip(RoundedCornerShape(50))
                                        .background(colors[idx])
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (voiceStatusMessage.isNotEmpty()) voiceStatusMessage else "Awaiting continuous voice commands...",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Transcription preview box
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(115.dp)
                        .padding(bottom = 12.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Box(modifier = Modifier.padding(16.dp).fillMaxSize()) {
                        if (voiceTextResult.isEmpty()) {
                            Text(
                                text = "Speak clearly to dictate. Your transcribed text appears here dynamically...",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            )
                        } else {
                            Text(
                                text = voiceTextResult,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Simulated Test Commands for fallback testing
                Text(
                    text = "SIMULATED DICTATION (TAP TO EMULATE / PROTOTYPE SPOKEN TEXT)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 8.dp),
                    letterSpacing = 0.8.sp
                )
                
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val quickPhrases = when (selectedLanguage) {
                        "Hindi" -> listOf(
                            "कॉलेज छुट्टी के लिए आवेदन पत्र",
                            "व्हाट्सएप पर बधाई संदेश लिखना"
                        )
                        "Marathi" -> listOf(
                            "कार्यालय रजेचा अर्ज आणि ई-मेल पाठवा",
                            "मित्राला वाढीव दिवसाच्या हार्दिक शुभेच्छा"
                        )
                        else -> listOf(
                            "Sick leave email for my college manager request",
                            "Write formal congratulations thank you note"
                        )
                    }

                    quickPhrases.forEach { text ->
                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    voiceTextResult = text
                                    voiceStatusMessage = "Emulated text input."
                                    if (voiceAutoSubmit) {
                                        viewModel.updatePromptInput(text)
                                        viewModel.generateDraft()
                                        showVoiceSheet = false
                                    }
                                },
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                text = "\"$text\"",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                modifier = Modifier.padding(8.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // Auto submit checkbox
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = voiceAutoSubmit,
                        onCheckedChange = { voiceAutoSubmit = it }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = MultiLang.get(selectedLanguage, "voice_autosubmit"),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Control action buttons (Clear, Start/Stop Speak, Insert Text)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            voiceTextResult = ""
                            voiceStatusMessage = "Dictation cleared."
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(MultiLang.get(selectedLanguage, "voice_clear_btn"), fontSize = 12.sp)
                    }

                    Button(
                        onClick = {
                            if (voiceTextResult.isNotEmpty()) {
                                viewModel.updatePromptInput(voiceTextResult)
                                showVoiceSheet = false
                            } else {
                                Toast.makeText(micActivityContext, "Dictation text is empty. Speak or choose a simulated phrase first.", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(MultiLang.get(selectedLanguage, "voice_insert_btn"), fontSize = 12.sp)
                    }
                }
            }
        }
    }

    if (showEmailSheet) {
        ModalBottomSheet(
            onDismissRequest = { showEmailSheet = false },
            sheetState = emailSheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp, start = 20.dp, end = 20.dp)
            ) {
                // Header Details
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(MaterialTheme.colorScheme.tertiary, RoundedCornerShape(18.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Email,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "CONNECTED EMAIL STATUS",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.tertiary,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "Forward generated draft securely with context",
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), modifier = Modifier.padding(bottom = 16.dp))

                // Connection status card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isEmailConnected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        }
                    ),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (isEmailConnected) Icons.Default.CheckCircle else Icons.Default.Warning,
                            contentDescription = null,
                            tint = if (isEmailConnected) Color(0xFF25D366) else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(24.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isEmailConnected) "Linked Workspace Email" else "Email Workspace Not Linked",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (isEmailConnected) {
                                Text(
                                    text = connectedEmailAddress,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Text(
                                    text = "Tap Connect to link your active email address.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Button(
                            onClick = {
                                if (isEmailConnected) {
                                    isEmailConnected = false
                                } else {
                                    isEmailConnected = true
                                    Toast.makeText(context, "Connected to Workspace successfully!", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isEmailConnected) {
                                    MaterialTheme.colorScheme.outlineVariant
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                contentColor = if (isEmailConnected) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onPrimary
                                }
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.defaultMinSize(minWidth = 1.dp, minHeight = 1.dp)
                        ) {
                            Text(
                                text = if (isEmailConnected) "Disconnect" else "Connect",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (!isEmailConnected) {
                    OutlinedTextField(
                        value = connectedEmailAddress,
                        onValueChange = { connectedEmailAddress = it },
                        label = { Text("Connect Sender Email Address") },
                        placeholder = { Text("your.email@example.com") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .testTag("sender_email_input"),
                        shape = RoundedCornerShape(14.dp),
                        leadingIcon = {
                            Icon(Icons.Default.Email, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        },
                        singleLine = true
                    )
                }

                // Recipient Email Input
                OutlinedTextField(
                    value = emailRecipientAddress,
                    onValueChange = { emailRecipientAddress = it },
                    label = { Text("Recipient Email Address") },
                    placeholder = { Text("e.g. colleague@company.com") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .testTag("email_recipient_field"),
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Email
                    ),
                    leadingIcon = {
                        Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    },
                    trailingIcon = {
                        if (emailRecipientAddress.isNotEmpty()) {
                            IconButton(onClick = { emailRecipientAddress = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear recipient email")
                            }
                        }
                    },
                    singleLine = true
                )

                // Subject Input
                OutlinedTextField(
                    value = emailSubjectText,
                    onValueChange = { emailSubjectText = it },
                    label = { Text("Email Subject") },
                    placeholder = { Text("Add descriptive subject") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                        .testTag("email_subject_field"),
                    shape = RoundedCornerShape(14.dp),
                    leadingIcon = {
                        Icon(Icons.Default.Subject, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    },
                    trailingIcon = {
                        if (emailSubjectText.isNotEmpty()) {
                            IconButton(onClick = { emailSubjectText = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear subject")
                            }
                        }
                    },
                    singleLine = true
                )

                // Contacts Selection
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                ) {
                    Text(
                        text = "DEVICE & DEMO CONTACT EMAILS",
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        letterSpacing = 0.5.sp,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    OutlinedTextField(
                        value = emailContactsSearchQuery,
                        onValueChange = { emailContactsSearchQuery = it },
                        placeholder = { Text("Search name...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .testTag("email_contacts_search"),
                        shape = RoundedCornerShape(12.dp),
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            if (emailContactsSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { emailContactsSearchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                                }
                            }
                        },
                        singleLine = true
                    )

                    val deviceEmailContacts = deviceEmailContactsList

                    if (deviceEmailContacts.isEmpty()) {
                        val demoEmailContacts = listOf(
                            EmailContactInfo("John Colleague", "john.colleague@business.com"),
                            EmailContactInfo("Sarah Manager", "sarah.manager@corporate.com"),
                            EmailContactInfo("HR Recruiting", "hr.team@globalcorp.com"),
                            EmailContactInfo("Acme Client Support", "support@acmecorp.com")
                        ).filter { it.name.contains(emailContactsSearchQuery, ignoreCase = true) || it.email.contains(emailContactsSearchQuery, ignoreCase = true) }

                        LazyColumn(
                            modifier = Modifier.heightIn(max = 135.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(demoEmailContacts) { contact ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            emailRecipientAddress = contact.email
                                        },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.AccountCircle, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(contact.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            Text(contact.email, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 135.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(deviceEmailContacts) { contact ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            emailRecipientAddress = contact.email
                                        },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.AccountCircle, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(contact.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            Text(contact.email, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = {
                        if (!isEmailConnected) {
                            Toast.makeText(context, "Please link your workspace email connection first.", Toast.LENGTH_LONG).show()
                        } else if (emailRecipientAddress.trim().isEmpty()) {
                            Toast.makeText(context, "Please provide a valid recipient email address.", Toast.LENGTH_SHORT).show()
                        } else {
                            try {
                                val intent = Intent(Intent.ACTION_SENDTO).apply {
                                    data = Uri.parse("mailto:")
                                    putExtra(Intent.EXTRA_EMAIL, arrayOf(emailRecipientAddress.trim()))
                                    putExtra(Intent.EXTRA_SUBJECT, emailSubjectText.ifEmpty { "Draftly Auto-Generated Email" })
                                    putExtra(Intent.EXTRA_TEXT, activeSendDraftText)
                                }
                                context.startActivity(Intent.createChooser(intent, "Send Email..."))
                                Toast.makeText(context, "Launching default email workspace app...", Toast.LENGTH_SHORT).show()
                                showEmailSheet = false
                            } catch (e: Exception) {
                                Toast.makeText(context, "Direct mail app not found. Opening general intent share.", Toast.LENGTH_SHORT).show()
                                val shareIntent = Intent().apply {
                                    action = Intent.ACTION_SEND
                                    putExtra(Intent.EXTRA_TEXT, activeSendDraftText)
                                    putExtra(Intent.EXTRA_SUBJECT, emailSubjectText)
                                    type = "text/plain"
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share Draft"))
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("email_launch_button"),
                    shape = RoundedCornerShape(25.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary
                    )
                ) {
                    Icon(Icons.Default.Email, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Auto-Send via Email Client", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }
    }

    if (showWhatsAppSheet) {
        ModalBottomSheet(
            onDismissRequest = { showWhatsAppSheet = false },
            sheetState = whatsAppSheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp, start = 20.dp, end = 20.dp)
            ) {
                // Header Details
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(Color(0xFF25D366), RoundedCornerShape(18.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Chat,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "CONNECTED WHATSAPP SEND",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "Send automatically generated messages",
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), modifier = Modifier.padding(bottom = 16.dp))

                // Manual Mobile Number Input
                OutlinedTextField(
                    value = whatsAppPhoneNumber,
                    onValueChange = { whatsAppPhoneNumber = it },
                    label = { Text("Recipient Phone Number") },
                    placeholder = { Text("e.g. +14155552671") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                        .testTag("whatsapp_phone_field"),
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone
                    ),
                    leadingIcon = {
                        Icon(Icons.Default.Phone, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    },
                    trailingIcon = {
                        if (whatsAppPhoneNumber.isNotEmpty()) {
                            IconButton(onClick = { whatsAppPhoneNumber = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear phone number")
                            }
                        }
                    },
                    singleLine = true
                )

                // Contacts Permission and Finder Section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                ) {
                    Text(
                        text = "DEVICE CONTACTS",
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        letterSpacing = 0.5.sp,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    if (!hasContactsPermission) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            ),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Contacts,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(32.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Permission required to display and pick contact phone numbers automatically.",
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = {
                                        permissionLauncher.launch(android.Manifest.permission.READ_CONTACTS)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary
                                    )
                                ) {
                                    Text("Grant Contacts Access", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        // Contact Search Bar
                        OutlinedTextField(
                            value = contactsSearchQuery,
                            onValueChange = { contactsSearchQuery = it },
                            placeholder = { Text("Search name...") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                                .testTag("contacts_search_field"),
                            shape = RoundedCornerShape(12.dp),
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            trailingIcon = {
                                if (contactsSearchQuery.isNotEmpty()) {
                                    IconButton(onClick = { contactsSearchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear search", modifier = Modifier.size(16.dp))
                                    }
                                }
                            },
                            singleLine = true
                        )

                        val deviceContacts = deviceContactsList

                        if (deviceContacts.isEmpty()) {
                            // Suggest mock contacts for immediate preview convenience
                            Text(
                                text = "Or Tap a Demo Contact Below:",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                            val demoContacts = listOf(
                                ContactInfo("John Colleague", "+1 555-0199"),
                                ContactInfo("Sarah Manager", "+1 555-0144"),
                                ContactInfo("Mom", "+1 555-0123")
                            ).filter { it.name.contains(contactsSearchQuery, ignoreCase = true) }

                            LazyColumn(
                                modifier = Modifier.heightIn(max = 140.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(demoContacts) { contact ->
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                whatsAppPhoneNumber = contact.phoneNumber
                                            },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Default.AccountCircle, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column {
                                                Text(contact.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                                Text(contact.phoneNumber, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.heightIn(max = 140.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(deviceContacts) { contact ->
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                whatsAppPhoneNumber = contact.phoneNumber
                                            },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Default.AccountCircle, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column {
                                                Text(contact.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                                Text(contact.phoneNumber, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Launch WhatsApp Send Button
                Button(
                    onClick = {
                        val cleanedPhone = whatsAppPhoneNumber.replace(Regex("[^0-9]"), "")
                        if (cleanedPhone.isEmpty()) {
                            Toast.makeText(context, "Please configure or select a recipient phone number.", Toast.LENGTH_SHORT).show()
                        } else {
                            try {
                                val encodedText = Uri.encode(activeSendDraftText)
                                val wuri = "https://api.whatsapp.com/send?phone=$cleanedPhone&text=$encodedText"
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(wuri))
                                context.startActivity(intent)
                                Toast.makeText(context, "Forwarding message to WhatsApp...", Toast.LENGTH_SHORT).show()
                                showWhatsAppSheet = false
                            } catch (e: Exception) {
                                Toast.makeText(context, "Could not open WhatsApp. Opening standard intent share instead.", Toast.LENGTH_SHORT).show()
                                val shareIntent = Intent().apply {
                                    action = Intent.ACTION_SEND
                                    putExtra(Intent.EXTRA_TEXT, activeSendDraftText)
                                    type = "text/plain"
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Send Draft"))
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("whatsapp_launch_button"),
                    shape = RoundedCornerShape(25.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF25D366),
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Auto-Send via WhatsApp", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }
    }

    if (showInstagramSheet) {
        ModalBottomSheet(
            onDismissRequest = { showInstagramSheet = false },
            sheetState = instagramSheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp, start = 20.dp, end = 20.dp)
            ) {
                // Header Details
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(Color(0xFFE1306C), RoundedCornerShape(18.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "CONNECTED INSTAGRAM SEND",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = Color(0xFFE1306C),
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "Direct share or open conversations on Instagram",
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), modifier = Modifier.padding(bottom = 16.dp))

                // Manual Instagram Username Input
                OutlinedTextField(
                    value = instagramUsername,
                    onValueChange = { instagramUsername = it },
                    label = { Text("Recipient Instagram Username (Optional)") },
                    placeholder = { Text("e.g. johndoe_98") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                        .testTag("instagram_username_field"),
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Text
                    ),
                    leadingIcon = {
                        Icon(Icons.Default.AccountCircle, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    },
                    trailingIcon = {
                        if (instagramUsername.isNotEmpty()) {
                            IconButton(onClick = { instagramUsername = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear username")
                            }
                        }
                    },
                    singleLine = true
                )

                // Mock suggestions for Instagram recipients
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "SUGGESTED CONTACTS",
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        letterSpacing = 0.5.sp,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    val demoIgContacts = listOf(
                        ContactInfo("John Colleague", "john_colleague_ig"),
                        ContactInfo("Sarah Designer", "sarah_designer_direct"),
                        ContactInfo("Social Media Lead", "marketing_lead_brand")
                    )

                    LazyColumn(
                        modifier = Modifier.heightIn(max = 140.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(demoIgContacts) { contact ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        instagramUsername = contact.phoneNumber
                                    },
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.AccountCircle, contentDescription = null, tint = Color(0xFFE1306C))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(contact.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text("@${contact.phoneNumber}", fontSize = 11.sp, color = Color(0xFFE1306C))
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Launch Instagram Send Button
                Button(
                    onClick = {
                        if (instagramUsername.isEmpty()) {
                            try {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, activeSendDraftText)
                                    setPackage("com.instagram.android")
                                }
                                context.startActivity(intent)
                                Toast.makeText(context, "Opening Instagram Share...", Toast.LENGTH_SHORT).show()
                                showInstagramSheet = false
                            } catch (e: Exception) {
                                try {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, activeSendDraftText)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Send Draft"))
                                    showInstagramSheet = false
                                } catch (ex: Exception) {
                                    Toast.makeText(context, "Could not open any sharing application.", Toast.LENGTH_SHORT).show()
                                }
                            }
                        } else {
                            try {
                                clipboardManager.setText(AnnotatedString(activeSendDraftText))
                                Toast.makeText(context, "Copied draft to clipboard! Opening Instagram chat...", Toast.LENGTH_SHORT).show()
                                
                                val uri = Uri.parse("http://instagram.com/_u/$instagramUsername")
                                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                                    setPackage("com.instagram.android")
                                }
                                context.startActivity(intent)
                                showInstagramSheet = false
                            } catch (e: Exception) {
                                try {
                                    val uri = Uri.parse("https://instagram.com/$instagramUsername")
                                    val intent = Intent(Intent.ACTION_VIEW, uri)
                                    context.startActivity(intent)
                                    showInstagramSheet = false
                                } catch (ex: Exception) {
                                    Toast.makeText(context, "Could not open browser or Instagram app.", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("instagram_launch_button"),
                    shape = RoundedCornerShape(25.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFE1306C),
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Auto-Send via Instagram", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }
    }

    if (showTwitterSheet) {
        ModalBottomSheet(
            onDismissRequest = { showTwitterSheet = false },
            sheetState = twitterSheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp, start = 20.dp, end = 20.dp)
            ) {
                // Header Details
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(Color(0xFF1DA1F2), RoundedCornerShape(18.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "CONNECTED TWITTER SEND",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = Color(0xFF1DA1F2),
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "Direct share or open conversations on Twitter/X DMs",
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), modifier = Modifier.padding(bottom = 16.dp))

                // Manual Twitter Handle Input
                OutlinedTextField(
                    value = twitterHandle,
                    onValueChange = { twitterHandle = it },
                    label = { Text("Recipient Twitter Handle (Optional)") },
                    placeholder = { Text("e.g. elonmusk") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                        .testTag("twitter_handle_field"),
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Text
                    ),
                    leadingIcon = {
                        Icon(Icons.Default.AccountCircle, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    },
                    trailingIcon = {
                        if (twitterHandle.isNotEmpty()) {
                            IconButton(onClick = { twitterHandle = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear handle")
                            }
                        }
                    },
                    singleLine = true
                )

                // Mock suggestions for Twitter recipients
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "SUGGESTED CONTACTS",
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        letterSpacing = 0.5.sp,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    val demoTwitterContacts = listOf(
                        ContactInfo("John Colleague", "john_colleague"),
                        ContactInfo("Sarah Designer", "sarah_design"),
                        ContactInfo("Marketing Director", "brand_marketing")
                    )

                    LazyColumn(
                        modifier = Modifier.heightIn(max = 140.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(demoTwitterContacts) { contact ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        twitterHandle = contact.phoneNumber
                                    },
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.AccountCircle, contentDescription = null, tint = Color(0xFF1DA1F2))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(contact.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text("@${contact.phoneNumber}", fontSize = 11.sp, color = Color(0xFF1DA1F2))
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Launch Twitter Send Button
                Button(
                    onClick = {
                        if (twitterHandle.isEmpty()) {
                            try {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, activeSendDraftText)
                                    setPackage("com.twitter.android")
                                }
                                context.startActivity(intent)
                                Toast.makeText(context, "Opening Twitter Share...", Toast.LENGTH_SHORT).show()
                                showTwitterSheet = false
                            } catch (e: Exception) {
                                try {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, activeSendDraftText)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Send Draft"))
                                    showTwitterSheet = false
                                } catch (ex: Exception) {
                                    Toast.makeText(context, "Could not open any sharing application.", Toast.LENGTH_SHORT).show()
                                }
                            }
                        } else {
                            try {
                                clipboardManager.setText(AnnotatedString(activeSendDraftText))
                                Toast.makeText(context, "Copied draft to clipboard! Opening Twitter profile...", Toast.LENGTH_SHORT).show()
                                
                                val cleanHandle = twitterHandle.trim().removePrefix("@")
                                val uri = Uri.parse("twitter://user?screen_name=$cleanHandle")
                                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                                    setPackage("com.twitter.android")
                                }
                                context.startActivity(intent)
                                showTwitterSheet = false
                            } catch (e: Exception) {
                                try {
                                    val cleanHandle = twitterHandle.trim().removePrefix("@")
                                    val uri = Uri.parse("https://twitter.com/$cleanHandle")
                                    val intent = Intent(Intent.ACTION_VIEW, uri)
                                    context.startActivity(intent)
                                    showTwitterSheet = false
                                } catch (ex: Exception) {
                                    Toast.makeText(context, "Could not open browser or Twitter app.", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("twitter_launch_button"),
                    shape = RoundedCornerShape(25.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF1DA1F2),
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Auto-Send via Twitter", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }
    }
}

fun fetchContacts(context: Context, searchQuery: String = ""): List<ContactInfo> {
    val contactsList = ArrayList<ContactInfo>()
    val contentResolver = context.contentResolver
    
    val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
    val projection = arrayOf(
        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
        ContactsContract.CommonDataKinds.Phone.NUMBER
    )
    
    val selection = if (searchQuery.isNotEmpty()) {
        "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
    } else {
        null
    }
    
    val selectionArgs = if (searchQuery.isNotEmpty()) {
        arrayOf("%$searchQuery%")
    } else {
        null
    }
    
    val sortOrder = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
    
    try {
        contentResolver.query(uri, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numberIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            
            val addedNumbers = HashSet<String>()
            while (cursor.moveToNext()) {
                val name = if (nameIndex >= 0) cursor.getString(nameIndex) ?: "Unknown" else "Unknown"
                val number = if (numberIndex >= 0) cursor.getString(numberIndex) ?: "" else ""
                
                val cleanNumber = number.replace(Regex("[^0-9+]"), "")
                if (cleanNumber.isNotEmpty() && !addedNumbers.contains(cleanNumber)) {
                    contactsList.add(ContactInfo(name, number))
                    addedNumbers.add(cleanNumber)
                    if (contactsList.size >= 15) {
                        break
                    }
                }
            }
        }
    } catch (e: Throwable) {
        e.printStackTrace()
    }
    
    return contactsList
}

fun fetchEmailContacts(context: Context, searchQuery: String = ""): List<EmailContactInfo> {
    val emailList = ArrayList<EmailContactInfo>()
    val contentResolver = context.contentResolver
    
    val uri = ContactsContract.CommonDataKinds.Email.CONTENT_URI
    val projection = arrayOf(
        ContactsContract.CommonDataKinds.Email.DISPLAY_NAME,
        ContactsContract.CommonDataKinds.Email.ADDRESS
    )
    
    val selection = if (searchQuery.isNotEmpty()) {
        "${ContactsContract.CommonDataKinds.Email.DISPLAY_NAME} LIKE ?"
    } else {
        null
    }
    
    val selectionArgs = if (searchQuery.isNotEmpty()) {
        arrayOf("%$searchQuery%")
    } else {
        null
    }
    
    val sortOrder = "${ContactsContract.CommonDataKinds.Email.DISPLAY_NAME} ASC"
    
    try {
        contentResolver.query(uri, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Email.DISPLAY_NAME)
            val emailIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Email.ADDRESS)
            
            val addedEmails = HashSet<String>()
            while (cursor.moveToNext()) {
                val name = if (nameIndex >= 0) cursor.getString(nameIndex) ?: "Unknown" else "Unknown"
                val email = if (emailIndex >= 0) cursor.getString(emailIndex) ?: "" else ""
                
                val cleanEmail = email.trim().lowercase()
                if (cleanEmail.isNotEmpty() && !addedEmails.contains(cleanEmail)) {
                    emailList.add(EmailContactInfo(name, email))
                    addedEmails.add(cleanEmail)
                    if (emailList.size >= 15) {
                        break
                    }
                }
            }
        }
    } catch (e: Throwable) {
        e.printStackTrace()
    }
    
    return emailList
}

// --- Gemini Chatbot Multi-Turn Interface ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeminiChatScreen(
    viewModel: DraftViewModel,
    onUseAsDraft: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isChatGenerating.collectAsStateWithLifecycle()
    val selectedModel by viewModel.selectedChatModel.collectAsStateWithLifecycle()
    val selectedRole by viewModel.selectedChatRole.collectAsStateWithLifecycle()
    val customSystemInstruction by viewModel.customSystemInstruction.collectAsStateWithLifecycle()
    val chatInputText by viewModel.chatInputText.collectAsStateWithLifecycle()

    var showRoleBottomSheet by remember { mutableStateOf(false) }
    var showCustomRoleDialog by remember { mutableStateOf(false) }
    var showClearConfirmDialog by remember { mutableStateOf(false) }

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()

    // Auto-scroll to bottom when new messages arrive
    LaunchedEffect(chatMessages.size, isGenerating) {
        if (chatMessages.isNotEmpty()) {
            listState.animateScrollToItem(chatMessages.size - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // --- Top Bar Controls: Model Picker & Role Persona ---
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                // Row 1: Model Choice Pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "MODEL:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // 1. Flash Lite (Fast)
                        FilterChip(
                            selected = selectedModel == "gemini-3.1-flash-lite-preview",
                            onClick = { viewModel.updateChatModel("gemini-3.1-flash-lite-preview") },
                            label = { Text("⚡ Fast (3.1 Lite)", fontSize = 11.sp) },
                            modifier = Modifier.height(32.dp).testTag("model_flash_lite")
                        )

                        // 2. Flash 3.5 (General)
                        FilterChip(
                            selected = selectedModel == "gemini-3.5-flash",
                            onClick = { viewModel.updateChatModel("gemini-3.5-flash") },
                            label = { Text("✨ Flash 3.5", fontSize = 11.sp) },
                            modifier = Modifier.height(32.dp).testTag("model_flash_3_5")
                        )

                        // 3. Pro Preview (Complex)
                        FilterChip(
                            selected = selectedModel == "gemini-3.1-pro-preview",
                            onClick = { viewModel.updateChatModel("gemini-3.1-pro-preview") },
                            label = { Text("🧠 Pro 3.1", fontSize = 11.sp) },
                            modifier = Modifier.height(32.dp).testTag("model_pro")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Row 2: Role Persona Selector & Clear Chat
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        onClick = { showRoleBottomSheet = true },
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = "Role Persona",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Role: ${selectedRole.title}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Clear Chat Button
                    IconButton(
                        onClick = { showClearConfirmDialog = true },
                        modifier = Modifier
                            .size(36.dp)
                            .background(
                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                                RoundedCornerShape(18.dp)
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Clear Chat",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // --- Active System Instruction Banner ---
        val activeSystemInstruction = if (selectedRole.title == "Custom Role") {
            if (customSystemInstruction.isNotBlank()) customSystemInstruction else "Default Custom AI Role"
        } else {
            selectedRole.systemInstruction
        }

        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.SmartToy,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "System Role Instruction: $activeSystemInstruction",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // --- Scrollable Chat Thread ---
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(chatMessages, key = { it.id }) { msg ->
                ChatMessageBubble(
                    message = msg,
                    onCopy = {
                        clipboardManager.setText(AnnotatedString(msg.text))
                        Toast.makeText(context, "Copied to clipboard!", Toast.LENGTH_SHORT).show()
                    },
                    onUseAsDraft = {
                        onUseAsDraft(msg.text)
                        Toast.makeText(context, "Copied to Draft Editor!", Toast.LENGTH_SHORT).show()
                    }
                )
            }

            if (isGenerating) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            tonalElevation = 2.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Gemini ($selectedModel) is thinking...",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // --- Starter Suggestions Chips ---
        val quickPrompts = listOf(
            "Draft a polite follow-up email",
            "Brainstorm 3 headlines for my app",
            "Proofread and improve tone",
            "Translate my text to Hindi/Marathi"
        )

        androidx.compose.foundation.lazy.LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(quickPrompts) { prompt ->
                SuggestionChip(
                    onClick = { viewModel.sendChatMessage(prompt) },
                    label = { Text(prompt, fontSize = 11.sp) },
                    colors = SuggestionChipDefaults.suggestionChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier.height(28.dp)
                )
            }
        }

        // --- Input Bar ---
        Surface(
            tonalElevation = 6.dp,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = chatInputText,
                    onValueChange = { viewModel.updateChatInput(it) },
                    placeholder = { Text("Ask Gemini AI or request a draft refinement...", fontSize = 13.sp) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_input_field"),
                    shape = RoundedCornerShape(24.dp),
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = MaterialTheme.colorScheme.background,
                        focusedContainerColor = MaterialTheme.colorScheme.background
                    )
                )

                Spacer(modifier = Modifier.width(8.dp))

                FloatingActionButton(
                    onClick = { viewModel.sendChatMessage() },
                    containerColor = if (chatInputText.isNotBlank() && !isGenerating) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (chatInputText.isNotBlank() && !isGenerating) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("send_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send message",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }

    // Role Selection Bottom Sheet
    if (showRoleBottomSheet) {
        ModalBottomSheet(
            onDismissRequest = { showRoleBottomSheet = false }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Text(
                    text = "Select Gemini Chatbot Role",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "System instructions customize how Gemini approaches your requests.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(16.dp))

                defaultChatRoles.forEach { role ->
                    val isSelected = selectedRole.title == role.title
                    Card(
                        onClick = {
                            viewModel.updateChatRole(role)
                            showRoleBottomSheet = false
                            if (role.title == "Custom Role") {
                                showCustomRoleDialog = true
                            }
                        },
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = when (role.iconName) {
                                    "Create" -> Icons.Default.Create
                                    "Spellcheck" -> Icons.Default.Check
                                    "Share" -> Icons.Default.Share
                                    "Tune" -> Icons.Default.Tune
                                    else -> Icons.Default.AutoAwesome
                                },
                                contentDescription = null,
                                tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = role.title,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = if (role.title == "Custom Role") "Write your own system instructions" else role.systemInstruction,
                                    fontSize = 11.sp,
                                    maxLines = 2,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    // Custom System Instruction Dialog
    if (showCustomRoleDialog) {
        AlertDialog(
            onDismissRequest = { showCustomRoleDialog = false },
            title = { Text("Custom System Instructions") },
            text = {
                Column {
                    Text(
                        text = "Specify custom system instructions to guide Gemini's responses:",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customSystemInstruction,
                        onValueChange = { viewModel.updateCustomSystemInstruction(it) },
                        placeholder = { Text("e.g. You are a tech startup founder reviewing pitch decks...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                        maxLines = 5
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showCustomRoleDialog = false }) {
                    Text("Save Role")
                }
            }
        )
    }

    // Clear Chat Confirmation Dialog
    if (showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            title = { Text("Clear Chat Conversation?") },
            text = { Text("This will reset the conversation thread history.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearChat()
                    showClearConfirmDialog = false
                }) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun ChatMessageBubble(
    message: ChatMessage,
    onCopy: () -> Unit,
    onUseAsDraft: () -> Unit
) {
    val isUser = message.sender == ChatSender.USER

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 2.dp)
        ) {
            if (!isUser) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = "Gemini",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Gemini (${message.modelUsed ?: "3.5-flash"})",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                Text(
                    text = "You",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp
            ),
            color = if (message.isError) {
                MaterialTheme.colorScheme.errorContainer
            } else if (isUser) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
            tonalElevation = if (isUser) 0.dp else 2.dp,
            modifier = Modifier.widthIn(max = 300.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                SelectionContainer {
                    Text(
                        text = message.text,
                        fontSize = 13.sp,
                        color = if (message.isError) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else if (isUser) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                if (!isUser && !message.isError) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onCopy,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copy AI Message",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(4.dp))

                        AssistChip(
                            onClick = onUseAsDraft,
                            label = { Text("Use as Draft", fontSize = 10.sp) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp)
                                )
                            },
                            modifier = Modifier.height(26.dp)
                        )
                    }
                }
            }
        }
    }
}

// Support Structs
object MultiLang {
    val languages = listOf("English", "Hindi", "Marathi")
    
    val strings = mapOf(
        "English" to mapOf(
            "app_title" to "Draftly",
            "app_subtitle" to "AI Communication Assistant",
            "tab_write" to "Write Draft",
            "tab_chat" to "AI Chatbot",
            "tab_history" to "Draft History",
            "tab_sub_saved" to "❤️ Favorites",
            "tab_sub_history" to "🤖 Auto History Logs",
            "dup_prevent_active" to "Duplicate Prevention Active ☑️",
            "dup_prevent_desc" to "To prevent repeating, Draftly keeps a record of all generated outputs and instructs Gemini to avoid repeating their specific structure, greets, or phrases.",
            "clear_logs_btn" to "Clear Logs",
            "empty_logs" to "No auto generations recorded yet.",
            "input_label" to "What do you want to write?",
            "input_placeholder" to "e.g., Leave request for college...",
            "tone_label" to "TONE",
            "format_label" to "FORMAT",
            "language_label" to "LANGUAGE",
            "clear_text" to "Clear",
            "generate_btn" to "GENERATE DRAFT WITH AI",
            "generating_btn" to "GENERATING...",
            "quick_templates" to "QUICK SUGGESTIONS",
            "empty_title" to "Write your first draft!",
            "empty_desc" to "Choose format and tone, enter your prompt, and let Draftly build it.",
            "email_card" to "DIRECT EMAIL SENDER",
            "email_desc" to "Send automatically generated emails to contacts",
            "whatsapp_card" to "DIRECT WHATSAPP SENDER",
            "whatsapp_desc" to "Draft and send messages to device contacts",
            "save_btn" to "Save Draft",
            "copy_btn" to "Copy",
            "share_btn" to "Share",
            "search_no_match" to "No drafts match your search.",
            "empty_history" to "Save drafts to access them later.",
            "voice_intro_title" to "Google Assistant Voice Typing",
            "voice_intro_desc" to "Click the microphone button to start typing with your Google Assistant dynamically.",
            "voice_sheet_title" to "Google Assistant Dictation",
            "voice_listening" to "Listening to voice...",
            "voice_stopped" to "Listening paused.",
            "voice_fallback_info" to "Say something clearly. We support multilanguage transcription.",
            "voice_insert_btn" to "Use Text",
            "voice_clear_btn" to "Clear Dictation",
            "voice_autosubmit" to "Auto-generate AI Draft after finished",
            "voice_start_btn" to "Talk to Assistant",
            "voice_stop_btn" to "Pause Recording",
            "voice_denied_warning" to "Please grant microphone permission to speak with Google Assistant."
        ),
        "Hindi" to mapOf(
            "app_title" to "ड्राफ्टली",
            "app_subtitle" to "एआई संचार सहायक",
            "tab_write" to "ड्राफ्ट लिखें",
            "tab_chat" to "एआई चैटबॉट",
            "tab_history" to "ड्राफ्ट इतिहास",
            "tab_sub_saved" to "❤️ पसंदीदा",
            "tab_sub_history" to "🤖 ऑटो-इतिहास लॉग",
            "dup_prevent_active" to "अतिरेक रोकथाम सक्रिय ☑️",
            "dup_prevent_desc" to "समान संदेश दोबारा उत्पन्न न हो, इसके लिए ड्राफ्टली रिकॉर्ड रखता है और एआई को उन्हें न दोहराने के लिए निर्देशित करता है।",
            "clear_logs_btn" to "लॉग साफ़ करें",
            "empty_logs" to "अभी तक कोई ऑटो जनरेशन रिकॉर्ड नहीं है।",
            "input_label" to "आप क्या लिखना चाहते हैं?",
            "input_placeholder" to "उदा., कॉलेज से छुट्टी का आवेदन...",
            "tone_label" to "शैली (TONE)",
            "format_label" to "फॉर्मेट (FORMAT)",
            "language_label" to "भाषा (LANG)",
            "clear_text" to "साफ़ करें",
            "generate_btn" to "एआई के साथ ड्राफ्ट बनाएं",
            "generating_btn" to "ड्राफ्ट बन रहा है...",
            "quick_templates" to "त्वरित सुझाव",
            "empty_title" to "अपना पहला ड्राफ्ट लिखें!",
            "empty_desc" to "प्रारूप और टोन चुनें, अपना संकेत दर्ज करें, और ड्राफ्टली को इसे बनाने दें।",
            "email_card" to "डायरेक्ट ईमेल सेंडर",
            "email_desc" to "स्वचालित रूप से उत्पन्न ईमेल संपर्कों को भेजें",
            "whatsapp_card" to "डायरेक्ट व्हाट्सएप सेंडर",
            "whatsapp_desc" to "ड्राफ्ट करें और संपर्कों को व्हाट्सएप संदेश भेजें",
            "save_btn" to "ड्राफ्ट सहेजें",
            "copy_btn" to "कॉपी करें",
            "share_btn" to "साझा करें",
            "search_no_match" to "खोज से मेल खाने वाला कोई ड्राफ्ट नहीं मिला।",
            "empty_history" to "ड्राफ्ट्स को बाद में देखने के लिए सहेजें।",
            "voice_intro_title" to "गूगल असिस्टेंट वॉयस टाइपिंग",
            "voice_intro_desc" to "अपने गूगल असिस्टेंट के साथ तुरंत टाइप करने के लिए माइक बटन पर क्लिक करें।",
            "voice_sheet_title" to "गूगल असिस्टेंट डिक्टेशन",
            "voice_listening" to "आवाज सुन रहा है...",
            "voice_stopped" to "रिकॉर्डिंग रुकी हुई है।",
            "voice_fallback_info" to "स्पष्ट रूप से कुछ बोलें। हम बहुभाषी ट्रांसक्रिप्शन का समर्थन करते हैं।",
            "voice_insert_btn" to "टेक्स्ट का उपयोग करें",
            "voice_clear_btn" to "डिक्टेशन साफ़ करें",
            "voice_autosubmit" to "समाप्त होने के बाद एआई ड्राफ्ट स्वचालित करें",
            "voice_start_btn" to "असिस्टेंट से बात करें",
            "voice_stop_btn" to "रिकॉर्डिंग रोकें",
            "voice_denied_warning" to "गूगल असिस्टेंट के साथ बात करने के लिए कृपया माइक्रोफोन अनुमति प्रदान करें।"
        ),
        "Marathi" to mapOf(
            "app_title" to "ड्राफ्टली",
            "app_subtitle" to "एआय संवाद सहाय्यक",
            "tab_write" to "ड्राफ्ट लिहा",
            "tab_chat" to "एआय चॅटबॉट",
            "tab_history" to "ड्राफ्ट इतिहास",
            "tab_sub_saved" to "❤️ आवडते",
            "tab_sub_history" to "🤖 ऑटो-इतिहास लॉग",
            "dup_prevent_active" to "द्विरुक्ती प्रतिबंध सक्रिय ☑️",
            "dup_prevent_desc" to "समान मसुदा पुन्हा तयार होऊ नये म्हणून, ड्राफ्टली आधीच्या निर्मितीची नोंद ठेवते आणि एआयला त्याचे पुनरावृत्ती न करण्याचे निर्देश देते.",
            "clear_logs_btn" to "इतिहास पुसा",
            "empty_logs" to "अद्याप कोणतीही स्वयंचलित निर्मिती नोंदवली गेलेली नाही.",
            "input_label" to "तुम्हाला काय लिहायचे आहे?",
            "input_placeholder" to "उदा., कॉलेजसाठी रजेचा अर्ज...",
            "tone_label" to "शैली (TONE)",
            "format_label" to "प्रारूप (FORMAT)",
            "language_label" to "भाषा (LANG)",
            "clear_text" to "साफ करा",
            "generate_btn" to "एआय च्या मदतीने ड्राफ्ट बनवा",
            "generating_btn" to "ड्राफ्ट तयार होत आहे...",
            "quick_templates" to "त्वरित पर्याय",
            "empty_title" to "तुमचा पहिला ड्राफ्ट लिहा!",
            "empty_desc" to "प्रारूप आणि टोन निवडा, स्वतःचा प्रॉम्प्ट लिहा आणि ड्राफ्टलीला मसुदा तयार करू द्या.",
            "email_card" to "डायरेक्ट ईमेल सेंडर",
            "email_desc" to "तयार झालेला ईमेल थेट संपर्कांना पाठवा",
            "whatsapp_card" to "डायरेक्ट व्हॉट्सॲप सेंडर",
            "whatsapp_desc" to "ड्राफ्ट करा आणि थेट व्हॉट्सॲपवर संदेश पाठवा",
            "save_btn" to "ड्राफ्ट जतन करा",
            "copy_btn" to "कॉपी करा",
            "share_btn" to "शेअर करा",
            "search_no_match" to "शोधात कोणताही ड्राफ्ट आढळला नाही.",
            "empty_history" to "नंतर वापरण्यासाठी ड्राफ्ट जतन करा.",
            "voice_intro_title" to "गूगल असिस्टंट व्हॉईस टायपिंग",
            "voice_intro_desc" to "तुमच्या गूगल असिस्टंट मदतीने झटपट टाईप करण्यासाठी माइक बटणावर क्लिक करा.",
            "voice_sheet_title" to "गूगल असिस्टंट डिक्टेशन",
            "voice_listening" to "आवाज ऐकत आहे...",
            "voice_stopped" to "रेकॉर्डिंग थांबले आहे.",
            "voice_fallback_info" to "स्पष्टपणे काहीतरी बोला. आम्ही बहुभाषिक भाषांतरास समर्थन देतो.",
            "voice_insert_btn" to "टेक्स्ट वापरा",
            "voice_clear_btn" to "डिक्टेशन साफ करा",
            "voice_autosubmit" to "पूर्ण झाल्यावर एआय मसुदा स्वयंचलित करा",
            "voice_start_btn" to "असिस्टंटशी बोला",
            "voice_stop_btn" to "रेकॉर्डिंग थांबवा",
            "voice_denied_warning" to "गूगल असिस्टंटशी बोलण्यासाठी कृपया मायक्रोफोन परवानगी द्या."
        )
    )

    fun get(lang: String, key: String): String {
        return strings[lang]?.get(key) ?: strings["English"]?.get(key) ?: key
    }
}

data class EmailContactInfo(val name: String, val email: String)
data class ContactInfo(val name: String, val phoneNumber: String)
data class ContentTypeInfo(val name: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val emoji: String)
data class ToneInfo(val name: String, val emoji: String)
data class QuickTemplate(val title: String, val prompt: String, val contentType: String, val tone: String)
