package com.example.study

import com.example.network.ChatApiFactory
import com.squareup.moshi.JsonClass
import java.io.File

@JsonClass(generateAdapter = true)
data class StudyStorePayload(
    val materials: List<StudyMaterialItem> = emptyList(),
    val decks: List<StudyFlashcardDeckItem> = emptyList(),
    val quizAttempts: List<StudyQuizAttemptItem> = emptyList(),
    val plans: List<StudyPlanItem> = emptyList(),
    val practiceMistakes: List<StudyPracticeMistakeItem> = emptyList()
)

class StudyRepository(
    private val baseDirProvider: () -> File
) {
    private val lock = Any()
    private val adapter = ChatApiFactory.moshi.adapter(StudyStorePayload::class.java)

    private fun sanitizedUid(userId: String): String =
        userId.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "anon" }

    private fun storeFile(userId: String): File {
        val dir = baseDirProvider().apply { mkdirs() }
        return File(dir, "study_studio_store_${sanitizedUid(userId)}.json")
    }

    private fun readLocked(userId: String): StudyStorePayload {
        if (userId.isBlank()) return StudyStorePayload()
        val f = storeFile(userId)
        if (!f.exists()) return StudyStorePayload()
        return runCatching { adapter.fromJson(f.readText()) }.getOrNull() ?: StudyStorePayload()
    }

    private fun writeLocked(userId: String, payload: StudyStorePayload) {
        if (userId.isBlank()) throw IllegalStateException("Authentication required to save study materials.")
        val f = storeFile(userId)
        f.writeText(adapter.toJson(payload))
    }

    fun loadAll(userId: String): StudyStorePayload {
        if (userId.isBlank()) return StudyStorePayload()
        synchronized(lock) {
            val raw = readLocked(userId)
            return StudyStorePayload(
                materials = raw.materials.filter { it.userId == userId }.sortedByDescending { it.updatedAtMillis },
                decks = raw.decks.filter { it.userId == userId }.sortedByDescending { it.updatedAtMillis },
                quizAttempts = raw.quizAttempts.filter { it.userId == userId }.sortedByDescending { it.createdAtMillis },
                plans = raw.plans.filter { it.userId == userId }.sortedByDescending { it.updatedAtMillis },
                practiceMistakes = raw.practiceMistakes.filter { it.userId == userId }.sortedByDescending { it.createdAtMillis }
            )
        }
    }

    fun saveMaterial(userId: String, item: StudyMaterialItem): Result<StudyMaterialItem> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        if (item.userId.isNotBlank() && item.userId != userId) {
            return Result.failure(SecurityException("Access denied: study material belongs to another user."))
        }
        val clean = item.copy(
            userId = userId,
            title = item.title.trim().ifBlank { "Untitled Study Note" }.take(200),
            updatedAtMillis = System.currentTimeMillis()
        )
        return runCatching {
            synchronized(lock) {
                val payload = readLocked(userId)
                val next = payload.materials.filterNot { it.id == clean.id }.toMutableList()
                next.add(0, clean)
                writeLocked(userId, payload.copy(materials = next.take(200)))
            }
            clean
        }
    }

    fun toggleMaterialBookmark(userId: String, materialId: String): Result<StudyMaterialItem> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        return runCatching {
            synchronized(lock) {
                val payload = readLocked(userId)
                val existing = payload.materials.firstOrNull { it.id == materialId }
                    ?: throw NoSuchElementException("Study material not found.")
                if (existing.userId != userId) {
                    throw SecurityException("Access denied: study material belongs to another user.")
                }
                val updated = existing.copy(
                    isBookmarked = !existing.isBookmarked,
                    updatedAtMillis = System.currentTimeMillis()
                )
                writeLocked(userId, payload.copy(materials = payload.materials.map { if (it.id == materialId) updated else it }))
                updated
            }
        }
    }

    fun deleteMaterial(userId: String, materialId: String): Result<Unit> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        return runCatching {
            synchronized(lock) {
                val payload = readLocked(userId)
                val existing = payload.materials.firstOrNull { it.id == materialId }
                    ?: throw NoSuchElementException("Study material not found.")
                if (existing.userId != userId) {
                    throw SecurityException("Access denied: study material belongs to another user.")
                }
                writeLocked(userId, payload.copy(materials = payload.materials.filterNot { it.id == materialId }))
            }
        }
    }

    fun saveDeck(userId: String, deck: StudyFlashcardDeckItem): Result<StudyFlashcardDeckItem> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        if (deck.userId.isNotBlank() && deck.userId != userId) {
            return Result.failure(SecurityException("Access denied: flashcard deck belongs to another user."))
        }
        val clean = deck.copy(
            userId = userId,
            title = deck.title.trim().ifBlank { "Flashcard Deck" }.take(200),
            updatedAtMillis = System.currentTimeMillis()
        )
        return runCatching {
            synchronized(lock) {
                val payload = readLocked(userId)
                val next = payload.decks.filterNot { it.id == clean.id }.toMutableList()
                next.add(0, clean)
                writeLocked(userId, payload.copy(decks = next.take(100)))
            }
            clean
        }
    }

    fun deleteDeck(userId: String, deckId: String): Result<Unit> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        return runCatching {
            synchronized(lock) {
                val payload = readLocked(userId)
                val existing = payload.decks.firstOrNull { it.id == deckId }
                    ?: throw NoSuchElementException("Flashcard deck not found.")
                if (existing.userId != userId) {
                    throw SecurityException("Access denied: flashcard deck belongs to another user.")
                }
                writeLocked(userId, payload.copy(decks = payload.decks.filterNot { it.id == deckId }))
            }
        }
    }

    fun saveQuizAttempt(userId: String, attempt: StudyQuizAttemptItem): Result<StudyQuizAttemptItem> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        if (attempt.userId.isNotBlank() && attempt.userId != userId) {
            return Result.failure(SecurityException("Access denied: quiz attempt belongs to another user."))
        }
        val clean = attempt.copy(userId = userId)
        return runCatching {
            synchronized(lock) {
                val payload = readLocked(userId)
                val next = payload.quizAttempts.filterNot { it.id == clean.id }.toMutableList()
                next.add(0, clean)
                writeLocked(userId, payload.copy(quizAttempts = next.take(100)))
            }
            clean
        }
    }

    fun deleteQuizAttempt(userId: String, attemptId: String): Result<Unit> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        return runCatching {
            synchronized(lock) {
                val payload = readLocked(userId)
                val existing = payload.quizAttempts.firstOrNull { it.id == attemptId }
                    ?: throw NoSuchElementException("Quiz attempt not found.")
                if (existing.userId != userId) {
                    throw SecurityException("Access denied: quiz attempt belongs to another user.")
                }
                writeLocked(userId, payload.copy(quizAttempts = payload.quizAttempts.filterNot { it.id == attemptId }))
            }
        }
    }

    fun savePlan(userId: String, plan: StudyPlanItem): Result<StudyPlanItem> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        if (plan.userId.isNotBlank() && plan.userId != userId) {
            return Result.failure(SecurityException("Access denied: study plan belongs to another user."))
        }
        val clean = plan.copy(
            userId = userId,
            goalTitle = plan.goalTitle.trim().ifBlank { "Study Goal" }.take(200),
            updatedAtMillis = System.currentTimeMillis()
        )
        return runCatching {
            synchronized(lock) {
                val payload = readLocked(userId)
                val next = payload.plans.filterNot { it.id == clean.id }.toMutableList()
                next.add(0, clean)
                writeLocked(userId, payload.copy(plans = next.take(100)))
            }
            clean
        }
    }

    fun deletePlan(userId: String, planId: String): Result<Unit> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        return runCatching {
            synchronized(lock) {
                val payload = readLocked(userId)
                val existing = payload.plans.firstOrNull { it.id == planId }
                    ?: throw NoSuchElementException("Study plan not found.")
                if (existing.userId != userId) {
                    throw SecurityException("Access denied: study plan belongs to another user.")
                }
                writeLocked(userId, payload.copy(plans = payload.plans.filterNot { it.id == planId }))
            }
        }
    }

    fun savePracticeMistake(userId: String, mistake: StudyPracticeMistakeItem): Result<StudyPracticeMistakeItem> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        if (mistake.userId.isNotBlank() && mistake.userId != userId) {
            return Result.failure(SecurityException("Access denied."))
        }
        val clean = mistake.copy(userId = userId)
        return runCatching {
            synchronized(lock) {
                val payload = readLocked(userId)
                val next = payload.practiceMistakes.filterNot { it.id == clean.id }.toMutableList()
                next.add(0, clean)
                writeLocked(userId, payload.copy(practiceMistakes = next.take(80)))
            }
            clean
        }
    }

    fun removePracticeMistake(userId: String, mistakeId: String): Result<Unit> {
        if (userId.isBlank()) return Result.failure(IllegalStateException("Authentication required."))
        return runCatching {
            synchronized(lock) {
                val payload = readLocked(userId)
                writeLocked(
                    userId,
                    payload.copy(practiceMistakes = payload.practiceMistakes.filterNot { it.id == mistakeId })
                )
            }
        }
    }
}
