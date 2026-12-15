package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.AcademicCatalog
import com.example.data.model.ChapterDifficulty
import com.example.data.model.ChapterProgress
import com.example.data.model.ChapterStatus
import com.example.data.model.CustomQuestion
import com.example.data.model.FormulaItem
import com.example.data.model.HabitDefinition
import com.example.data.model.HabitLog
import com.example.data.model.MistakeEntry
import com.example.data.model.PdfDocument
import com.example.data.model.PomodoroSession
import com.example.data.model.QuestionSourceCategory
import com.example.data.model.QuestionState
import com.example.data.model.QuestionType
import com.example.data.model.SessionPriority
import com.example.data.model.SessionStatus
import com.example.data.model.StudyNote
import com.example.data.model.StudySession
import com.example.data.model.TestAttempt
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

class StudyRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private suspend fun awaitWithOfflineGrace(task: Task<Void>) {
        // Offline writes are persisted immediately in Firestore's local cache; avoid blocking indefinitely when offline
        withTimeoutOrNull(1500L) {
            task.await()
        }
    }

    private suspend fun getSnapshotOfflineSafe(ref: DocumentReference): DocumentSnapshot? {
        return withTimeoutOrNull(1500L) {
            try {
                ref.get().await()
            } catch (_: Exception) {
                null
            }
        } ?: try {
            ref.get(Source.CACHE).await()
        } catch (_: Exception) {
            null
        }
    }

    private fun <T> observeSubcollection(
        uid: String,
        subcollection: String,
        clazz: Class<T>,
        queryTransform: (Query) -> Query = { it }
    ): Flow<List<T>> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$uid/$subcollection"
        val baseRef = userDoc(uid).collection(subcollection)
        emitAll(
            queryTransform(baseRef)
                .snapshots()
                .map { snap ->
                    snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeChapters(uid: String): Flow<List<ChapterProgress>> =
        observeSubcollection(uid, "chapters", ChapterProgress::class.java)

    fun observeCustomQuestions(uid: String): Flow<List<CustomQuestion>> =
        observeSubcollection(uid, "questions", CustomQuestion::class.java)

    fun observeQuestionStates(uid: String): Flow<List<QuestionState>> =
        observeSubcollection(uid, "questionStates", QuestionState::class.java)

    fun observeTestAttempts(uid: String): Flow<List<TestAttempt>> =
        observeSubcollection(uid, "testAttempts", TestAttempt::class.java)

    fun observeMistakes(uid: String): Flow<List<MistakeEntry>> =
        observeSubcollection(uid, "mistakes", MistakeEntry::class.java)

    fun observeStudySessions(uid: String): Flow<List<StudySession>> =
        observeSubcollection(uid, "studySessions", StudySession::class.java)

    fun observeHabits(uid: String): Flow<List<HabitDefinition>> =
        observeSubcollection(uid, "habits", HabitDefinition::class.java)

    fun observeHabitLogs(uid: String): Flow<List<HabitLog>> =
        observeSubcollection(uid, "habitLogs", HabitLog::class.java)

    fun observePomodoroSessions(uid: String): Flow<List<PomodoroSession>> =
        observeSubcollection(uid, "pomodoroSessions", PomodoroSession::class.java)

    fun observeFormulas(uid: String): Flow<List<FormulaItem>> =
        observeSubcollection(uid, "formulas", FormulaItem::class.java)

    fun observeNotes(uid: String): Flow<List<StudyNote>> =
        observeSubcollection(uid, "notes", StudyNote::class.java)

    fun observePdfDocs(uid: String): Flow<List<PdfDocument>> =
        observeSubcollection(uid, "pdfDocs", PdfDocument::class.java)

    suspend fun ensureUserInitialized(
        uid: String,
        displayName: String?,
        email: String?,
        photoUrl: String?
    ): Result<Unit> {
        val docPath = "users/$uid"
        return try {
            val signedInUid = requireUserId()
            check(signedInUid == uid) { "Signed-in user mismatch" }
            val profileSnap = withTimeoutOrNull(2500L) {
                try {
                    userDoc(uid).get().await()
                } catch (_: Exception) {
                    null
                }
            } ?: try {
                userDoc(uid).get(Source.CACHE).await()
            } catch (_: Exception) {
                null
            }

            if (profileSnap == null || !profileSnap.exists()) {
                val safeName = (displayName?.takeIf { it.isNotBlank() } ?: "CBSE Student").take(120)
                val safeEmail = (email ?: "").take(200)
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "fullName" to safeName,
                    "email" to safeEmail,
                    "board" to "CBSE",
                    "academicClass" to "12",
                    "academicYear" to "2026-27",
                    "stream" to "Science PCM",
                    "selectedSubjects" to listOf("Physics", "Chemistry", "Mathematics", "English Core"),
                    "examDateMillis" to (System.currentTimeMillis() + 75L * 86_400_000L),
                    "dailyStudyTargetMinutes" to 240L,
                    "preferredStudyHours" to "06:00 AM - 08:30 AM, 05:30 PM - 08:30 PM",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!photoUrl.isNullOrBlank()) {
                    payload["photoUrl"] = photoUrl.take(1000)
                }
                awaitWithOfflineGrace(userDoc(uid).set(payload))
            }

            // Seed default habits once if none exist
            val existingHabits = withTimeoutOrNull(2500L) {
                try {
                    userDoc(uid).collection("habits").limit(1).get().await()
                } catch (_: Exception) {
                    null
                }
            } ?: try {
                userDoc(uid).collection("habits").limit(1).get(Source.CACHE).await()
            } catch (_: Exception) {
                null
            }
            if (existingHabits != null && existingHabits.isEmpty) {
                val batch = db.batch()
                AcademicCatalog.defaultHabits.forEach { habit ->
                    val ref = userDoc(uid).collection("habits").document(habit.id)
                    batch.set(
                        ref,
                        mapOf(
                            "userId" to uid,
                            "name" to habit.name,
                            "targetValue" to habit.targetValue,
                            "unit" to habit.unit,
                            "active" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                awaitWithOfflineGrace(batch.commit())
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(profile: UserProfile): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docPath = "users/$uid"
        return try {
            require(profile.fullName.isNotBlank()) { "Full name is required" }
            require(profile.dailyStudyTargetMinutes in 15L..1440L) { "Daily target must be 15..1440 min" }
            val updates = mutableMapOf<String, Any>(
                "fullName" to profile.fullName.trim().take(120),
                "board" to profile.board.trim().ifBlank { "CBSE" }.take(40),
                "academicClass" to profile.academicClass.trim().ifBlank { "12" }.take(20),
                "academicYear" to profile.academicYear.trim().ifBlank { "2026-27" }.take(30),
                "stream" to profile.stream.trim().ifBlank { "Science PCM" }.take(60),
                "selectedSubjects" to profile.selectedSubjects.take(15),
                "examDateMillis" to profile.examDateMillis.coerceAtLeast(0L),
                "dailyStudyTargetMinutes" to profile.dailyStudyTargetMinutes.coerceIn(15L, 1440L),
                "preferredStudyHours" to (profile.preferredStudyHours ?: "").take(160),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            awaitWithOfflineGrace(userDoc(uid).update(updates))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertChapterProgress(
        chapterId: String,
        subject: String,
        name: String,
        difficulty: ChapterDifficulty,
        status: ChapterStatus,
        completionPercent: Int,
        revisionCount: Int,
        academicYear: String,
        customChapter: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = sanitizeId(chapterId)
        val docPath = "users/$uid/chapters/$docId"
        return try {
            val ref = userDoc(uid).collection("chapters").document(docId)
            val snap = getSnapshotOfflineSafe(ref)
            val clampedPercent = completionPercent.coerceIn(0, 100).toLong()
            val clampedRev = revisionCount.coerceIn(0, 1000).toLong()
            if (snap != null && snap.exists()) {
                awaitWithOfflineGrace(
                    ref.update(
                        mapOf(
                            "subject" to subject.take(60),
                            "name" to name.take(160),
                            "difficulty" to difficulty.name,
                            "status" to status.name,
                            "completionPercent" to clampedPercent,
                            "revisionCount" to clampedRev,
                            "academicYear" to academicYear.take(30),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            } else {
                awaitWithOfflineGrace(
                    ref.set(
                        mapOf(
                            "userId" to uid,
                            "subject" to subject.take(60),
                            "name" to name.take(160),
                            "difficulty" to difficulty.name,
                            "status" to status.name,
                            "completionPercent" to clampedPercent,
                            "revisionCount" to clampedRev,
                            "academicYear" to academicYear.take(30),
                            "customChapter" to customChapter,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addCustomQuestion(question: CustomQuestion): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = sanitizeId(question.id.ifBlank { "cq_${UUID.randomUUID().toString().replace("-", "").take(16)}" })
        val docPath = "users/$uid/questions/$docId"
        return try {
            require(question.prompt.isNotBlank()) { "Question prompt is required" }
            require(question.correctAnswer.isNotBlank()) { "Answer is required" }
            awaitWithOfflineGrace(
                userDoc(uid).collection("questions").document(docId).set(
                    mapOf(
                        "userId" to uid,
                        "board" to question.board.ifBlank { "CBSE" }.take(40),
                        "academicYear" to question.academicYear.ifBlank { "2026-27" }.take(30),
                        "academicClass" to question.academicClass.ifBlank { "12" }.take(20),
                        "subject" to question.subject.take(60),
                        "chapterId" to sanitizeId(question.chapterId.ifBlank { "custom" }),
                        "chapterName" to question.chapterName.ifBlank { "General" }.take(160),
                        "topic" to question.topic.take(160),
                        "questionType" to question.questionType,
                        "sourceCategory" to question.sourceCategory,
                        "marks" to question.marks.coerceIn(1L, 20L),
                        "difficulty" to question.difficulty,
                        "sourceLabel" to question.sourceLabel.ifBlank { "Personal Question" }.take(120),
                        "prompt" to question.prompt.trim().take(4000),
                        "options" to question.options.take(6),
                        "correctAnswer" to question.correctAnswer.trim().take(2000),
                        "explanation" to question.explanation.trim().take(4000),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addCustomQuestionsBatch(questions: List<CustomQuestion>): Result<Int> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (questions.isEmpty()) return Result.success(0)
        val docPath = "users/$uid/questions"
        return try {
            val batch = db.batch()
            var count = 0
            questions.forEach { question ->
                if (question.prompt.isNotBlank() && question.correctAnswer.isNotBlank()) {
                    val docId = sanitizeId(
                        question.id.ifBlank { "cq_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
                    )
                    val ref = userDoc(uid).collection("questions").document(docId)
                    batch.set(
                        ref,
                        mapOf(
                            "userId" to uid,
                            "board" to question.board.ifBlank { "CBSE" }.take(40),
                            "academicYear" to question.academicYear.ifBlank { "2026-27" }.take(30),
                            "academicClass" to question.academicClass.ifBlank { "12" }.take(20),
                            "subject" to question.subject.ifBlank { "Physics" }.take(60),
                            "chapterId" to sanitizeId(question.chapterId.ifBlank { "uploaded_file" }),
                            "chapterName" to question.chapterName.ifBlank { "Uploaded Study File" }.take(160),
                            "topic" to question.topic.take(160),
                            "questionType" to question.questionType,
                            "sourceCategory" to question.sourceCategory,
                            "marks" to question.marks.coerceIn(1L, 20L),
                            "difficulty" to question.difficulty,
                            "sourceLabel" to question.sourceLabel.ifBlank { "Uploaded File" }.take(120),
                            "prompt" to question.prompt.trim().take(4000),
                            "options" to question.options.take(6),
                            "correctAnswer" to question.correctAnswer.trim().take(2000),
                            "explanation" to question.explanation.trim().take(4000),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    count++
                }
            }
            if (count > 0) {
                awaitWithOfflineGrace(batch.commit())
            }
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setQuestionState(
        questionId: String,
        bookmarked: Boolean,
        difficult: Boolean,
        completed: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = sanitizeId(questionId)
        val docPath = "users/$uid/questionStates/$docId"
        return try {
            val ref = userDoc(uid).collection("questionStates").document(docId)
            val snap = getSnapshotOfflineSafe(ref)
            if (snap != null && snap.exists()) {
                awaitWithOfflineGrace(
                    ref.update(
                        mapOf(
                            "bookmarked" to bookmarked,
                            "difficult" to difficult,
                            "completed" to completed,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            } else {
                awaitWithOfflineGrace(
                    ref.set(
                        mapOf(
                            "userId" to uid,
                            "bookmarked" to bookmarked,
                            "difficult" to difficult,
                            "completed" to completed,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveTestAttemptAndMistakes(
        attempt: TestAttempt,
        mistakes: List<MistakeEntry>
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val attemptId = "test_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val docPath = "users/$uid/testAttempts/$attemptId"
        return try {
            val batch = db.batch()
            val attemptRef = userDoc(uid).collection("testAttempts").document(attemptId)
            batch.set(
                attemptRef,
                mapOf(
                    "userId" to uid,
                    "title" to attempt.title.ifBlank { "Mock Test" }.take(160),
                    "subjectFilter" to attempt.subjectFilter.ifBlank { "All" }.take(60),
                    "chapterFilter" to attempt.chapterFilter.ifBlank { "All" }.take(160),
                    "totalMarks" to attempt.totalMarks.coerceIn(1L, 1000L),
                    "obtainedMarks" to attempt.obtainedMarks.coerceIn(0L, 1000L),
                    "correctCount" to attempt.correctCount.coerceIn(0L, 500L),
                    "incorrectCount" to attempt.incorrectCount.coerceIn(0L, 500L),
                    "unansweredCount" to attempt.unansweredCount.coerceIn(0L, 500L),
                    "accuracyPercent" to attempt.accuracyPercent.coerceIn(0L, 100L),
                    "durationSeconds" to attempt.durationSeconds.coerceIn(0L, 86400L),
                    "weakChapters" to attempt.weakChapters.take(30),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            mistakes.forEach { mistake ->
                val mistakeId = sanitizeId("m_${mistake.questionId}_${System.currentTimeMillis() % 100000}")
                val mRef = userDoc(uid).collection("mistakes").document(mistakeId)
                batch.set(
                    mRef,
                    mapOf(
                        "userId" to uid,
                        "questionId" to mistake.questionId.take(128),
                        "subject" to mistake.subject.ifBlank { "General" }.take(60),
                        "chapterName" to mistake.chapterName.ifBlank { "General" }.take(160),
                        "questionPrompt" to mistake.questionPrompt.ifBlank { "Question" }.take(4000),
                        "selectedAnswer" to mistake.selectedAnswer.take(2000),
                        "correctAnswer" to mistake.correctAnswer.ifBlank { "See explanation" }.take(2000),
                        "explanation" to mistake.explanation.take(4000),
                        "revised" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            awaitWithOfflineGrace(batch.commit())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMistakeRevised(mistakeId: String, revised: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = sanitizeId(mistakeId)
        val docPath = "users/$uid/mistakes/$docId"
        return try {
            awaitWithOfflineGrace(
                userDoc(uid).collection("mistakes").document(docId).update(
                    mapOf(
                        "revised" to revised,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMistake(mistakeId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = sanitizeId(mistakeId)
        val docPath = "users/$uid/mistakes/$docId"
        return try {
            awaitWithOfflineGrace(userDoc(uid).collection("mistakes").document(docId).delete())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveStudySession(session: StudySession): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val isNew = session.id.isBlank()
        val docId = sanitizeId(if (isNew) "sess_${UUID.randomUUID().toString().replace("-", "").take(16)}" else session.id)
        val docPath = "users/$uid/studySessions/$docId"
        return try {
            val ref = userDoc(uid).collection("studySessions").document(docId)
            val clampedDur = session.durationMinutes.coerceIn(5L, 600L)
            val safeSubject = session.subject.ifBlank { "General" }.take(60)
            val safeChapter = session.chapterName.ifBlank { "General" }.take(160)
            val safeTime = session.timeLabel.ifBlank { "05:00 PM" }.take(40)
            if (isNew) {
                awaitWithOfflineGrace(
                    ref.set(
                        mapOf(
                            "userId" to uid,
                            "subject" to safeSubject,
                            "chapterName" to safeChapter,
                            "dateIso" to session.dateIso.take(20),
                            "timeLabel" to safeTime,
                            "durationMinutes" to clampedDur,
                            "priority" to session.priority,
                            "description" to session.description.take(500),
                            "status" to session.status,
                            "autoGenerated" to session.autoGenerated,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            } else {
                awaitWithOfflineGrace(
                    ref.update(
                        mapOf(
                            "subject" to safeSubject,
                            "chapterName" to safeChapter,
                            "dateIso" to session.dateIso.take(20),
                            "timeLabel" to safeTime,
                            "durationMinutes" to clampedDur,
                            "priority" to session.priority,
                            "description" to session.description.take(500),
                            "status" to session.status,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveStudySessionsBatch(sessions: List<StudySession>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docPath = "users/$uid/studySessions"
        return try {
            val batch = db.batch()
            sessions.forEach { session ->
                val docId = sanitizeId("plan_${UUID.randomUUID().toString().replace("-", "").take(16)}")
                val ref = userDoc(uid).collection("studySessions").document(docId)
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "subject" to session.subject.ifBlank { "General" }.take(60),
                        "chapterName" to session.chapterName.ifBlank { "General" }.take(160),
                        "dateIso" to session.dateIso.take(20),
                        "timeLabel" to session.timeLabel.ifBlank { "05:00 PM" }.take(40),
                        "durationMinutes" to session.durationMinutes.coerceIn(5L, 600L),
                        "priority" to session.priority,
                        "description" to session.description.take(500),
                        "status" to SessionStatus.PLANNED.name,
                        "autoGenerated" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            awaitWithOfflineGrace(batch.commit())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteStudySession(sessionId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = sanitizeId(sessionId)
        val docPath = "users/$uid/studySessions/$docId"
        return try {
            awaitWithOfflineGrace(userDoc(uid).collection("studySessions").document(docId).delete())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addHabit(name: String, targetValue: Long, unit: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = sanitizeId("habit_${UUID.randomUUID().toString().replace("-", "").take(14)}")
        val docPath = "users/$uid/habits/$docId"
        return try {
            require(name.isNotBlank()) { "Habit name is required" }
            awaitWithOfflineGrace(
                userDoc(uid).collection("habits").document(docId).set(
                    mapOf(
                        "userId" to uid,
                        "name" to name.trim().take(80),
                        "targetValue" to targetValue.coerceIn(1L, 10000L),
                        "unit" to unit.trim().ifBlank { "times" }.take(30),
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertHabitLog(
        dateIso: String,
        habitId: String,
        loggedValue: Long,
        targetValue: Long
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanHabitId = sanitizeId(habitId)
        val docId = sanitizeId("${dateIso}_${cleanHabitId}")
        val docPath = "users/$uid/habitLogs/$docId"
        return try {
            val ref = userDoc(uid).collection("habitLogs").document(docId)
            val snap = getSnapshotOfflineSafe(ref)
            val clamped = loggedValue.coerceIn(0L, 10000L)
            val completed = clamped >= targetValue
            if (snap != null && snap.exists()) {
                awaitWithOfflineGrace(
                    ref.update(
                        mapOf(
                            "loggedValue" to clamped,
                            "completed" to completed,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            } else {
                awaitWithOfflineGrace(
                    ref.set(
                        mapOf(
                            "userId" to uid,
                            "dateIso" to dateIso.take(20),
                            "habitId" to cleanHabitId,
                            "loggedValue" to clamped,
                            "completed" to completed,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // Deterministic sessionToken prevents duplicate study-time recording on reload/restart
    suspend fun recordPomodoroSession(
        sessionToken: String,
        subject: String,
        chapterName: String,
        durationMinutes: Long,
        dateIso: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = sanitizeId(sessionToken)
        val docPath = "users/$uid/pomodoroSessions/$docId"
        return try {
            val ref = userDoc(uid).collection("pomodoroSessions").document(docId)
            val snap = getSnapshotOfflineSafe(ref)
            if (snap == null || !snap.exists()) {
                awaitWithOfflineGrace(
                    ref.set(
                        mapOf(
                            "userId" to uid,
                            "subject" to subject.ifBlank { "Physics" }.take(60),
                            "chapterName" to chapterName.take(160),
                            "durationMinutes" to durationMinutes.coerceIn(1L, 240L),
                            "dateIso" to dateIso.take(20),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertFormula(
        formulaId: String,
        subject: String,
        chapterName: String,
        topic: String,
        title: String,
        expression: String,
        personalNote: String,
        bookmarked: Boolean,
        userCreated: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = sanitizeId(formulaId.ifBlank { "uf_${UUID.randomUUID().toString().replace("-", "").take(16)}" })
        val docPath = "users/$uid/formulas/$docId"
        return try {
            val ref = userDoc(uid).collection("formulas").document(docId)
            val snap = getSnapshotOfflineSafe(ref)
            val safeChapter = chapterName.ifBlank { "General" }.take(160)
            val safeSubject = subject.ifBlank { "Physics" }.take(60)
            val safeTitle = title.ifBlank { "Formula" }.take(200)
            val safeExpression = expression.ifBlank { "-" }.take(1500)
            if (snap != null && snap.exists()) {
                awaitWithOfflineGrace(
                    ref.update(
                        mapOf(
                            "topic" to topic.take(160),
                            "title" to safeTitle,
                            "expression" to safeExpression,
                            "personalNote" to personalNote.take(2000),
                            "bookmarked" to bookmarked,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            } else {
                awaitWithOfflineGrace(
                    ref.set(
                        mapOf(
                            "userId" to uid,
                            "subject" to safeSubject,
                            "chapterName" to safeChapter,
                            "topic" to topic.take(160),
                            "title" to safeTitle,
                            "expression" to safeExpression,
                            "personalNote" to personalNote.take(2000),
                            "bookmarked" to bookmarked,
                            "userCreated" to userCreated,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveNote(note: StudyNote): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val isNew = note.id.isBlank()
        val docId = sanitizeId(if (isNew) "note_${UUID.randomUUID().toString().replace("-", "").take(16)}" else note.id)
        val docPath = "users/$uid/notes/$docId"
        return try {
            require(note.title.isNotBlank()) { "Note title is required" }
            val ref = userDoc(uid).collection("notes").document(docId)
            val safeSubject = note.subject.ifBlank { "Physics" }.take(60)
            if (isNew) {
                awaitWithOfflineGrace(
                    ref.set(
                        mapOf(
                            "userId" to uid,
                            "title" to note.title.trim().take(200),
                            "content" to note.content.take(20000),
                            "subject" to safeSubject,
                            "chapterName" to note.chapterName.take(160),
                            "pinned" to note.pinned,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            } else {
                awaitWithOfflineGrace(
                    ref.update(
                        mapOf(
                            "title" to note.title.trim().take(200),
                            "content" to note.content.take(20000),
                            "subject" to safeSubject,
                            "chapterName" to note.chapterName.take(160),
                            "pinned" to note.pinned,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteNote(noteId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = sanitizeId(noteId)
        val docPath = "users/$uid/notes/$docId"
        return try {
            awaitWithOfflineGrace(userDoc(uid).collection("notes").document(docId).delete())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addPdfDocument(doc: PdfDocument): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = sanitizeId(doc.id.ifBlank { "pdf_${UUID.randomUUID().toString().replace("-", "").take(16)}" })
        val docPath = "users/$uid/pdfDocs/$docId"
        return try {
            require(doc.title.isNotBlank() && doc.uriString.isNotBlank()) { "Document metadata is required" }
            awaitWithOfflineGrace(
                userDoc(uid).collection("pdfDocs").document(docId).set(
                    mapOf(
                        "userId" to uid,
                        "title" to doc.title.trim().take(200),
                        "subject" to doc.subject.ifBlank { "Physics" }.take(60),
                        "chapterName" to doc.chapterName.take(160),
                        "uriString" to doc.uriString.take(2000),
                        "pageCount" to doc.pageCount.coerceIn(0L, 5000L),
                        "sizeBytes" to doc.sizeBytes.coerceIn(0L, 500_000_000L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePdfDocument(docId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanId = sanitizeId(docId)
        val docPath = "users/$uid/pdfDocs/$cleanId"
        return try {
            awaitWithOfflineGrace(userDoc(uid).collection("pdfDocs").document(cleanId).delete())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserData(uid: String): Result<Unit> {
        val docPath = "users/$uid"
        return try {
            val subcollections = listOf(
                "chapters", "questions", "questionStates", "testAttempts",
                "mistakes", "studySessions", "habits", "habitLogs",
                "pomodoroSessions", "formulas", "notes", "pdfDocs"
            )
            subcollections.forEach { sub ->
                val docs = userDoc(uid).collection(sub).get().await()
                if (!docs.isEmpty) {
                    val batch = db.batch()
                    docs.documents.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
            userDoc(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun sanitizeId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return cleaned.ifBlank { "doc_${System.currentTimeMillis()}" }.take(128)
    }
}
