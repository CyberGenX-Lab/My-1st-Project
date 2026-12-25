package com.example.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.game.model.RadioStation
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Self-contained procedural audio synthesizer for Pakistani radio stations
 * (Qawwali/Sufi, Punjabi Dhol, Sindhi Folk, Pashto Attan, Karachi Pop) plus
 * authentic desi vehicle horns — zero broken streaming URLs, works offline!
 */
class PakistanAudioEngine {
    @Volatile private var running = false
    @Volatile private var currentStation: RadioStation = RadioStation.QAWWALI
    @Volatile private var hornTriggerTime = 0f
    @Volatile private var hornFreq = 520f
    @Volatile private var speedKmh = 0f
    @Volatile private var inVehicle = true
    @Volatile private var muted = false

    private var thread: Thread? = null

    // Scale frequencies (Hz) for authentic regional melodies
    private val raagYaman = doubleArrayOf(220.0, 246.94, 277.18, 311.13, 329.63, 369.99, 415.30, 440.0) // Qawwali
    private val punjabiScale = doubleArrayOf(261.63, 293.66, 329.63, 392.0, 440.0, 523.25, 587.33)     // Bhangra / Tumbi
    private val sindhiBhairavi = doubleArrayOf(220.0, 233.08, 261.63, 293.66, 329.63, 349.23, 392.0)   // Sindhi Folk
    private val pashtoAttan = doubleArrayOf(246.94, 261.63, 311.13, 329.63, 369.99, 392.0, 493.88)    // Rubab Attan
    private val karachiPop = doubleArrayOf(261.63, 293.66, 311.13, 349.23, 392.0, 466.16, 523.25)     // Synth Pop

    fun start() {
        if (running) return
        running = true
        thread = Thread({ runAudioLoop() }, "PakStreetAudio").apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        running = false
        thread?.interrupt()
        thread = null
    }

    fun setStation(station: RadioStation) {
        currentStation = station
    }

    fun setMuted(isMuted: Boolean) {
        muted = isMuted
    }

    fun updateTelemetry(speedKmh: Float, inVehicle: Boolean) {
        this.speedKmh = speedKmh
        this.inVehicle = inVehicle
    }

    fun playHorn(baseFreq: Float) {
        hornFreq = baseFreq
        hornTriggerTime = 0.42f
    }

    private fun runAudioLoop() {
        val sampleRate = 22050
        val chunkFrames = 1024
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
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
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(maxOf(minBuf, chunkFrames * 4))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Exception) {
            running = false
            return
        }

        val buf = ShortArray(chunkFrames)
        var t = 0.0
        val dt = 1.0 / sampleRate
        var stepIdx = 0
        var stepTimer = 0.0
        var noteFreq = 329.63
        var noteEnv = 0.0
        var drumEnv = 0.0
        var drumPitch = 110.0
        val rng = Random(786)

        try {
            track.play()
            while (running) {
                val st = currentStation
                val beatSec = when (st) {
                    RadioStation.QAWWALI -> 0.28
                    RadioStation.PUNJABI_DHOL -> 0.19
                    RadioStation.SINDHI_FOLK -> 0.30
                    RadioStation.PASHTO_ATTAN -> 0.22
                    RadioStation.KARACHI_POP -> 0.21
                    RadioStation.OFF -> 0.50
                }

                for (i in 0 until chunkFrames) {
                    if (muted) {
                        buf[i] = 0
                        continue
                    }

                    stepTimer += dt
                    if (stepTimer >= beatSec) {
                        stepTimer -= beatSec
                        stepIdx = (stepIdx + 1) % 16

                        when (st) {
                            RadioStation.QAWWALI -> {
                                noteFreq = raagYaman[(stepIdx * 3 + rng.nextInt(2)) % raagYaman.size]
                                noteEnv = 0.85
                                if (stepIdx % 4 == 0 || stepIdx % 8 == 6) {
                                    drumEnv = 0.9; drumPitch = 105.0
                                } else if (stepIdx % 2 == 1) {
                                    drumEnv = 0.45; drumPitch = 210.0 // tabla crisp tap
                                }
                            }
                            RadioStation.PUNJABI_DHOL -> {
                                noteFreq = punjabiScale[intArrayOf(0, 2, 4, 5, 4, 2, 3, 1)[stepIdx % 8]] * (if (stepIdx >= 8) 1.0 else 1.5)
                                noteEnv = 0.95
                                // Classic Dhol syncopated bounce!
                                if (stepIdx % 4 == 0 || stepIdx % 8 == 3 || stepIdx % 8 == 6) {
                                    drumEnv = 1.0; drumPitch = if (stepIdx % 4 == 0) 78.0 else 148.0
                                }
                            }
                            RadioStation.SINDHI_FOLK -> {
                                noteFreq = sindhiBhairavi[intArrayOf(0, 1, 3, 4, 5, 4, 3, 2)[stepIdx % 8]]
                                noteEnv = 0.78
                                if (stepIdx % 4 == 0 || stepIdx % 8 == 5) {
                                    drumEnv = 0.7; drumPitch = 96.0
                                }
                            }
                            RadioStation.PASHTO_ATTAN -> {
                                noteFreq = pashtoAttan[intArrayOf(0, 2, 3, 5, 4, 2, 1, 0)[stepIdx % 8]]
                                noteEnv = 0.88
                                if (stepIdx % 2 == 0 || stepIdx % 7 == 5) {
                                    drumEnv = 0.92; drumPitch = if (stepIdx % 4 == 0) 86.0 else 165.0
                                }
                            }
                            RadioStation.KARACHI_POP -> {
                                noteFreq = karachiPop[intArrayOf(0, 4, 5, 6, 4, 2, 3, 4)[stepIdx % 8]]
                                noteEnv = 0.82
                                if (stepIdx % 4 == 0) { drumEnv = 0.95; drumPitch = 64.0 }
                                else if (stepIdx % 4 == 2) { drumEnv = 0.55; drumPitch = 280.0 }
                            }
                            RadioStation.OFF -> {
                                noteEnv = 0.0; drumEnv = 0.0
                            }
                        }
                    }

                    var sample = 0.0

                    if (st != RadioStation.OFF) {
                        // Harmonium / drone pad
                        val droneFreq = if (st == RadioStation.PUNJABI_DHOL) 130.81 else 110.0
                        val drone = (sin(2.0 * PI * droneFreq * t) + 0.35 * sin(2.0 * PI * droneFreq * 1.5 * t)) * 0.07
                        // Melodic lead (soft plucked/flute timbre)
                        val melody = (sin(2.0 * PI * noteFreq * t) + 0.3 * sin(2.0 * PI * noteFreq * 2.0 * t)) * noteEnv * 0.14
                        // Drum thump
                        val drum = sin(2.0 * PI * drumPitch * t) * drumEnv * 0.24
                        sample += drone + melody + drum
                    }

                    // Decay envelopes
                    noteEnv *= if (st == RadioStation.PUNJABI_DHOL || st == RadioStation.PASHTO_ATTAN) 0.99945 else 0.99972
                    drumEnv *= 0.9992

                    // Subtle dynamic vehicle engine hum
                    if (inVehicle && speedKmh > 2f) {
                        val engFreq = 46.0 + (speedKmh.toDouble() * 0.85)
                        sample += sin(2.0 * PI * engFreq * t) * 0.065 + sin(2.0 * PI * engFreq * 2.0 * t) * 0.025
                    }

                    // Classic desi horn overlay!
                    if (hornTriggerTime > 0f) {
                        hornTriggerTime -= dt.toFloat()
                        val hEnv = exp(-((0.42f - hornTriggerTime) * 2.5f).toDouble()).coerceIn(0.0, 1.0)
                        val hf = hornFreq.toDouble()
                        // Dual-tone peep-peep / air-horn!
                        val pulse = if (hornTriggerTime > 0.24f || hornTriggerTime < 0.18f) 1.0 else 0.15
                        sample += (sin(2.0 * PI * hf * t) * 0.22 + sin(2.0 * PI * hf * 1.25 * t) * 0.14) * hEnv * pulse
                    }

                    val clamped = (sample.coerceIn(-0.92, 0.92) * 32000.0).toInt().toShort()
                    buf[i] = clamped
                    t += dt
                }

                track.write(buf, 0, chunkFrames)
            }
        } catch (_: Throwable) {
            // Safe teardown on interrupt
        } finally {
            try {
                track.stop()
                track.release()
            } catch (_: Throwable) {
            }
        }
    }
}
