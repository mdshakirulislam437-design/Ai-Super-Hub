package com.example.audio

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Generates original CC0 1.0 PCM WAV audio assets locally for the built-in Music Library
 * and Sound Effects Library so every track is genuinely playable, inspectable for waveforms,
 * mixable into Media3 exports, and free of any copyrighted songs or false external claims.
 */
object ProceduralAudioSynthesizer {
    private const val SAMPLE_RATE = 44_100
    private const val CHANNELS = 1

    fun buildDefaultCatalogSpecs(): List<AudioLibraryItem> = listOf(
        // 16 Music Library Categories
        musicItem("lib_cinematic_horizon", "Horizon Prelude", "AI Super Hub Synth", MusicCategory.CINEMATIC, 10_000L, 84, "Epic"),
        musicItem("lib_lofi_rain", "Midnight Lo-Fi Keys", "AI Super Hub Synth", MusicCategory.LOFI, 10_000L, 76, "Chill"),
        musicItem("lib_emotional_dawn", "Quiet Morning Strings", "AI Super Hub Synth", MusicCategory.EMOTIONAL, 10_000L, 72, "Warm"),
        musicItem("lib_doc_atlas", "Atlas Pulse", "AI Super Hub Synth", MusicCategory.DOCUMENTARY, 10_000L, 96, "Focused"),
        musicItem("lib_sad_rain", "Rain On Glass", "AI Super Hub Synth", MusicCategory.SAD, 9_000L, 64, "Melancholic"),
        musicItem("lib_insp_rise", "Rising Light", "AI Super Hub Synth", MusicCategory.INSPIRATIONAL, 10_000L, 108, "Uplifting"),
        musicItem("lib_islamic_ney", "Serene Crescent Pad", "AI Super Hub Synth", MusicCategory.ISLAMIC_DEVOTIONAL, 10_000L, 70, "Peaceful"),
        musicItem("lib_corp_clarity", "Clean Presentation", "AI Super Hub Synth", MusicCategory.CORPORATE, 9_000L, 110, "Bright"),
        musicItem("lib_tech_neural", "Neural Lattice", "AI Super Hub Synth", MusicCategory.TECH_AI, 9_000L, 120, "Futuristic"),
        musicItem("lib_travel_road", "Coastal Horizon", "AI Super Hub Synth", MusicCategory.TRAVEL, 10_000L, 104, "Breezy"),
        musicItem("lib_vlog_bounce", "City Coffee Vlog", "AI Super Hub Synth", MusicCategory.VLOG, 9_000L, 112, "Friendly"),
        musicItem("lib_upbeat_spark", "Morning Spark", "AI Super Hub Synth", MusicCategory.UPBEAT, 9_000L, 124, "Energetic"),
        musicItem("lib_ambient_drift", "Deep Sky Drift", "AI Super Hub Synth", MusicCategory.AMBIENT, 12_000L, 60, "Atmospheric"),
        musicItem("lib_rock_drive", "Canyon Riff Synth", "AI Super Hub Synth", MusicCategory.ROCK, 8_000L, 128, "Driving"),
        musicItem("lib_hiphop_boom", "Subway 808 Beat", "AI Super Hub Synth", MusicCategory.HIP_HOP_BEAT, 9_000L, 92, "Groovy"),
        musicItem("lib_calm_piano", "Still Water Piano", "AI Super Hub Synth", MusicCategory.CALM_PIANO, 10_000L, 68, "Calm"),

        // 13 Sound Effect Categories
        sfxItem("sfx_whoosh_air", "Clean Air Whoosh", SfxCategory.WHOOSH, 1_100L),
        sfxItem("sfx_pop_bubble", "Crisp Pop", SfxCategory.POP, 450L),
        sfxItem("sfx_click_ui", "Soft Tactile Click", SfxCategory.CLICK, 350L),
        sfxItem("sfx_notif_chime", "Glass Notification Chime", SfxCategory.NOTIFICATION, 1_200L),
        sfxItem("sfx_trans_shimmer", "Scene Transition Rise", SfxCategory.TRANSITION, 1_500L),
        sfxItem("sfx_boom_cinema", "Deep Sub Impact Boom", SfxCategory.BOOM_IMPACT, 1_800L),
        sfxItem("sfx_nature_breeze", "Soft Meadow Wind", SfxCategory.NATURE, 3_200L),
        sfxItem("sfx_city_hum", "Distant Urban Ambience", SfxCategory.CITY, 3_000L),
        sfxItem("sfx_tech_blip", "Sci-Fi UI Telemetry", SfxCategory.TECH_UI, 900L),
        sfxItem("sfx_laugh_bright", "Cheerful Staccato Chime", SfxCategory.LAUGH, 1_300L),
        sfxItem("sfx_clap_accent", "Percussive Applause Snap", SfxCategory.CLAPPING, 1_600L),
        sfxItem("sfx_sad_chord", "Minor Somber Tone", SfxCategory.SAD_TONE, 2_000L),
        sfxItem("sfx_mystery_drone", "Suspense Mystery Swell", SfxCategory.MYSTERY_TONE, 2_400L)
    )

    private fun musicItem(
        id: String,
        title: String,
        artist: String,
        cat: MusicCategory,
        durMs: Long,
        bpm: Int,
        mood: String
    ) = AudioLibraryItem(
        itemId = id,
        title = title,
        artistOrCreator = artist,
        musicCategory = cat,
        durationMs = durMs,
        bpm = bpm,
        mood = mood,
        licenseType = AudioLicenseType.CC0_SYNTH_ORIGINAL,
        commercialUseAllowed = true,
        attributionRequired = false,
        attributionText = "App-synthesized CC0 1.0 original instrumental waveform.",
        isBuiltIn = true,
        isSfx = false,
        isDownloadable = true
    )

    private fun sfxItem(
        id: String,
        title: String,
        cat: SfxCategory,
        durMs: Long
    ) = AudioLibraryItem(
        itemId = id,
        title = title,
        artistOrCreator = "AI Super Hub SFX Engine",
        sfxCategory = cat,
        durationMs = durMs,
        bpm = 0,
        mood = "Effect",
        licenseType = AudioLicenseType.CC0_SYNTH_ORIGINAL,
        commercialUseAllowed = true,
        attributionRequired = false,
        attributionText = "App-synthesized CC0 1.0 procedural sound effect.",
        isBuiltIn = true,
        isSfx = true,
        isDownloadable = true
    )

    suspend fun ensureMaterialized(context: Context, item: AudioLibraryItem): File =
        withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, "audio_studio/catalog").apply { mkdirs() }
            val outFile = File(dir, "${item.itemId}.wav")
            if (outFile.exists() && outFile.length() > 100L) {
                return@withContext outFile
            }
            val totalSamples = ((item.durationMs.coerceAtLeast(300L) * SAMPLE_RATE) / 1000L).toInt()
            val pcm = ShortArray(totalSamples)
            if (item.isSfx) {
                synthesizeSfx(item.sfxCategory ?: SfxCategory.WHOOSH, pcm)
            } else {
                synthesizeMusic(item.musicCategory ?: MusicCategory.CINEMATIC, item.bpm, pcm)
            }
            writeWavFile(outFile, pcm)
            outFile
        }

    /**
     * Writes an explicit silence WAV file used as a timing lead-in gap in Media3 Composition
     * sequences when an audio clip starts later than 0 ms on the timeline.
     */
    suspend fun ensureSilenceWav(context: Context, durationMs: Long): File =
        withContext(Dispatchers.IO) {
            val safeMs = durationMs.coerceIn(50L, 120_000L)
            val dir = File(context.filesDir, "audio_studio/temp_silence").apply { mkdirs() }
            val file = File(dir, "silence_${safeMs}.wav")
            if (file.exists() && file.length() > 44L) return@withContext file
            val samples = ((safeMs * SAMPLE_RATE) / 1000L).toInt().coerceAtLeast(1)
            writeWavFile(file, ShortArray(samples))
            file
        }

    private fun synthesizeMusic(category: MusicCategory, bpm: Int, out: ShortArray) {
        val baseFreq = when (category) {
            MusicCategory.CINEMATIC -> 130.81
            MusicCategory.LOFI -> 174.61
            MusicCategory.EMOTIONAL -> 164.81
            MusicCategory.DOCUMENTARY -> 146.83
            MusicCategory.SAD -> 110.00
            MusicCategory.INSPIRATIONAL -> 196.00
            MusicCategory.ISLAMIC_DEVOTIONAL -> 146.83
            MusicCategory.CORPORATE -> 220.00
            MusicCategory.TECH_AI -> 164.81
            MusicCategory.TRAVEL -> 196.00
            MusicCategory.VLOG -> 246.94
            MusicCategory.UPBEAT -> 261.63
            MusicCategory.AMBIENT -> 130.81
            MusicCategory.ROCK -> 110.00
            MusicCategory.HIP_HOP_BEAT -> 98.00
            MusicCategory.CALM_PIANO -> 220.00
        }
        val chordIntervals = when (category) {
            MusicCategory.SAD, MusicCategory.EMOTIONAL, MusicCategory.AMBIENT -> doubleArrayOf(1.0, 1.189, 1.498, 1.782)
            MusicCategory.ISLAMIC_DEVOTIONAL -> doubleArrayOf(1.0, 1.059, 1.335, 1.498) // Hijaz-like modal intervals
            MusicCategory.TECH_AI, MusicCategory.ROCK, MusicCategory.HIP_HOP_BEAT -> doubleArrayOf(1.0, 1.335, 1.498, 2.0)
            else -> doubleArrayOf(1.0, 1.260, 1.498, 1.888)
        }
        val stepSamples = ((60.0 / bpm.coerceIn(55, 140)) * SAMPLE_RATE).toInt().coerceAtLeast(1)
        val fadeEdge = (SAMPLE_RATE * 0.25).toInt()
        for (i in out.indices) {
            val t = i.toDouble() / SAMPLE_RATE
            val stepIdx = (i / stepSamples) % chordIntervals.size
            val localInStep = (i % stepSamples).toDouble() / stepSamples
            val freq = baseFreq * chordIntervals[stepIdx]
            val pulseEnv = exp(-localInStep * 2.2) * 0.65 + 0.35
            val harmonic = sin(2.0 * PI * freq * t) * 0.45 +
                sin(2.0 * PI * freq * 2.0 * t) * 0.20 +
                sin(2.0 * PI * baseFreq * 0.5 * t) * 0.25
            val masterEnv = when {
                i < fadeEdge -> i.toDouble() / fadeEdge
                i > out.size - fadeEdge -> (out.size - i).toDouble() / fadeEdge
                else -> 1.0
            }.coerceIn(0.0, 1.0)
            val sample = (harmonic * pulseEnv * masterEnv * 0.52 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i] = sample.toShort()
        }
    }

    private fun synthesizeSfx(category: SfxCategory, out: ShortArray) {
        val len = out.size.coerceAtLeast(1)
        var rng = (category.ordinal + 17) * 2654435761L
        for (i in out.indices) {
            val progress = i.toDouble() / len
            val t = i.toDouble() / SAMPLE_RATE
            rng = rng * 6364136223846793005L + 1442695040888963407L
            val whiteNoise = (((rng ushr 33) and 0x7FFF).toDouble() / 16384.0) - 1.0
            val sampleFloat = when (category) {
                SfxCategory.WHOOSH -> {
                    val env = sin(PI * progress)
                    val tone = sin(2.0 * PI * (180.0 + 480.0 * progress) * t) * 0.3
                    (whiteNoise * 0.6 + tone) * env
                }
                SfxCategory.POP -> {
                    val env = exp(-progress * 9.0)
                    sin(2.0 * PI * (480.0 - 260.0 * progress) * t) * env
                }
                SfxCategory.CLICK -> {
                    val env = exp(-progress * 18.0)
                    (sin(2.0 * PI * 1450.0 * t) * 0.6 + whiteNoise * 0.4) * env
                }
                SfxCategory.NOTIFICATION -> {
                    val f = if (progress < 0.4) 659.25 else 987.77
                    val env = exp(-progress * 3.5)
                    sin(2.0 * PI * f * t) * env * 0.7
                }
                SfxCategory.TRANSITION -> {
                    val env = sin(PI * progress)
                    sin(2.0 * PI * (240.0 + 700.0 * progress) * t) * env * 0.65
                }
                SfxCategory.BOOM_IMPACT -> {
                    val env = exp(-progress * 4.5)
                    val sub = sin(2.0 * PI * (110.0 * (1.0 - 0.55 * progress)) * t)
                    (sub * 0.85 + whiteNoise * 0.15) * env
                }
                SfxCategory.NATURE, SfxCategory.CITY -> {
                    val env = sin(PI * progress).coerceAtLeast(0.1)
                    (whiteNoise * 0.25 + sin(2.0 * PI * 92.0 * t) * 0.18) * env
                }
                SfxCategory.TECH_UI -> {
                    val env = exp(-progress * 5.0)
                    sin(2.0 * PI * (880.0 + 340.0 * sin(24.0 * t)) * t) * env * 0.6
                }
                SfxCategory.LAUGH -> {
                    val pulse = sin(progress * PI * 5.0).let { if (it > 0) it else 0.0 }
                    sin(2.0 * PI * 520.0 * t) * pulse * 0.65
                }
                SfxCategory.CLAPPING -> {
                    val burst = sin(progress * PI * 8.0).let { if (it > 0) it else 0.0 }
                    whiteNoise * burst * sin(PI * progress) * 0.65
                }
                SfxCategory.SAD_TONE -> {
                    val env = exp(-progress * 2.0) * (1.0 - 0.3 * progress)
                    (sin(2.0 * PI * 220.0 * t) * 0.5 + sin(2.0 * PI * 261.63 * t) * 0.4) * env
                }
                SfxCategory.MYSTERY_TONE -> {
                    val env = sin(PI * progress)
                    (sin(2.0 * PI * 146.83 * t) * 0.45 + sin(2.0 * PI * 207.65 * t) * 0.35) * env
                }
            }
            out[i] = (sampleFloat.coerceIn(-1.0, 1.0) * 0.8 * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun writeWavFile(outFile: File, pcm: ShortArray) {
        val dataByteLen = pcm.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataByteLen)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1) // PCM
            putShort(CHANNELS.toShort())
            putInt(SAMPLE_RATE)
            putInt(SAMPLE_RATE * CHANNELS * 2)
            putShort((CHANNELS * 2).toShort())
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataByteLen)
        }
        FileOutputStream(outFile).use { fos ->
            fos.write(header.array())
            val buf = ByteBuffer.allocate(8192).order(ByteOrder.LITTLE_ENDIAN)
            for (s in pcm) {
                if (buf.remaining() < 2) {
                    fos.write(buf.array(), 0, buf.position())
                    buf.clear()
                }
                buf.putShort(s)
            }
            if (buf.position() > 0) {
                fos.write(buf.array(), 0, buf.position())
            }
        }
    }
}
