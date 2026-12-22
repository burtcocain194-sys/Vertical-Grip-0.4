package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.model.AmbienceType
import com.example.model.AppSettings
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

enum class MusicMode {
    MENU_RELAXED,
    CLIMB_ADAPTIVE,
    LOWERING_RELEASE,
    SUMMIT_CELEBRATE
}

private enum class SfxKind {
    HOLD_HAND,
    HOLD_FOOT,
    CHALK,
    QUICKDRAW_CLIP,
    ANCHOR_CLIP,
    SLIP,
    FALL_CATCH,
    ROPE_LOWER_TICK,
    HEARTBEAT,
    UI_TAP,
    SUMMIT_CHIME
}

private data class ActiveSfx(
    val kind: SfxKind,
    var age: Float = 0f,
    val maxAge: Float,
    val pitchMul: Float = 1f,
    val gain: Float = 1f,
    var lp: Float = 0f
)

/**
 * Self-contained real-time stereo audio engine for Vertical Grip.
 * Runs a single seamless AudioTrack stream on a background thread so background music
 * morphs continuously and smoothly (BPM, bass weight, filter openness, drums) with the
 * climber's live heart rate — zero clicks, zero loops reloading, zero missing assets.
 */
class VerticalGripAudioEngine {

    @Volatile private var running = false
    private var thread: Thread? = null

    @Volatile private var musicVolume = 0.62f
    @Volatile private var musicMuted = false
    @Volatile private var sfxVolume = 0.78f
    @Volatile private var sfxMuted = false

    @Volatile private var mode = MusicMode.MENU_RELAXED
    @Volatile private var targetHeartRateBpm = 76f
    @Volatile private var ambienceType = AmbienceType.FOREST_WIND

    private val sfxQueue = ConcurrentLinkedQueue<ActiveSfx>()

    fun applySettings(settings: AppSettings) {
        musicVolume = settings.musicVolume.coerceIn(0f, 1f)
        musicMuted = settings.musicMuted
        sfxVolume = settings.sfxVolume.coerceIn(0f, 1f)
        sfxMuted = settings.sfxMuted
    }

    fun setMusicState(newMode: MusicMode, heartRateBpm: Float) {
        mode = newMode
        targetHeartRateBpm = heartRateBpm.coerceIn(55f, 205f)
    }

    fun setAmbience(type: AmbienceType) {
        ambienceType = type
    }

    fun playHoldContact(isHand: Boolean, wetness: Float = 0f) {
        val pitch = (0.88f + Random.nextFloat() * 0.24f) * (if (wetness > 0.35f) 1.12f else 1f)
        enqueue(if (isHand) SfxKind.HOLD_HAND else SfxKind.HOLD_FOOT, 0.14f, pitch, 0.58f)
    }

    fun playChalkPuff() = enqueue(SfxKind.CHALK, 0.28f, 0.95f + Random.nextFloat() * 0.15f, 0.42f)
    fun playQuickdrawClip() = enqueue(SfxKind.QUICKDRAW_CLIP, 0.24f, 1.0f + Random.nextFloat() * 0.06f, 0.85f)
    fun playAnchorClip() = enqueue(SfxKind.ANCHOR_CLIP, 0.55f, 0.96f, 0.95f)
    fun playSlip() = enqueue(SfxKind.SLIP, 0.32f, 0.95f + Random.nextFloat() * 0.1f, 0.72f)
    fun playFallCatch() = enqueue(SfxKind.FALL_CATCH, 0.52f, 1.0f, 0.92f)
    fun playRopeLowerTick() = enqueue(SfxKind.ROPE_LOWER_TICK, 0.18f, 0.9f + Random.nextFloat() * 0.22f, 0.32f)
    fun playHeartbeat() = enqueue(SfxKind.HEARTBEAT, 0.34f, 1.0f, 0.48f)
    fun playUiTap() = enqueue(SfxKind.UI_TAP, 0.08f, 1.0f, 0.30f)
    fun playSummitChime() = enqueue(SfxKind.SUMMIT_CHIME, 1.6f, 1.0f, 0.68f)

    private fun enqueue(kind: SfxKind, maxAge: Float, pitchMul: Float, gain: Float) {
        if (sfxMuted || sfxVolume <= 0.005f) return
        if (sfxQueue.size > 14) sfxQueue.poll()
        sfxQueue.offer(ActiveSfx(kind = kind, maxAge = maxAge, pitchMul = pitchMul, gain = gain))
    }

    fun start() {
        if (running) return
        running = true
        thread = Thread(::audioLoop, "VerticalGripAudio").apply {
            isDaemon = true
            priority = Thread.MAX_PRIORITY - 1
            start()
        }
    }

    fun stop() {
        running = false
        thread?.interrupt()
        thread = null
        sfxQueue.clear()
    }

    private fun audioLoop() {
        val sampleRate = 22050 // lightweight, silky warm tone, ultra-low CPU on every phone
        val bufFrames = 1024
        val minBufBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(bufFrames * 4)

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(minBufBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Throwable) {
            return
        }

        val pcm = ShortArray(bufFrames * 2)
        val activeSfxList = ArrayList<ActiveSfx>(16)

        // Continuous synthesis state (zero phase jumps!)
        var smoothIntensity = 0f
        var smoothMusicGain = 0f
        var smoothSfxGain = 0f
        var beatPhase = 0.0
        var lastStepIdx = -1
        var timeSec = 0.0

        // Chord progression: warm D-minor / F / C / G (relaxed outdoor alpine mood)
        val chordRoots = doubleArrayOf(73.42, 87.31, 65.41, 98.00) // D2, F2, C2, G2
        val arpRatios = doubleArrayOf(2.0, 2.378, 3.0, 4.0, 3.0, 2.378, 4.49, 3.0)
        var chordIndex = 0
        var chordTime = 0.0

        // Oscillators & envelopes
        var padPhaseA = 0.0
        var padPhaseB = 0.0
        var padPhaseC = 0.0
        var bassPhase = 0.0
        var arpPhase = 0.0
        var arpEnv = 0f
        var arpFreq = 293.66
        var kickEnv = 0f
        var kickPhase = 0.0
        var hatEnv = 0f
        var tomEnv = 0f
        var tomPhase = 0.0
        var bassEnv = 0f

        // Smooth filters & ambience state
        var padLpL = 0f
        var padLpR = 0f
        var ambLp = 0f
        var ambLp2 = 0f
        var wavePhase = 0.0
        var rainDropEnv = 0f

        val rng = Random(42)

        try {
            track.play()
            val dt = 1f / sampleRate

            while (running) {
                while (true) {
                    val s = sfxQueue.poll() ?: break
                    activeSfxList.add(s)
                }

                val targetInt = when (mode) {
                    MusicMode.MENU_RELAXED -> 0f
                    MusicMode.LOWERING_RELEASE -> 0.14f
                    MusicMode.SUMMIT_CELEBRATE -> 0.30f
                    MusicMode.CLIMB_ADAPTIVE -> ((targetHeartRateBpm - 82f) / 86f).coerceIn(0f, 1f)
                }
                val tgtMusicGain = if (musicMuted) 0f else musicVolume * 0.62f
                val tgtSfxGain = if (sfxMuted) 0f else sfxVolume * 0.72f
                val amb = ambienceType
                val isSummit = mode == MusicMode.SUMMIT_CELEBRATE

                var outIdx = 0
                for (i in 0 until bufFrames) {
                    // Ultra-smooth glides so heart-rate changes NEVER stutter or jump!
                    smoothIntensity += (targetInt - smoothIntensity) * 0.00028f
                    smoothMusicGain += (tgtMusicGain - smoothMusicGain) * 0.0012f
                    smoothSfxGain += (tgtSfxGain - smoothSfxGain) * 0.0018f

                    val inten = smoothIntensity
                    val bpm = 78f + inten * 58f // 78 BPM calm -> 136 BPM intense climb
                    val beatsPerSec = bpm / 60.0
                    beatPhase += beatsPerSec * dt
                    timeSec += dt

                    // 16th-note sequencer step counter
                    val stepIdx = (beatPhase * 4.0).toInt()
                    if (stepIdx != lastStepIdx) {
                        lastStepIdx = stepIdx
                        val stepInBar = stepIdx % 16
                        if (stepInBar == 0) {
                            chordIndex = (chordIndex + 1) % chordRoots.size
                        }
                        val root = chordRoots[chordIndex] * if (isSummit) 1.1224 else 1.0 // brighter lift on summit!

                        // Gentle plucked arpeggio (always active softly, crisper at higher intensity)
                        if (stepInBar % 2 == 0 || inten > 0.55f) {
                            val ratio = arpRatios[(stepInBar / 2 + chordIndex) % arpRatios.size]
                            arpFreq = root * ratio * 1.0
                            arpEnv = (0.35f + inten * 0.45f)
                        }

                        // Bass pulse grows heavier & faster as HR climbs
                        if (stepInBar == 0 || (inten > 0.28f && stepInBar == 8) || (inten > 0.62f && (stepInBar == 6 || stepInBar == 14))) {
                            bassEnv = 0.55f + inten * 0.45f
                        }

                        // Drums fade in seamlessly above ~0.18 intensity (HR ~98+ BPM)
                        if (inten > 0.18f && (stepInBar == 0 || stepInBar == 8 || (inten > 0.52f && stepInBar == 4) || (inten > 0.72f && stepInBar == 12))) {
                            kickEnv = ((inten - 0.15f) * 1.18f).coerceIn(0f, 1f)
                            kickPhase = 0.0
                        }
                        if (inten > 0.34f && (stepInBar % 2 == 1)) {
                            hatEnv = ((inten - 0.30f) * 0.85f).coerceIn(0f, 0.75f)
                        }
                        if (inten > 0.50f && (stepInBar == 6 || stepInBar == 14)) {
                            tomEnv = ((inten - 0.46f) * 0.95f).coerceIn(0f, 0.8f)
                            tomPhase = 0.0
                        }
                    }

                    // --- MUSIC SYNTH ---
                    val rootHz = chordRoots[chordIndex] * if (isSummit) 1.1224 else 1.0
                    val thirdHz = rootHz * if (chordIndex == 0 && !isSummit) 1.1892 else 1.2599
                    val fifthHz = rootHz * 1.4983
                    padPhaseA += 2.0 * PI * (rootHz * 2.0) * dt
                    padPhaseB += 2.0 * PI * (thirdHz * 2.0) * dt
                    padPhaseC += 2.0 * PI * (fifthHz * 2.0) * dt
                    if (padPhaseA > 200.0) padPhaseA -= 200.0 * PI / (2.0 * PI) * 2.0 * PI // safe keep small via mod
                    chordTime += dt

                    val rawPadL = (sin(padPhaseA) * 0.45 + sin(padPhaseB) * 0.32 + sin(padPhaseC) * 0.25).toFloat()
                    val rawPadR = (sin(padPhaseA + 0.4) * 0.42 + sin(padPhaseB - 0.3) * 0.34 + sin(padPhaseC + 0.2) * 0.28).toFloat()
                    val padCut = 0.045f + inten * 0.14f
                    padLpL += (rawPadL - padLpL) * padCut
                    padLpR += (rawPadR - padLpR) * padCut

                    // Warm bass (deepens noticeably with rising heart rate!)
                    bassPhase += 2.0 * PI * rootHz * dt
                    val bassRaw = sin(bassPhase) + 0.32 * inten * sin(bassPhase * 2.0)
                    bassEnv *= 0.99935f
                    val bassSig = (bassRaw * (0.28f + inten * 0.46f) * (0.35f + bassEnv * 0.65f)).toFloat()

                    // Soft plucked arpeggio
                    arpPhase += 2.0 * PI * arpFreq * dt
                    arpEnv *= 0.9986f
                    val arpSig = (sin(arpPhase) + 0.22 * sin(arpPhase * 2.0)).toFloat() * arpEnv * 0.22f

                    // Dynamic drum layers
                    var kickSig = 0f
                    if (kickEnv > 0.002f) {
                        val kFreq = 46.0 + 115.0 * kickEnv * kickEnv
                        kickPhase += 2.0 * PI * kFreq * dt
                        kickSig = (sin(kickPhase) * kickEnv * 0.68f).toFloat()
                        kickEnv *= 0.9965f
                    }
                    var tomSig = 0f
                    if (tomEnv > 0.002f) {
                        val tFreq = 108.0 + 56.0 * tomEnv
                        tomPhase += 2.0 * PI * tFreq * dt
                        tomSig = (sin(tomPhase) * tomEnv * 0.36f).toFloat()
                        tomEnv *= 0.9972f
                    }
                    var hatSig = 0f
                    if (hatEnv > 0.002f) {
                        hatSig = (rng.nextFloat() * 2f - 1f) * hatEnv * 0.14f
                        hatEnv *= 0.9915f
                    }

                    val musL = (padLpL * 0.34f + bassSig + arpSig * 0.85f + kickSig + tomSig * 0.7f + hatSig * 0.8f) * smoothMusicGain
                    val musR = (padLpR * 0.34f + bassSig + arpSig * 1.10f + kickSig + tomSig * 1.1f + hatSig * 1.1f) * smoothMusicGain

                    // --- AMBIENCE ---
                    val white = rng.nextFloat() * 2f - 1f
                    ambLp += (white - ambLp) * when (amb) {
                        AmbienceType.COASTAL_WAVES, AmbienceType.MONSOON_COAST -> 0.032f
                        AmbienceType.WATERFALL_ALPINE -> 0.075f
                        AmbienceType.DESERT_WIND, AmbienceType.ALPINE_WIND -> 0.022f
                        else -> 0.026f
                    }
                    ambLp2 += (ambLp - ambLp2) * 0.04f
                    wavePhase += dt * when (amb) {
                        AmbienceType.COASTAL_WAVES, AmbienceType.MONSOON_COAST -> 0.78
                        else -> 0.34
                    }
                    val swell = (0.55f + 0.45f * sin(wavePhase).toFloat())
                    var ambSig = ambLp2 * swell * when (amb) {
                        AmbienceType.WATERFALL_ALPINE -> 0.18f
                        AmbienceType.COASTAL_WAVES -> 0.16f
                        AmbienceType.MONSOON_COAST -> 0.22f
                        AmbienceType.ALPINE_WIND, AmbienceType.DESERT_WIND -> 0.12f
                        else -> 0.08f
                    }
                    if (amb == AmbienceType.MONSOON_COAST) {
                        if (rng.nextFloat() < 0.004f) rainDropEnv = 0.20f + rng.nextFloat() * 0.25f
                        ambSig += white * rainDropEnv * 0.15f
                        rainDropEnv *= 0.992f
                    }

                    // --- ONE-SHOT SFX ---
                    var sfxSum = 0f
                    var sIdx = activeSfxList.size - 1
                    while (sIdx >= 0) {
                        val sfx = activeSfxList[sIdx]
                        sfx.age += dt
                        if (sfx.age >= sfx.maxAge) {
                            activeSfxList.removeAt(sIdx)
                        } else {
                            val t = sfx.age
                            val u = t / sfx.maxAge
                            val v = when (sfx.kind) {
                                SfxKind.HOLD_HAND -> {
                                    sfx.lp += (white - sfx.lp) * 0.22f
                                    (sfx.lp * exp(-t * 28f) + sin(2.0 * PI * 140.0 * sfx.pitchMul * t).toFloat() * exp(-t * 42f) * 0.32f) * 0.65f
                                }
                                SfxKind.HOLD_FOOT -> {
                                    sfx.lp += (white - sfx.lp) * 0.14f
                                    (sfx.lp * exp(-t * 24f) + sin(2.0 * PI * 98.0 * sfx.pitchMul * t).toFloat() * exp(-t * 36f) * 0.45f) * 0.72f
                                }
                                SfxKind.CHALK -> {
                                    sfx.lp += (white - sfx.lp) * 0.32f
                                    (white - sfx.lp * 0.6f) * sin(u * PI).toFloat() * 0.32f
                                }
                                SfxKind.QUICKDRAW_CLIP -> {
                                    // Crisp dual metallic spring-gate snap!
                                    val c1 = (sin(2.0 * PI * 2480.0 * sfx.pitchMul * t) + 0.5 * sin(2.0 * PI * 3720.0 * t)).toFloat() * exp(-t * 48f)
                                    val t2 = (t - 0.048f).coerceAtLeast(0f)
                                    val c2 = if (t > 0.048f) (sin(2.0 * PI * 3150.0 * sfx.pitchMul * t2) + 0.4 * sin(2.0 * PI * 4820.0 * t2)).toFloat() * exp(-t2 * 36f) else 0f
                                    (c1 * 0.55f + c2 * 0.70f)
                                }
                                SfxKind.ANCHOR_CLIP -> {
                                    // Heavier stainless pigtail clink + braided rope zip
                                    val metal = (sin(2.0 * PI * 1940.0 * t) + 0.6 * sin(2.0 * PI * 2980.0 * t)).toFloat() * exp(-t * 16f)
                                    val t2 = (t - 0.09f).coerceAtLeast(0f)
                                    val zip = if (t > 0.09f) {
                                        sfx.lp += (white - sfx.lp) * 0.28f
                                        (white - sfx.lp * 0.4f) * exp(-t2 * 7.5f) * 0.38f
                                    } else 0f
                                    metal * 0.68f + zip
                                }
                                SfxKind.SLIP -> {
                                    sfx.lp += (white - sfx.lp) * 0.36f
                                    (white - sfx.lp * 0.5f) * (1f - u) * exp(-t * 6.5f) * 0.55f
                                }
                                SfxKind.FALL_CATCH -> {
                                    val rush = white * exp(-t * 8f) * 0.28f
                                    val thump = sin(2.0 * PI * (82.0 - 38.0 * u) * t).toFloat() * exp(-t * 9.5f) * 0.85f
                                    rush + thump
                                }
                                SfxKind.ROPE_LOWER_TICK -> {
                                    sfx.lp += (white - sfx.lp) * 0.26f
                                    (white - sfx.lp * 0.5f) * sin(u * PI).toFloat() * 0.24f
                                }
                                SfxKind.HEARTBEAT -> {
                                    val b1 = sin(2.0 * PI * 54.0 * t).toFloat() * exp(-t * 18f)
                                    val t2 = (t - 0.13f).coerceAtLeast(0f)
                                    val b2 = if (t > 0.13f) sin(2.0 * PI * 48.0 * t2).toFloat() * exp(-t2 * 22f) * 0.7f else 0f
                                    (b1 + b2) * 0.75f
                                }
                                SfxKind.UI_TAP -> sin(2.0 * PI * 680.0 * t).toFloat() * exp(-t * 42f) * 0.32f
                                SfxKind.SUMMIT_CHIME -> {
                                    val n1 = sin(2.0 * PI * 587.33 * t).toFloat() * exp(-t * 2.2f)
                                    val n2 = if (t > 0.11f) sin(2.0 * PI * 880.0 * (t - 0.11f)).toFloat() * exp(-(t - 0.11f) * 2.0f) else 0f
                                    val n3 = if (t > 0.24f) sin(2.0 * PI * 1174.66 * (t - 0.24f)).toFloat() * exp(-(t - 0.24f) * 1.8f) else 0f
                                    (n1 + n2 + n3) * 0.32f
                                }
                            }
                            sfxSum += v * sfx.gain
                        }
                        sIdx--
                    }

                    val sfxTot = (ambSig + sfxSum) * smoothSfxGain
                    val mixL = tanh((musL + sfxTot).toDouble()).toFloat()
                    val mixR = tanh((musR + sfxTot).toDouble()).toFloat()
                    pcm[outIdx++] = (mixL * 29000f).toInt().coerceIn(-32767, 32767).toShort()
                    pcm[outIdx++] = (mixR * 29000f).toInt().coerceIn(-32767, 32767).toShort()
                }

                // Keep pad oscillators safely bounded
                val twoPi = 2.0 * PI
                if (padPhaseA > 1000.0) padPhaseA %= twoPi
                if (padPhaseB > 1000.0) padPhaseB %= twoPi
                if (padPhaseC > 1000.0) padPhaseC %= twoPi
                if (bassPhase > 1000.0) bassPhase %= twoPi
                if (arpPhase > 1000.0) arpPhase %= twoPi

                track.write(pcm, 0, pcm.size)
            }
        } catch (_: InterruptedException) {
        } catch (_: Throwable) {
        } finally {
            runCatching {
                track.stop()
                track.release()
            }
        }
    }
}
