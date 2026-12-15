package com.example.ui.state

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.NotificationPreferences
import com.example.core.OfflineFileKind
import com.example.core.OfflineNotesStorage
import com.example.core.PickedFileInspection
import com.example.core.PomodoroPersistedState
import com.example.core.PreferencesManager
import com.example.core.UploadedSourcePayload
import com.example.data.model.ChapterDifficulty
import com.example.data.model.ChapterProgress
import com.example.data.model.ChapterStatus
import com.example.data.model.CustomQuestion
import com.example.data.model.DisplayFormula
import com.example.data.model.DisplayQuestion
import com.example.data.model.FormulaItem
import com.example.data.model.HabitDefinition
import com.example.data.model.HabitLog
import com.example.data.model.MistakeEntry
import com.example.data.model.PdfDocument
import com.example.data.model.PomodoroSession
import com.example.data.model.QuestionSourceCategory
import com.example.data.model.QuestionState
import com.example.data.model.SessionStatus
import com.example.data.model.StudyNote
import com.example.data.model.StudySession
import com.example.data.model.TestAttempt
import com.example.data.model.UserProfile
import com.example.data.repository.AiStudyRepository
import com.example.data.repository.ChatStreamChunk
import com.example.data.repository.DirectQuestionTextParser
import com.example.data.repository.GeneratedDifficultyChoice
import com.example.data.repository.GeneratedQuestionStyle
import com.example.data.repository.ReadableStudyFormatter
import com.example.data.repository.StudyRepository
import com.example.ui.theme.ThemePreference
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

private const val TAG = "StudyViewModel"
private const val STOP_TIMEOUT_MS = 5000L

class StudyViewModel(
    private val repository: StudyRepository,
    private val aiRepository: AiStudyRepository,
    private val preferencesManager: PreferencesManager,
    private val offlineNotesStorage: OfflineNotesStorage,
    val currentUserId: String
) : ViewModel() {

    private fun <T> Flow<T>.toUiStateFlow(initial: UiState<T> = UiState.Loading): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing Firestore stream", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to sync data"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), initial)

    private fun <T> Flow<List<T>>.toSafeListFlow(): StateFlow<List<T>> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Stream error in list flow", firestoreError ?: error)
            emit(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeProfile(currentUserId).toUiStateFlow()

    val savedChapters: StateFlow<List<ChapterProgress>> =
        repository.observeChapters(currentUserId).toSafeListFlow()

    val customQuestions: StateFlow<List<CustomQuestion>> =
        repository.observeCustomQuestions(currentUserId).toSafeListFlow()

    val questionStates: StateFlow<List<QuestionState>> =
        repository.observeQuestionStates(currentUserId).toSafeListFlow()

    val testAttempts: StateFlow<List<TestAttempt>> =
        repository.observeTestAttempts(currentUserId)
            .map { list -> list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } }
            .toSafeListFlow()

    val mistakes: StateFlow<List<MistakeEntry>> =
        repository.observeMistakes(currentUserId)
            .map { list -> list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } }
            .toSafeListFlow()

    val studySessions: StateFlow<List<StudySession>> =
        repository.observeStudySessions(currentUserId).toSafeListFlow()

    val habits: StateFlow<List<HabitDefinition>> =
        repository.observeHabits(currentUserId).toSafeListFlow()

    val habitLogs: StateFlow<List<HabitLog>> =
        repository.observeHabitLogs(currentUserId).toSafeListFlow()

    val pomodoroSessions: StateFlow<List<PomodoroSession>> =
        repository.observePomodoroSessions(currentUserId)
            .map { list ->
                list.sortedWith(
                    compareByDescending<PomodoroSession> { it.dateIso }
                        .thenByDescending { it.createdAt?.toDate()?.time ?: 0L }
                )
            }
            .toSafeListFlow()

    val userFormulas: StateFlow<List<FormulaItem>> =
        repository.observeFormulas(currentUserId).toSafeListFlow()

    private val remoteNotes: StateFlow<List<StudyNote>> =
        repository.observeNotes(currentUserId).toSafeListFlow()

    val notes: StateFlow<List<StudyNote>> =
        combine(remoteNotes, offlineNotesStorage.localNotes) { remote, local ->
            val combined = if (remote.isEmpty()) local
            else (remote + local.filter { l -> remote.none { it.id == l.id } })
            combined.sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val remotePdfDocs: StateFlow<List<PdfDocument>> =
        repository.observePdfDocs(currentUserId).toSafeListFlow()

    val pdfDocs: StateFlow<List<PdfDocument>> =
        combine(remotePdfDocs, offlineNotesStorage.localDocs) { remote, local ->
            val localById = local.associateBy { it.id }
            val fromRemote = remote.map { r ->
                val localFile = offlineNotesStorage.resolveLocalFile(currentUserId, r)
                if (localFile != null && localFile.exists()) {
                    r.copy(uriString = Uri.fromFile(localFile).toString())
                } else {
                    localById[r.id]?.let { r.copy(uriString = it.uriString) } ?: r
                }
            }
            val localOnly = local.filter { l -> remote.none { it.id == l.id } }
            (localOnly + fromRemote)
                .distinctBy { it.id }
                .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val themePreference: StateFlow<ThemePreference> =
        preferencesManager.themePreference.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ThemePreference.SYSTEM
        )

    val notificationPreferences: StateFlow<NotificationPreferences> =
        preferencesManager.notificationPreferences.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), NotificationPreferences()
        )

    val mergedChapters: StateFlow<List<MergedChapter>> =
        combine(profileState, savedChapters) { pState, chs ->
            val profile = (pState as? UiState.Success)?.data
            StudyDomainLogic.mergeChapters(profile, chs)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val displayQuestions: StateFlow<List<DisplayQuestion>> =
        combine(customQuestions, questionStates) { cqs, states ->
            StudyDomainLogic.mergeQuestions(cqs, states)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val displayFormulas: StateFlow<List<DisplayFormula>> =
        userFormulas.map { StudyDomainLogic.mergeFormulas(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val dashboardMetrics: StateFlow<DashboardMetrics> =
        combine(
            profileState,
            mergedChapters,
            studySessions,
            pomodoroSessions,
            combine(habits, habitLogs) { h, l -> h to l }
        ) { pState, chs, sessions, pomos, habitsPair ->
            StudyDomainLogic.computeDashboardMetrics(
                profile = (pState as? UiState.Success)?.data,
                chapters = chs,
                studySessions = sessions,
                pomodoroSessions = pomos,
                habits = habitsPair.first,
                habitLogs = habitsPair.second
            )
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            DashboardMetrics(75, 0, 0, 240, 0, emptyList(), 0, 0, 0, emptyList(), emptyList())
        )

    val analyticsSummary: StateFlow<AnalyticsSummary> =
        combine(
            mergedChapters,
            studySessions,
            pomodoroSessions,
            combine(testAttempts, mistakes) { t, m -> t to m },
            combine(habits, habitLogs) { h, l -> h to l }
        ) { chs, sessions, pomos, testsPair, habitsPair ->
            StudyDomainLogic.computeAnalytics(
                chapters = chs,
                studySessions = sessions,
                pomodoroSessions = pomos,
                testAttempts = testsPair.first,
                mistakes = testsPair.second,
                habits = habitsPair.first,
                habitLogs = habitsPair.second
            )
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            AnalyticsSummary(0, 0, 0, 0, 0, emptyList(), emptyList(), 0, 0, emptyList())
        )

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    // StudyX Chatbot state
    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _chatUiState = MutableStateFlow<ChatbotUiState>(ChatbotUiState.Idle)
    val chatUiState: StateFlow<ChatbotUiState> = _chatUiState.asStateFlow()

    private val _chatSubject = MutableStateFlow("General CBSE")
    val chatSubject: StateFlow<String> = _chatSubject.asStateFlow()

    private val _chatAttachment = MutableStateFlow<ChatAttachment?>(null)
    val chatAttachment: StateFlow<ChatAttachment?> = _chatAttachment.asStateFlow()

    private val _fileGenerationState = MutableStateFlow<FileGenerationUiState>(FileGenerationUiState.Idle)
    val fileGenerationState: StateFlow<FileGenerationUiState> = _fileGenerationState.asStateFlow()

    private val _pendingGeneratedMockTest = MutableStateFlow<PendingGeneratedMockTest?>(null)
    val pendingGeneratedMockTest: StateFlow<PendingGeneratedMockTest?> = _pendingGeneratedMockTest.asStateFlow()

    private var chatJob: Job? = null
    private var fileGenJob: Job? = null

    // Pomodoro Timer live state
    private val _pomodoroState = MutableStateFlow(PomodoroPersistedState())
    val pomodoroState: StateFlow<PomodoroPersistedState> = _pomodoroState.asStateFlow()
    private var pomodoroTickerJob: Job? = null

    init {
        viewModelScope.launch {
            offlineNotesStorage.loadForUser(currentUserId)
        }
        viewModelScope.launch {
            val user = Firebase.auth.currentUser
            if (user != null && user.uid == currentUserId) {
                repository.ensureUserInitialized(
                    uid = user.uid,
                    displayName = user.displayName,
                    email = user.email,
                    photoUrl = user.photoUrl?.toString()
                )
            }
        }
        viewModelScope.launch {
            val restored = preferencesManager.pomodoroState.first()
            reconcilePomodoroOnRestore(restored)
        }
        viewModelScope.launch {
            remoteNotes.collect { list ->
                if (list.isNotEmpty()) {
                    offlineNotesStorage.cacheNotesOffline(currentUserId, list)
                }
            }
        }
        viewModelScope.launch {
            remotePdfDocs.collect { list ->
                if (list.isNotEmpty()) {
                    offlineNotesStorage.cacheRemoteDocsMetadata(currentUserId, list)
                }
            }
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun setThemePreference(pref: ThemePreference) {
        viewModelScope.launch { preferencesManager.setThemePreference(pref) }
    }

    fun saveNotificationPreferences(prefs: NotificationPreferences) {
        viewModelScope.launch { preferencesManager.saveNotificationPreferences(prefs) }
    }

    fun updateProfile(profile: UserProfile) {
        viewModelScope.launch {
            val res = repository.updateProfile(profile)
            _statusBanner.value = if (res.isSuccess) "Profile updated" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun updateChapter(
        chapter: MergedChapter,
        status: ChapterStatus,
        completionPercent: Int,
        difficulty: ChapterDifficulty = chapter.difficulty,
        incrementRevision: Boolean = false
    ) {
        viewModelScope.launch {
            val rev = if (incrementRevision) chapter.revisionCount + 1 else chapter.revisionCount
            val res = repository.upsertChapterProgress(
                chapterId = chapter.id,
                subject = chapter.subject,
                name = chapter.name,
                difficulty = difficulty,
                status = status,
                completionPercent = completionPercent,
                revisionCount = rev,
                academicYear = chapter.academicYear,
                customChapter = chapter.customChapter
            )
            if (res.isFailure) {
                _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to update chapter"
            }
        }
    }

    fun addCustomChapter(subject: String, name: String, difficulty: ChapterDifficulty, academicYear: String) {
        viewModelScope.launch {
            val id = "ch_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val res = repository.upsertChapterProgress(
                chapterId = id,
                subject = subject,
                name = name,
                difficulty = difficulty,
                status = ChapterStatus.NOT_STARTED,
                completionPercent = 0,
                revisionCount = 0,
                academicYear = academicYear,
                customChapter = true
            )
            _statusBanner.value = if (res.isSuccess) "Chapter added" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun toggleQuestionBookmark(q: DisplayQuestion) {
        viewModelScope.launch {
            repository.setQuestionState(q.id, !q.bookmarked, q.markedDifficult, q.completed)
        }
    }

    fun toggleQuestionDifficult(q: DisplayQuestion) {
        viewModelScope.launch {
            repository.setQuestionState(q.id, q.bookmarked, !q.markedDifficult, q.completed)
        }
    }

    fun toggleQuestionCompleted(q: DisplayQuestion) {
        viewModelScope.launch {
            repository.setQuestionState(q.id, q.bookmarked, q.markedDifficult, !q.completed)
        }
    }

    fun addCustomQuestion(question: CustomQuestion) {
        viewModelScope.launch {
            val res = repository.addCustomQuestion(question)
            _statusBanner.value = if (res.isSuccess) "Question saved" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun saveMockTestResult(attempt: TestAttempt, newMistakes: List<MistakeEntry>) {
        viewModelScope.launch {
            val res = repository.saveTestAttemptAndMistakes(attempt, newMistakes)
            if (res.isFailure) {
                _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to save test attempt"
            }
        }
    }

    fun markMistakeRevised(mistakeId: String, revised: Boolean) {
        viewModelScope.launch {
            repository.updateMistakeRevised(mistakeId, revised)
        }
    }

    fun deleteMistake(mistakeId: String) {
        viewModelScope.launch {
            repository.deleteMistake(mistakeId)
        }
    }

    fun saveStudySession(session: StudySession) {
        viewModelScope.launch {
            val res = repository.saveStudySession(session)
            _statusBanner.value = if (res.isSuccess) "Session saved" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun deleteStudySession(sessionId: String) {
        viewModelScope.launch {
            repository.deleteStudySession(sessionId)
        }
    }

    fun toggleSessionCompleted(session: StudySession) {
        val next = if (session.status == SessionStatus.COMPLETED.name) SessionStatus.PLANNED.name else SessionStatus.COMPLETED.name
        saveStudySession(session.copy(status = next))
    }

    fun quickScheduleWeakChapter(subject: String, chapterName: String) {
        saveStudySession(
            StudySession(
                userId = currentUserId,
                subject = subject.ifBlank { "Physics" },
                chapterName = chapterName.ifBlank { "Weak Chapter Revision" },
                dateIso = StudyDomainLogic.todayIso(),
                timeLabel = "06:00 PM",
                durationMinutes = 45L,
                priority = com.example.data.model.SessionPriority.HIGH.name,
                description = "Targeted revision scheduled from Analytics weak-chapter insight",
                status = SessionStatus.PLANNED.name,
                autoGenerated = true
            )
        )
    }

    fun generateRevisionPlanPreview(): List<StudySession> {
        val profile = (profileState.value as? UiState.Success)?.data
        val examDate = profile?.examDateMillis ?: (System.currentTimeMillis() + 60L * 86_400_000L)
        val dailyTarget = profile?.dailyStudyTargetMinutes?.toInt() ?: 180
        val weak = analyticsSummary.value.weakChapters.toSet()
        return StudyDomainLogic.generateRevisionPlan(
            userId = currentUserId,
            examDateMillis = examDate,
            dailyAvailableMinutes = dailyTarget,
            chapters = mergedChapters.value,
            weakChapterNames = weak,
            existingSessions = studySessions.value
        )
    }

    fun applyRevisionPlan(sessions: List<StudySession>) {
        if (sessions.isEmpty()) return
        viewModelScope.launch {
            val res = repository.saveStudySessionsBatch(sessions)
            _statusBanner.value = if (res.isSuccess) {
                "Added ${sessions.size} revision sessions without overwriting existing ones"
            } else {
                res.exceptionOrNull()?.localizedMessage
            }
        }
    }

    fun addHabit(name: String, targetValue: Long, unit: String) {
        viewModelScope.launch {
            val res = repository.addHabit(name, targetValue, unit)
            _statusBanner.value = if (res.isSuccess) "Habit added" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun logHabit(dateIso: String, habit: HabitDefinition, newValue: Long) {
        viewModelScope.launch {
            repository.upsertHabitLog(dateIso, habit.id, newValue, habit.targetValue)
        }
    }

    fun toggleFormulaBookmark(formula: DisplayFormula) {
        viewModelScope.launch {
            repository.upsertFormula(
                formulaId = formula.id,
                subject = formula.subject,
                chapterName = formula.chapterName,
                topic = formula.topic,
                title = formula.title,
                expression = formula.expression,
                personalNote = formula.personalNote,
                bookmarked = !formula.bookmarked,
                userCreated = formula.userCreated
            )
        }
    }

    fun addPersonalFormula(subject: String, chapterName: String, topic: String, title: String, expression: String, note: String) {
        viewModelScope.launch {
            val res = repository.upsertFormula(
                formulaId = "",
                subject = subject,
                chapterName = chapterName,
                topic = topic,
                title = title,
                expression = expression,
                personalNote = note,
                bookmarked = true,
                userCreated = true
            )
            _statusBanner.value = if (res.isSuccess) "Formula saved" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun saveNote(note: StudyNote, onSavedId: ((String) -> Unit)? = null) {
        viewModelScope.launch {
            val res = repository.saveNote(note)
            res.onSuccess { id ->
                offlineNotesStorage.upsertOfflineNote(currentUserId, note.copy(id = id))
                onSavedId?.invoke(id)
            }
            if (res.isFailure) {
                // Save locally offline even if cloud sync failed
                val localSaved = offlineNotesStorage.upsertOfflineNote(currentUserId, note)
                onSavedId?.invoke(localSaved.id)
                _statusBanner.value = "Saved offline to device"
            }
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            offlineNotesStorage.deleteOfflineNote(currentUserId, noteId)
            repository.deleteNote(noteId)
        }
    }

    fun inspectPickedNoteFile(uri: Uri, onInspected: (PickedFileInspection) -> Unit) {
        viewModelScope.launch {
            val inspection = offlineNotesStorage.inspectPickedFile(uri)
            onInspected(inspection)
        }
    }

    fun importNoteFileOffline(
        inspection: PickedFileInspection,
        title: String,
        subject: String,
        chapterName: String,
        alsoCreateEditableNote: Boolean
    ) {
        viewModelScope.launch {
            val importedRes = offlineNotesStorage.copyPickedFileOffline(
                uid = currentUserId,
                inspection = inspection,
                finalTitle = title,
                subject = subject,
                chapterName = chapterName
            )
            importedRes.onSuccess { imported ->
                val cloudRes = repository.addPdfDocument(imported.pdfDocument)
                if (alsoCreateEditableNote && imported.extractedText.isNotBlank()) {
                    val cleanNoteTitle = title.ifBlank { inspection.displayTitle }
                    val savedRes = repository.saveNote(
                        StudyNote(
                            title = cleanNoteTitle,
                            content = imported.extractedText.take(20_000),
                            subject = subject,
                            chapterName = chapterName,
                            pinned = false
                        )
                    )
                    savedRes.onSuccess { id ->
                        offlineNotesStorage.upsertOfflineNote(
                            currentUserId,
                            StudyNote(
                                id = id,
                                title = cleanNoteTitle,
                                content = imported.extractedText.take(20_000),
                                subject = subject,
                                chapterName = chapterName
                            )
                        )
                    }
                }
                _statusBanner.value = if (cloudRes.isSuccess) {
                    "Uploaded '${imported.pdfDocument.title}' — available offline anywhere"
                } else {
                    "Saved '${imported.pdfDocument.title}' offline on device"
                }
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to import file"
            }
        }
    }

    fun deletePdfDocument(docId: String) {
        viewModelScope.launch {
            offlineNotesStorage.removeLocalDoc(currentUserId, docId)
            repository.deletePdfDocument(docId)
        }
    }

    fun isFileAvailableOffline(doc: PdfDocument): Boolean =
        offlineNotesStorage.isAvailableOffline(currentUserId, doc)

    fun getFileKind(doc: PdfDocument): OfflineFileKind =
        offlineNotesStorage.detectFileKind(currentUserId, doc)

    fun resolveLocalFile(doc: PdfDocument): File? =
        offlineNotesStorage.resolveLocalFile(currentUserId, doc)

    fun readOfflineTextFile(doc: PdfDocument): String {
        val local = offlineNotesStorage.resolveLocalFile(currentUserId, doc) ?: return ""
        return offlineNotesStorage.readTextSafely(local)
    }

    fun getShareableFileUri(doc: PdfDocument): Uri? =
        offlineNotesStorage.getShareableUri(currentUserId, doc)

    fun guessMimeType(doc: PdfDocument): String =
        offlineNotesStorage.guessMimeType(currentUserId, doc)

    fun createCameraCaptureUri(): Uri =
        offlineNotesStorage.createTempCameraCaptureUri()

    // --- Pomodoro Timer Engine with Duplicate-Recording Protection ---
    private suspend fun reconcilePomodoroOnRestore(restored: PomodoroPersistedState) {
        if (restored.running && restored.targetEndEpochMs > 0L) {
            val remaining = ((restored.targetEndEpochMs - System.currentTimeMillis()) / 1000L).toInt()
            if (remaining <= 0) {
                completeCurrentPhase(restored)
            } else {
                _pomodoroState.value = restored.copy(remainingSeconds = remaining)
                startTicker()
            }
        } else {
            _pomodoroState.value = restored
        }
    }

    fun setPomodoroTarget(subject: String, chapterName: String) {
        val next = _pomodoroState.value.copy(subject = subject, chapterName = chapterName)
        _pomodoroState.value = next
        viewModelScope.launch { preferencesManager.savePomodoroState(next) }
    }

    fun updatePomodoroDurations(studyMin: Int, shortMin: Int, longMin: Int) {
        val cur = _pomodoroState.value
        val newRemaining = when (cur.phase) {
            "STUDY" -> studyMin * 60
            "SHORT_BREAK" -> shortMin * 60
            else -> longMin * 60
        }
        val next = cur.copy(
            running = false,
            targetEndEpochMs = 0L,
            studyMinutes = studyMin.coerceIn(5, 120),
            shortBreakMinutes = shortMin.coerceIn(1, 30),
            longBreakMinutes = longMin.coerceIn(5, 60),
            remainingSeconds = newRemaining
        )
        pomodoroTickerJob?.cancel()
        _pomodoroState.value = next
        viewModelScope.launch { preferencesManager.savePomodoroState(next) }
    }

    fun startOrResumePomodoro() {
        val cur = _pomodoroState.value
        if (cur.running) return
        val token = cur.activeSessionToken.ifBlank {
            "pomo_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        }
        val endEpoch = System.currentTimeMillis() + cur.remainingSeconds * 1000L
        val next = cur.copy(
            running = true,
            targetEndEpochMs = endEpoch,
            activeSessionToken = token
        )
        _pomodoroState.value = next
        viewModelScope.launch { preferencesManager.savePomodoroState(next) }
        startTicker()
    }

    fun pausePomodoro() {
        val cur = _pomodoroState.value
        if (!cur.running) return
        pomodoroTickerJob?.cancel()
        val remaining = ((cur.targetEndEpochMs - System.currentTimeMillis()) / 1000L)
            .toInt()
            .coerceAtLeast(1)
        val next = cur.copy(running = false, targetEndEpochMs = 0L, remainingSeconds = remaining)
        _pomodoroState.value = next
        viewModelScope.launch { preferencesManager.savePomodoroState(next) }
    }

    fun resetPomodoro() {
        pomodoroTickerJob?.cancel()
        val cur = _pomodoroState.value
        val durSec = when (cur.phase) {
            "STUDY" -> cur.studyMinutes * 60
            "SHORT_BREAK" -> cur.shortBreakMinutes * 60
            else -> cur.longBreakMinutes * 60
        }
        val next = cur.copy(
            running = false,
            targetEndEpochMs = 0L,
            remainingSeconds = durSec,
            activeSessionToken = ""
        )
        _pomodoroState.value = next
        viewModelScope.launch { preferencesManager.savePomodoroState(next) }
    }

    fun skipPomodoroBreak() {
        val cur = _pomodoroState.value
        if (cur.phase == "STUDY") return
        pomodoroTickerJob?.cancel()
        val next = cur.copy(
            phase = "STUDY",
            running = false,
            targetEndEpochMs = 0L,
            remainingSeconds = cur.studyMinutes * 60,
            activeSessionToken = ""
        )
        _pomodoroState.value = next
        viewModelScope.launch { preferencesManager.savePomodoroState(next) }
    }

    private fun startTicker() {
        pomodoroTickerJob?.cancel()
        pomodoroTickerJob = viewModelScope.launch {
            while (true) {
                val cur = _pomodoroState.value
                if (!cur.running) break
                val remaining = ((cur.targetEndEpochMs - System.currentTimeMillis()) / 1000L).toInt()
                if (remaining <= 0) {
                    completeCurrentPhase(cur)
                    break
                } else {
                    _pomodoroState.value = cur.copy(remainingSeconds = remaining)
                }
                delay(500L)
            }
        }
    }

    private suspend fun completeCurrentPhase(cur: PomodoroPersistedState) {
        if (cur.phase == "STUDY") {
            val token = cur.activeSessionToken.ifBlank { "pomo_${System.currentTimeMillis()}" }
            if (token != cur.recordedSessionToken) {
                repository.recordPomodoroSession(
                    sessionToken = token,
                    subject = cur.subject,
                    chapterName = cur.chapterName,
                    durationMinutes = cur.studyMinutes.toLong(),
                    dateIso = StudyDomainLogic.todayIso()
                )
            }
            val newCount = cur.completedStudyCount + 1
            val nextPhase = if (newCount % 4 == 0) "LONG_BREAK" else "SHORT_BREAK"
            val nextSec = if (nextPhase == "LONG_BREAK") cur.longBreakMinutes * 60 else cur.shortBreakMinutes * 60
            val next = cur.copy(
                phase = nextPhase,
                running = false,
                targetEndEpochMs = 0L,
                remainingSeconds = nextSec,
                completedStudyCount = newCount,
                activeSessionToken = "",
                recordedSessionToken = token
            )
            _pomodoroState.value = next
            preferencesManager.savePomodoroState(next)
            _statusBanner.value = "Focus session recorded (${cur.studyMinutes} mins)!"
        } else {
            val next = cur.copy(
                phase = "STUDY",
                running = false,
                targetEndEpochMs = 0L,
                remainingSeconds = cur.studyMinutes * 60,
                activeSessionToken = ""
            )
            _pomodoroState.value = next
            preferencesManager.savePomodoroState(next)
        }
    }

    // --- StudyX Multi-Turn Chatbot + Optional File/Image Attachment ---
    fun setChatSubject(subject: String) {
        _chatSubject.value = subject
    }

    fun clearChatAttachment() {
        _chatAttachment.value = null
    }

    fun attachDocToChat(doc: PdfDocument) {
        viewModelScope.launch {
            val res = offlineNotesStorage.prepareSourcePayload(currentUserId, doc)
            res.onSuccess { payload ->
                _chatAttachment.value = ChatAttachment(
                    title = payload.title,
                    kindLabel = payload.kindLabel,
                    payload = payload
                )
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Unable to attach file"
            }
        }
    }

    fun attachUriToChat(uri: Uri) {
        viewModelScope.launch {
            val res = offlineNotesStorage.prepareUriSourcePayload(uri, _chatSubject.value)
            res.onSuccess { payload ->
                _chatAttachment.value = ChatAttachment(
                    title = payload.title,
                    kindLabel = payload.kindLabel,
                    payload = payload
                )
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Unable to read selected file or image"
            }
        }
    }

    fun clearChat() {
        chatJob?.cancel()
        _chatMessages.value = emptyList()
        _chatUiState.value = ChatbotUiState.Idle
        _chatAttachment.value = null
    }

    fun sendChatMessage(rawText: String) {
        val text = rawText.trim()
        val pendingAttach = _chatAttachment.value
        val effectivePrompt = text.ifBlank {
            if (pendingAttach != null) "Summarize key CBSE points and important formulas from this ${pendingAttach.kindLabel}." else ""
        }
        if (effectivePrompt.isBlank()) return
        if (_chatUiState.value is ChatbotUiState.Thinking || _chatUiState.value is ChatbotUiState.Streaming) {
            return
        }

        val subject = _chatSubject.value
        val priorHistory = _chatMessages.value
        val userMsg = ChatMessage(
            id = "u_${UUID.randomUUID().toString().replace("-", "").take(10)}",
            isUser = true,
            text = effectivePrompt,
            subjectContext = subject,
            attachmentTitle = pendingAttach?.title
        )
        _chatMessages.value = priorHistory + userMsg
        _chatAttachment.value = null
        launchChatGeneration(
            priorHistory = priorHistory,
            subject = subject,
            userText = effectivePrompt,
            attachment = pendingAttach?.payload
        )
    }

    fun retryLastChatMessage() {
        val current = _chatMessages.value
        val lastUser = current.lastOrNull { it.isUser } ?: return
        val priorBeforeLastUser = current.dropLastWhile { !it.isUser }.dropLast(1)
        launchChatGeneration(
            priorHistory = priorBeforeLastUser,
            subject = lastUser.subjectContext,
            userText = lastUser.text,
            attachment = null
        )
    }

    private fun launchChatGeneration(
        priorHistory: List<ChatMessage>,
        subject: String,
        userText: String,
        attachment: UploadedSourcePayload?
    ) {
        chatJob?.cancel()
        chatJob = viewModelScope.launch {
            _chatUiState.value = ChatbotUiState.Thinking
            try {
                var replyText = ""
                aiRepository.streamChatReply(
                    priorMessages = priorHistory,
                    subjectContext = subject,
                    userMessage = userText,
                    attachment = attachment
                ).collect { chunk ->
                    when (chunk) {
                        is ChatStreamChunk.Delta -> {
                            _chatUiState.value = ChatbotUiState.Streaming(chunk.accumulatedText)
                        }
                        is ChatStreamChunk.Completed -> {
                            replyText = chunk.fullText
                        }
                    }
                }
                val cleanFinal = ReadableStudyFormatter.formatReadableStudyText(replyText)
                if (cleanFinal.isNotBlank()) {
                    val botMsg = ChatMessage(
                        id = "b_${UUID.randomUUID().toString().replace("-", "").take(10)}",
                        isUser = false,
                        text = cleanFinal,
                        subjectContext = subject
                    )
                    _chatMessages.value = _chatMessages.value + botMsg
                    _chatUiState.value = ChatbotUiState.Idle
                } else {
                    _chatUiState.value = ChatbotUiState.Error("Chatbot returned an empty reply. Please retry.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chatbot request timed out", e)
                _chatUiState.value = ChatbotUiState.Error("Reply timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chatbot request failed", e)
                _chatUiState.value = ChatbotUiState.Error(aiRepository.formatReadableError(e))
            }
        }
    }

    // --- Grounded Important Questions & Mock Test Generation from Uploaded Files & Images ---
    fun dismissFileGeneration() {
        fileGenJob?.cancel()
        _fileGenerationState.value = FileGenerationUiState.Idle
    }

    fun generateImportantQuestionsFromDoc(
        doc: PdfDocument,
        count: Int = 8,
        styleChoice: GeneratedQuestionStyle = GeneratedQuestionStyle.MIXED,
        difficultyChoice: GeneratedDifficultyChoice = GeneratedDifficultyChoice.MIXED
    ) {
        runFileGeneration(
            sourceTitle = doc.title,
            modeLabel = "Important Questions",
            payloadLoader = { offlineNotesStorage.prepareSourcePayload(currentUserId, doc) },
            subjectHint = doc.subject
        ) { payload, subj ->
            val (detectedSubject, questions) = aiRepository.generateImportantQuestionsFromSource(
                payload = payload,
                subjectHint = subj,
                count = count,
                styleChoice = styleChoice,
                difficultyChoice = difficultyChoice
            )
            _fileGenerationState.value = FileGenerationUiState.ImportantQuestionsReady(
                sourceTitle = payload.title,
                subject = detectedSubject,
                questions = questions,
                savedToBank = false
            )
        }
    }

    fun generateImportantQuestionsFromUri(
        uri: Uri,
        subjectHint: String,
        count: Int = 8,
        styleChoice: GeneratedQuestionStyle = GeneratedQuestionStyle.MIXED,
        difficultyChoice: GeneratedDifficultyChoice = GeneratedDifficultyChoice.MIXED
    ) {
        runFileGeneration(
            sourceTitle = "Selected File",
            modeLabel = "Important Questions",
            payloadLoader = { offlineNotesStorage.prepareUriSourcePayload(uri, subjectHint) },
            subjectHint = subjectHint
        ) { payload, subj ->
            val (detectedSubject, questions) = aiRepository.generateImportantQuestionsFromSource(
                payload = payload,
                subjectHint = subj,
                count = count,
                styleChoice = styleChoice,
                difficultyChoice = difficultyChoice
            )
            _fileGenerationState.value = FileGenerationUiState.ImportantQuestionsReady(
                sourceTitle = payload.title,
                subject = detectedSubject,
                questions = questions,
                savedToBank = false
            )
        }
    }

    fun extractDirectQuestionsFromText(
        rawText: String,
        subjectHint: String,
        topicHint: String = "Direct Text Upload"
    ) {
        val trimmed = rawText.trim()
        if (trimmed.isBlank()) {
            _statusBanner.value = "Please paste or type at least one question."
            return
        }
        val title = topicHint.trim().ifBlank { "Direct Text Upload" }
        val payload = UploadedSourcePayload.TextContent(
            title = title,
            subject = subjectHint.ifBlank { "Physics" },
            kindLabel = "Direct Question Text",
            text = trimmed.take(45_000)
        )
        runFileGeneration(
            sourceTitle = title,
            modeLabel = "Direct Questions",
            payloadLoader = { Result.success(payload) },
            subjectHint = subjectHint
        ) { loadedPayload, subj ->
            val (detectedSubject, questions) = aiRepository.extractDirectQuestionsFromSource(
                payload = loadedPayload,
                subjectHint = subj,
                sourceLabelOverride = "Direct Text"
            )
            _fileGenerationState.value = FileGenerationUiState.ImportantQuestionsReady(
                sourceTitle = title,
                subject = detectedSubject,
                questions = questions,
                savedToBank = false
            )
        }
    }

    fun parseDirectQuestionsTextOffline(
        rawText: String,
        subjectHint: String,
        topicHint: String = "Direct Text Upload"
    ): Boolean {
        val parsed = DirectQuestionTextParser.parse(
            rawText = rawText,
            subject = subjectHint.ifBlank { "Physics" },
            chapterName = topicHint.ifBlank { "Direct Text Upload" },
            sourceLabel = "Direct Text"
        )
        if (parsed.isEmpty()) {
            _statusBanner.value = "Could not find questions in that text. Separate questions by blank lines or numbers."
            return false
        }
        _fileGenerationState.value = FileGenerationUiState.ImportantQuestionsReady(
            sourceTitle = topicHint.ifBlank { "Direct Text Upload" },
            subject = subjectHint.ifBlank { "Physics" },
            questions = parsed,
            savedToBank = false
        )
        return true
    }

    fun extractDirectQuestionsFromUri(
        uri: Uri,
        subjectHint: String,
        isCameraCapture: Boolean = false
    ) {
        val label = if (isCameraCapture) "Camera Capture" else "Uploaded File"
        runFileGeneration(
            sourceTitle = label,
            modeLabel = "Direct Questions",
            payloadLoader = { offlineNotesStorage.prepareUriSourcePayload(uri, subjectHint) },
            subjectHint = subjectHint
        ) { payload, subj ->
            val (detectedSubject, questions) = aiRepository.extractDirectQuestionsFromSource(
                payload = payload,
                subjectHint = subj,
                sourceLabelOverride = if (isCameraCapture) "Camera Capture" else null
            )
            _fileGenerationState.value = FileGenerationUiState.ImportantQuestionsReady(
                sourceTitle = if (isCameraCapture) "Camera Photo" else payload.title,
                subject = detectedSubject,
                questions = questions,
                savedToBank = false
            )
        }
    }

    fun extractDirectQuestionsFromDoc(doc: PdfDocument) {
        runFileGeneration(
            sourceTitle = doc.title,
            modeLabel = "Direct Questions",
            payloadLoader = { offlineNotesStorage.prepareSourcePayload(currentUserId, doc) },
            subjectHint = doc.subject
        ) { payload, subj ->
            val (detectedSubject, questions) = aiRepository.extractDirectQuestionsFromSource(
                payload = payload,
                subjectHint = subj
            )
            _fileGenerationState.value = FileGenerationUiState.ImportantQuestionsReady(
                sourceTitle = payload.title,
                subject = detectedSubject,
                questions = questions,
                savedToBank = false
            )
        }
    }

    fun generateMockTestFromDoc(
        doc: PdfDocument,
        count: Int = 10,
        durationMinutes: Int = 15,
        difficultyChoice: GeneratedDifficultyChoice = GeneratedDifficultyChoice.MIXED,
        onReadyToLaunch: (() -> Unit)? = null
    ) {
        runFileGeneration(
            sourceTitle = doc.title,
            modeLabel = "Mock Test",
            payloadLoader = { offlineNotesStorage.prepareSourcePayload(currentUserId, doc) },
            subjectHint = doc.subject
        ) { payload, subj ->
            val (detectedSubject, questions) = aiRepository.generateMockTestFromSource(
                payload = payload,
                subjectHint = subj,
                count = count,
                difficultyChoice = difficultyChoice
            )
            _pendingGeneratedMockTest.value = PendingGeneratedMockTest(
                title = "${payload.title.substringBeforeLast('.').take(28)} Mock Test",
                subject = detectedSubject,
                sourceTitle = payload.title,
                questions = questions,
                durationMinutes = durationMinutes.coerceIn(5, 60)
            )
            _fileGenerationState.value = FileGenerationUiState.Idle
            onReadyToLaunch?.invoke()
        }
    }

    fun generateMockTestFromUri(
        uri: Uri,
        subjectHint: String,
        count: Int = 10,
        durationMinutes: Int = 15,
        difficultyChoice: GeneratedDifficultyChoice = GeneratedDifficultyChoice.MIXED,
        onReadyToLaunch: (() -> Unit)? = null
    ) {
        runFileGeneration(
            sourceTitle = "Selected File",
            modeLabel = "Mock Test",
            payloadLoader = { offlineNotesStorage.prepareUriSourcePayload(uri, subjectHint) },
            subjectHint = subjectHint
        ) { payload, subj ->
            val (detectedSubject, questions) = aiRepository.generateMockTestFromSource(
                payload = payload,
                subjectHint = subj,
                count = count,
                difficultyChoice = difficultyChoice
            )
            _pendingGeneratedMockTest.value = PendingGeneratedMockTest(
                title = "${payload.title.substringBeforeLast('.').take(28)} Mock Test",
                subject = detectedSubject,
                sourceTitle = payload.title,
                questions = questions,
                durationMinutes = durationMinutes.coerceIn(5, 60)
            )
            _fileGenerationState.value = FileGenerationUiState.Idle
            onReadyToLaunch?.invoke()
        }
    }

    fun saveGeneratedImportantQuestionsToBank(selectedIds: Set<String> = emptySet()) {
        val state = _fileGenerationState.value as? FileGenerationUiState.ImportantQuestionsReady ?: return
        if (state.savedToBank || state.questions.isEmpty()) return
        val chosen = if (selectedIds.isEmpty()) {
            state.questions
        } else {
            state.questions.filter { it.id in selectedIds }
        }
        if (chosen.isEmpty()) return
        viewModelScope.launch {
            val customList = chosen.map { q ->
                CustomQuestion(
                    userId = currentUserId,
                    board = q.board,
                    academicYear = q.academicYear,
                    academicClass = q.academicClass,
                    subject = q.subject,
                    chapterId = q.chapterId,
                    chapterName = q.chapterName,
                    topic = q.topic,
                    questionType = q.questionType.name,
                    sourceCategory = QuestionSourceCategory.IMPORTANT_CONCEPT.name,
                    marks = q.marks.toLong(),
                    difficulty = q.difficulty.name,
                    sourceLabel = q.sourceLabel,
                    prompt = q.prompt,
                    options = q.options,
                    correctAnswer = q.correctAnswer,
                    explanation = q.explanation
                )
            }
            val res = repository.addCustomQuestionsBatch(customList)
            res.onSuccess { count ->
                _fileGenerationState.value = state.copy(savedToBank = true)
                _statusBanner.value = "Saved $count selected question(s) from '${state.sourceTitle}' to Question Bank"
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Could not save generated questions"
            }
        }
    }

    fun launchImportantQuestionsAsMockTest(
        selectedIds: Set<String> = emptySet(),
        onReadyToLaunch: () -> Unit
    ) {
        val state = _fileGenerationState.value as? FileGenerationUiState.ImportantQuestionsReady ?: return
        val chosen = if (selectedIds.isEmpty()) {
            state.questions
        } else {
            state.questions.filter { it.id in selectedIds }
        }
        if (chosen.isEmpty()) return
        _pendingGeneratedMockTest.value = PendingGeneratedMockTest(
            title = "${state.sourceTitle.substringBeforeLast('.').take(28)} Practice Test",
            subject = state.subject,
            sourceTitle = state.sourceTitle,
            questions = chosen,
            durationMinutes = (chosen.size * 2).coerceIn(5, 30)
        )
        _fileGenerationState.value = FileGenerationUiState.Idle
        onReadyToLaunch()
    }

    fun consumePendingGeneratedMockTest(): PendingGeneratedMockTest? {
        val pending = _pendingGeneratedMockTest.value ?: return null
        _pendingGeneratedMockTest.value = null
        return pending
    }

    private fun runFileGeneration(
        sourceTitle: String,
        modeLabel: String,
        payloadLoader: suspend () -> Result<UploadedSourcePayload>,
        subjectHint: String,
        generator: suspend (UploadedSourcePayload, String) -> Unit
    ) {
        fileGenJob?.cancel()
        fileGenJob = viewModelScope.launch {
            _fileGenerationState.value = FileGenerationUiState.Extracting(sourceTitle, modeLabel)
            try {
                val payloadRes = payloadLoader()
                val payload = payloadRes.getOrElse { err ->
                    _fileGenerationState.value = FileGenerationUiState.Error(
                        err.localizedMessage ?: "Could not read the selected file or image."
                    )
                    return@launch
                }
                _fileGenerationState.value = FileGenerationUiState.Generating(payload.title, modeLabel)
                generator(payload, subjectHint)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "File generation timed out", e)
                _fileGenerationState.value = FileGenerationUiState.Error(
                    "Generation timed out for large file. Try a shorter PDF, fewer pages, or a clearer image."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "File generation failed", e)
                _fileGenerationState.value = FileGenerationUiState.Error(aiRepository.formatReadableError(e))
            }
        }
    }

    fun buildExportJson(): String {
        val profile = (profileState.value as? UiState.Success)?.data
        return JSONObject().apply {
            put("app", "StudyX")
            put("exportedAt", StudyDomainLogic.todayIso())
            put("studentName", profile?.fullName ?: "")
            put("board", profile?.board ?: "CBSE")
            put("class", profile?.academicClass ?: "12")
            put("stream", profile?.stream ?: "Science PCM")
            put("totalNotes", notes.value.size)
            put("totalUploadedFiles", pdfDocs.value.size)
            put("totalTestAttempts", testAttempts.value.size)
            put("totalMistakes", mistakes.value.size)
            put("totalPomodoroSessions", pomodoroSessions.value.size)
            put("notes", JSONArray(notes.value.map { n ->
                JSONObject().apply {
                    put("title", n.title)
                    put("subject", n.subject)
                    put("chapter", n.chapterName)
                    put("content", n.content)
                }
            }))
            put("testAttempts", JSONArray(testAttempts.value.map { t ->
                JSONObject().apply {
                    put("title", t.title)
                    put("score", "${t.obtainedMarks}/${t.totalMarks}")
                    put("accuracy", "${t.accuracyPercent}%")
                }
            }))
        }.toString(2)
    }

    suspend fun deleteAccountData(): Result<Unit> {
        offlineNotesStorage.clearUserFiles(currentUserId)
        return repository.deleteAllUserData(currentUserId)
    }

    override fun onCleared() {
        super.onCleared()
        pomodoroTickerJob?.cancel()
    }
}
