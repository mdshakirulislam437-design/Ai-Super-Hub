package com.example.subtitle

import android.content.Context
import android.net.Uri
import com.example.network.SubtitleTranscriptionJobDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

sealed interface AutoCaptionProgress {
    data object Idle : AutoCaptionProgress
    data object ExtractingAudio : AutoCaptionProgress
    data class UploadingMedia(val fileName: String, val sizeBytes: Long) : AutoCaptionProgress
    data class Processing(val jobId: String, val status: String) : AutoCaptionProgress
    data class Completed(
        val job: SubtitleTranscriptionJobDto,
        val segments: List<SubtitleSegment>
    ) : AutoCaptionProgress

    data class Failed(val message: String) : AutoCaptionProgress
    data object Cancelled : AutoCaptionProgress
}

class SubtitleGenerationManager(
    private val context: Context,
    private val repository: TranscriptionRepository
) {
    private val _progress = MutableStateFlow<AutoCaptionProgress>(AutoCaptionProgress.Idle)
    val progress: StateFlow<AutoCaptionProgress> = _progress.asStateFlow()

    @Volatile
    private var activeJobId: String? = null

    suspend fun generateAutoCaptions(
        sourceUri: Uri,
        projectId: String,
        trackId: String,
        languageCode: String,
        maxUploadBytes: Long,
        requestWordTimestamps: Boolean,
        styleConfig: SubtitleStyleConfig
    ): Result<List<SubtitleSegment>> {
        _progress.value = AutoCaptionProgress.ExtractingAudio
        val extractedResult = SubtitleAudioExtractor.prepareAudioForTranscription(
            context = context,
            sourceUri = sourceUri,
            maxUploadBytes = maxUploadBytes
        )
        val extracted = extractedResult.getOrElse { err ->
            val msg = err.message ?: "Unable to extract audio from media."
            _progress.value = AutoCaptionProgress.Failed(msg)
            return Result.failure(err)
        }

        return try {
            _progress.value = AutoCaptionProgress.UploadingMedia(extracted.displayName, extracted.sizeBytes)
            val startRes = repository.startTranscription(
                audioFile = extracted.file,
                displayName = extracted.displayName,
                mimeType = extracted.mimeType,
                language = languageCode,
                projectId = projectId,
                requestWordTimestamps = requestWordTimestamps
            )
            val initialJob = startRes.getOrElse { err ->
                val msg = err.message ?: "Transcription upload failed."
                _progress.value = AutoCaptionProgress.Failed(msg)
                return Result.failure(err)
            }.job

            activeJobId = initialJob.jobId
            _progress.value = AutoCaptionProgress.Processing(initialJob.jobId, initialJob.status)

            var latestJob = initialJob
            var attempts = 0
            while (latestJob.status == "queued" || latestJob.status == "processing") {
                if (attempts++ >= 90) {
                    val timeoutMsg = "Transcription timed out waiting for speech-to-text completion."
                    _progress.value = AutoCaptionProgress.Failed(timeoutMsg)
                    return Result.failure(IllegalStateException(timeoutMsg))
                }
                delay(950L)
                val poll = repository.getJobStatus(latestJob.jobId)
                latestJob = poll.getOrElse { err ->
                    val msg = err.message ?: "Failed to check transcription progress."
                    _progress.value = AutoCaptionProgress.Failed(msg)
                    return Result.failure(err)
                }.job
                _progress.value = AutoCaptionProgress.Processing(latestJob.jobId, latestJob.status)
            }

            when (latestJob.status) {
                "cancelled" -> {
                    _progress.value = AutoCaptionProgress.Cancelled
                    Result.failure(CancellationException("Transcription cancelled."))
                }
                "failed" -> {
                    val msg = latestJob.errorMessage ?: "Speech-to-text transcription failed."
                    _progress.value = AutoCaptionProgress.Failed(msg)
                    Result.failure(IllegalStateException(msg))
                }
                "completed" -> {
                    val segments = convertJobSegments(
                        job = latestJob,
                        projectId = projectId,
                        trackId = trackId,
                        styleConfig = styleConfig
                    )
                    _progress.value = AutoCaptionProgress.Completed(latestJob, segments)
                    Result.success(segments)
                }
                else -> {
                    val msg = "Unexpected transcription status: ${latestJob.status}"
                    _progress.value = AutoCaptionProgress.Failed(msg)
                    Result.failure(IllegalStateException(msg))
                }
            }
        } catch (ce: CancellationException) {
            val id = activeJobId
            if (!id.isNullOrBlank()) {
                runCatching { repository.cancelJob(id) }
            }
            _progress.value = AutoCaptionProgress.Cancelled
            throw ce
        } finally {
            activeJobId = null
            runCatching { extracted.file.delete() }
        }
    }

    suspend fun cancelActiveJob() {
        val id = activeJobId
        if (!id.isNullOrBlank()) {
            runCatching { repository.cancelJob(id) }
        }
        activeJobId = null
        _progress.value = AutoCaptionProgress.Cancelled
    }

    fun resetProgress() {
        _progress.value = AutoCaptionProgress.Idle
    }

    companion object {
        fun convertJobSegments(
            job: SubtitleTranscriptionJobDto,
            projectId: String,
            trackId: String,
            styleConfig: SubtitleStyleConfig
        ): List<SubtitleSegment> {
            val lang = job.detectedLanguage ?: job.requestedLanguage.takeIf { it != "auto" } ?: "en"
            return job.segments.mapNotNull { dto ->
                val text = dto.text.trim()
                if (text.isEmpty()) return@mapNotNull null
                val start = dto.startTimeMs.coerceAtLeast(0L)
                val end = dto.endTimeMs.coerceAtLeast(start + SubtitleStudioHelpers.MIN_SEGMENT_DURATION_MS)
                val words = dto.wordTimings
                    ?.takeIf { it.isNotEmpty() }
                    ?.map { w ->
                        SubtitleWordTiming(
                            word = w.word,
                            startTimeMs = w.startTimeMs.coerceAtLeast(0L),
                            endTimeMs = w.endTimeMs.coerceAtLeast(w.startTimeMs + 20L),
                            confidence = w.confidence
                        )
                    }
                SubtitleSegment(
                    segmentId = dto.segmentId.ifBlank {
                        "sub_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                    },
                    projectId = projectId,
                    subtitleTrackId = trackId,
                    startTime = start,
                    endTime = end,
                    duration = end - start,
                    text = text,
                    language = dto.language.ifBlank { lang },
                    styleId = styleConfig.styleId,
                    position = styleConfig.position,
                    positionX = styleConfig.customPositionX,
                    positionY = styleConfig.customPositionY,
                    alignment = styleConfig.alignment,
                    sourceType = SubtitleSourceType.AUTO_SPEECH_TO_TEXT,
                    confidence = dto.confidence,
                    wordTimings = words,
                    metadata = mapOf("sttJobId" to job.jobId, "provider" to job.provider)
                )
            }.sortedBy { it.startTime }
        }
    }
}
