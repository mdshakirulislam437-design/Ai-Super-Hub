package com.example.subtitle

import android.content.Context
import android.net.Uri
import com.example.network.ChatApiFactory
import com.example.network.ChatApiResponse
import com.example.network.SubtitleApiService
import com.example.network.SubtitleJobApiResponse
import com.example.network.SubtitleLanguagesApiResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File

class TranscriptionRepository(
    private val context: Context,
    private val subtitleApiProvider: () -> SubtitleApiService?
) {

    private val snapshotAdapter = ChatApiFactory.moshi.adapter(SubtitleUserStudioSnapshot::class.java)
    private val errorAdapter = ChatApiFactory.moshi.adapter(ChatApiResponse::class.java)

    private fun snapshotFile(userId: String): File {
        val safeUid = userId.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "guest" }
        val dir = File(context.filesDir, "subtitle_studio/meta").apply { mkdirs() }
        return File(dir, "subtitles_${safeUid}.json")
    }

    suspend fun loadSnapshot(userId: String): SubtitleUserStudioSnapshot = withContext(Dispatchers.IO) {
        if (userId.isBlank()) return@withContext SubtitleUserStudioSnapshot(userId = "")
        val f = snapshotFile(userId)
        if (!f.exists()) return@withContext SubtitleUserStudioSnapshot(userId = userId)
        runCatching {
            snapshotAdapter.fromJson(f.readText())?.takeIf { it.userId == userId }
        }.getOrNull() ?: SubtitleUserStudioSnapshot(userId = userId)
    }

    suspend fun saveSnapshot(snapshot: SubtitleUserStudioSnapshot) = withContext(Dispatchers.IO) {
        if (snapshot.userId.isBlank()) return@withContext
        val f = snapshotFile(snapshot.userId)
        runCatching {
            f.writeText(snapshotAdapter.toJson(snapshot))
        }
    }

    suspend fun fetchLanguagesAndCapabilities(): Result<SubtitleLanguagesApiResponse> =
        withContext(Dispatchers.IO) {
            val api = subtitleApiProvider()
                ?: return@withContext Result.failure(
                    IllegalStateException("Backend server URL is not configured in BuildConfig.")
                )
            runCatching {
                val res = api.getSupportedLanguages()
                if (!res.isSuccessful || res.body() == null) {
                    error(parseErrorMessage(res.errorBody()?.string(), res.code()))
                }
                res.body()!!
            }
        }

    suspend fun startTranscription(
        audioFile: File,
        displayName: String,
        mimeType: String,
        language: String,
        projectId: String?,
        requestWordTimestamps: Boolean
    ): Result<SubtitleJobApiResponse> = withContext(Dispatchers.IO) {
        val api = subtitleApiProvider()
            ?: return@withContext Result.failure(
                IllegalStateException("Backend server URL is not configured.")
            )
        runCatching {
            val mediaType = mimeType.toMediaTypeOrNull() ?: "audio/mp4".toMediaTypeOrNull()
            val fileBody = audioFile.asRequestBody(mediaType)
            val part = MultipartBody.Part.createFormData("file", displayName, fileBody)
            val langBody = language.toRequestBody("text/plain".toMediaTypeOrNull())
            val projBody = projectId?.takeIf { it.isNotBlank() }
                ?.toRequestBody("text/plain".toMediaTypeOrNull())
            val wordsBody = requestWordTimestamps.toString()
                .toRequestBody("text/plain".toMediaTypeOrNull())

            val res = api.transcribeMedia(
                file = part,
                language = langBody,
                projectId = projBody,
                wordTimestamps = wordsBody
            )
            if (!res.isSuccessful || res.body() == null) {
                error(parseErrorMessage(res.errorBody()?.string(), res.code()))
            }
            res.body()!!
        }
    }

    suspend fun getJobStatus(jobId: String): Result<SubtitleJobApiResponse> =
        withContext(Dispatchers.IO) {
            val api = subtitleApiProvider()
                ?: return@withContext Result.failure(IllegalStateException("Backend server not configured."))
            runCatching {
                val res = api.getJobStatus(jobId)
                if (!res.isSuccessful || res.body() == null) {
                    error(parseErrorMessage(res.errorBody()?.string(), res.code()))
                }
                res.body()!!
            }
        }

    suspend fun cancelJob(jobId: String): Result<SubtitleJobApiResponse> =
        withContext(Dispatchers.IO) {
            val api = subtitleApiProvider()
                ?: return@withContext Result.failure(IllegalStateException("Backend server not configured."))
            runCatching {
                val res = api.cancelJob(jobId)
                if (!res.isSuccessful || res.body() == null) {
                    error(parseErrorMessage(res.errorBody()?.string(), res.code()))
                }
                res.body()!!
            }
        }

    suspend fun readUtf8TextFromUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("Unable to open selected SRT file.")
        }
    }

    suspend fun writeUtf8TextToUri(uri: Uri, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(uri, "wt")?.use { stream ->
                stream.write(content.toByteArray(Charsets.UTF_8))
                stream.flush()
            } ?: error("Unable to write to the destination SRT file.")
        }
    }

    suspend fun writeCompanionSrtNextToVideo(videoPath: String, content: String): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val videoFile = File(videoPath)
                val base = videoFile.nameWithoutExtension.ifBlank { "subtitles" }
                val parent = videoFile.parentFile ?: File(context.filesDir, "video_studio/exports").apply { mkdirs() }
                val srtFile = File(parent, "${base}.srt")
                srtFile.writeText(content, Charsets.UTF_8)
                srtFile
            }
        }

    private fun parseErrorMessage(raw: String?, httpCode: Int): String {
        if (!raw.isNullOrBlank()) {
            val parsed = runCatching { errorAdapter.fromJson(raw) }.getOrNull()
            val msg = parsed?.error?.message
            if (!msg.isNullOrBlank()) {
                return msg
            }
        }
        return "Request failed (HTTP $httpCode)."
    }
}
