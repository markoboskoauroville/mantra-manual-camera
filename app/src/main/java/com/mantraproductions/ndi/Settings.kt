package com.mantraproductions.ndi

import android.content.Context
import android.os.Build

/**
 * The few things worth keeping between runs, and nowhere else.
 *
 * Deliberately small. Everything an operator touches during a take is a key on
 * a rail, where it can be reached without looking; what lives here is what is
 * decided once — the name this camera answers to on the network, how long a
 * focus pull should take, how hard the wire is allowed to be pushed.
 *
 * Nothing here is read on a camera callback. Each value is pulled when the
 * pipeline starts or when a key is pressed, so a preference lookup never sits
 * between a frame and the encoder.
 */
class Settings(context: Context) {

    private val prefs = context.getSharedPreferences("mantra-manual-camera", Context.MODE_PRIVATE)

    init {
        // v218: NDI sound off once for everybody (the Mac adds the sound through Sound Link); his later choice is kept
        if (!prefs.getBoolean(V218_SOUND_OFF, false))
            prefs.edit().putBoolean(NDI_AUDIO, false).putBoolean(V218_SOUND_OFF, true).apply()
    }

    /**
     * What a receiver sees in its source list.
     *
     * The phone's model by default, because a room with three of these in it
     * is the normal case and "Pixel 7" three times is no use to anybody. It is
     * sanitised on the way out: NDI names travel through mDNS and a stray
     * character costs discovery rather than a warning.
     */
    var sourceName: String
        get() = prefs.getString(SOURCE, null)?.takeIf { it.isNotBlank() }
            ?: (Build.MODEL + " Camera")
        set(value) = prefs.edit().putString(SOURCE, Mechanism.sanitizeSourceName(value)).apply()

    /** How long the focus director holds before it will consider moving. */
    var focusHoldMs: Long
        get() = prefs.getLong(HOLD, 2000L)
        set(value) = prefs.edit().putLong(HOLD, value.coerceIn(0L, 10_000L)).apply()

    /** v127: a lens's measured white balance curve ([WhiteBalance.encodeCurve]), by camera and lens. */
    fun wbCurve(lens: String): String? = prefs.getString("wbCurve.$lens", null)
    fun setWbCurve(lens: String, curve: String) = prefs.edit().putString("wbCurve.$lens", curve).apply()

    /** How long a rack takes. Zero is a snap, for anybody who wants a phone. */
    var focusRackMs: Long
        get() = prefs.getLong(RACK, 2000L)
        set(value) = prefs.edit().putLong(RACK, value.coerceIn(0L, 10_000L)).apply()

    /** 0..100, how faint an edge still counts as in focus. */
    var peakSensitivity: Int
        get() = prefs.getInt(PEAK, 50)
        set(value) = prefs.edit().putInt(PEAK, value.coerceIn(0, 100)).apply()

    var peakColour: PreviewEffects.PeakColour
        get() = runCatching {
            PreviewEffects.PeakColour.valueOf(prefs.getString(PEAK_COLOUR, null) ?: "")
        }.getOrDefault(PreviewEffects.PeakColour.RED)
        set(value) = prefs.edit().putString(PEAK_COLOUR, value.name).apply()

    /**
     * What the HX encoder is allowed, in megabits.
     *
     * Against the wire rather than the picture: this is what a phone pushes
     * across a hall's Wi-Fi without the far end stuttering, and HEVC at 1080p30
     * has little left to gain above it. A dropped frame is worse than a soft one.
     */
    var bitRateMbps: Int
        get() = prefs.getInt(BITRATE, 24)
        set(value) = prefs.edit().putInt(BITRATE, value.coerceIn(2, 100)).apply()

    /**
     * v173, THE FILE'S BIT RATE FOLLOWS THE FORMAT (Marko, 29.10.2026: "these 4 hours under 41.1 GB is not correct.
     * When I'm changing file formats inside my settings, this number is fixed"). Measured on his Pixel: 720p and 4K
     * both wrote 24 Mbit/s, so the time left never moved and 4K was starved. AUTO (the default) takes the rate from
     * the size, the frame rate and the bit depth; the number by hand stays for whoever wants it.
     */
    var bitRateAuto: Boolean
        get() = prefs.getBoolean(BITRATE_AUTO, true)
        set(value) = prefs.edit().putBoolean(BITRATE_AUTO, value).apply()

    /** What the take is really written at, in Mbit/s: AUTO by the format, else the number by hand. */
    val recordMbps: Int
        get() = if (bitRateAuto) autoMbps(captureWidth, fps, wantTenBit) else bitRateMbps

    /**
     * Quarter turns added to the preview by hand, kept between runs.
     *
     * The automatic angle is the sensor's mounting against the display's
     * rotation, and it is right on nearly every device. On one where it is
     * not, `ROT` is how the operator corrects it — and having to press it
     * again after every launch makes a correct camera feel like a broken one.
     * So the correction is remembered. Nothing else about the geometry is a
     * preference; this is the one number that is a fact about the phone.
     */
    var quarterTurns: Int
        get() = prefs.getInt(TURNS, 0)
        set(value) = prefs.edit().putInt(TURNS, ((value % 4) + 4) % 4).apply()

    /**
     * The same correction, per lens.
     *
     * A phone's lenses are not all mounted the same way round — a front camera
     * is a separate sensor in a separate hole, and its own quarter turns are
     * its own. One global correction meant fixing the selfie lens broke the
     * three rear ones and the other way about. The old single number is the
     * default for every lens, so a phone that was already corrected stays
     * corrected.
     */
    fun quarterTurnsFor(lens: String): Int =
        prefs.getInt(TURNS + ":" + lens, quarterTurns)

    fun setQuarterTurnsFor(lens: String, value: Int) {
        prefs.edit().putInt(TURNS + ":" + lens, ((value % 4) + 4) % 4).apply()
    }

    /**
     * Frames a second, for the file and the wire alike.
     *
     * *"I want to decide how many frames a second I am writing my file."* It
     * was 30 in the code with nothing on any screen to say so, which on a
     * camera is not a default but a missing control: 24 is film, 25 belongs
     * beside a 50Hz mains and 30 beside a 60Hz one, and 50 and 60 are what
     * anybody shoots who intends to slow it down. The list offered is filtered
     * against what the lens publishes, like the resolutions.
     */
    var fps: Int
        get() = prefs.getInt(FPS, 30)
        set(value) = prefs.edit().putInt(FPS, value.coerceIn(1, 240)).apply()

    /**
     * The longest side the camera is asked for: 3840, 1920 or 1280.
     *
     * It was pinned to 1920 in the code with a paragraph about the wire, and
     * that reasoning is sound for NDI over a hall's Wi-Fi and wrong for a phone
     * recording to its own card. It is a decision, so it is a setting, and the
     * list offered is filtered against what the lens actually publishes rather
     * than hard-coded — a resolution a lens does not have is a black screen.
     */
    var captureWidth: Int
        get() = prefs.getInt(WIDTH, 1920)
        set(value) = prefs.edit().putInt(WIDTH, value).apply()

    /**
     * Whether the settings screen shows its help text.
     *
     * The paragraphs are worth having once and are in the way for ever after.
     * It is not a setting so much as a mode of the screen, and it is remembered
     * because nobody wants to press MINIMAL every time.
     */
    var verboseSettings: Boolean
        get() = prefs.getBoolean(VERBOSE, true)
        set(value) = prefs.edit().putBoolean(VERBOSE, value).apply()

    /**
     * The focus box's size, as it was last pinched: its side as a fraction of
     * the picture's short side (see Mechanism.focusBoxHalves).
     */
    var focusBoxSize: Float
        get() = prefs.getFloat(BOX, 0.18f)
        set(value) = prefs.edit().putFloat(BOX, value.coerceIn(Mechanism.BOX_MIN, 4f)).apply()

    /**
     * v115: the curves that crashed a lens's camera ("lens/CURVE"), kept across starts so they are never sent again.
     * MEASURED 2.10.2026 on the Nothing Phone 2a: S-Log3 → no frame for 1.2 s → "Camera error 4" (fatal device error).
     */
    var refusedCurves: Set<String>
        get() = prefs.getStringSet(REFUSED_CURVES, emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet(REFUSED_CURVES, value).apply()

    /** v106: the outputs line (FILE USB NDI YT) on the camera screen, or hidden. */
    var showOutputs: Boolean
        get() = prefs.getBoolean(SHOW_OUTPUTS, true)
        set(value) = prefs.edit().putBoolean(SHOW_OUTPUTS, value).apply()

    /** The light (v104): the phone's lamp, kept on while the camera runs. Switched from the top of settings. */
    var torch: Boolean
        get() = prefs.getBoolean(TORCH, false)
        set(value) = prefs.edit().putBoolean(TORCH, value).apply()

    /** Where the circle was left (v103), and its size. */
    var circleX: Float
        get() = prefs.getFloat(CIRCLE_X, 0.3f)
        set(value) = prefs.edit().putFloat(CIRCLE_X, value.coerceIn(0f, 1f)).apply()
    var circleY: Float
        get() = prefs.getFloat(CIRCLE_Y, 0.5f)
        set(value) = prefs.edit().putFloat(CIRCLE_Y, value.coerceIn(0f, 1f)).apply()
    var circleSize: Float
        get() = prefs.getFloat(CIRCLE_SIZE, 0.16f)
        set(value) = prefs.edit().putFloat(CIRCLE_SIZE, value.coerceIn(0.06f, 0.5f)).apply()

    /**
     * v158 (Marko, 27.10.2026: "tracking mode is a long press and then on or off, for both the rectangle and the circle
     * ... every 2 seconds it updates and smoothly transitions to the new situation"): the circle's TRACK (off until he
     * turns it on) and the square's TRACK (on: the held focus watch AF always had). The deltas are how far the new
     * situation must be from the old before anything moves, so a steady picture never pulsates.
     */
    var circleTrack: Boolean
        get() = prefs.getBoolean("circleTrack", false)
        set(value) = prefs.edit().putBoolean("circleTrack", value).apply()

    var squareTrack: Boolean
        get() = prefs.getBoolean("squareTrack", true)
        set(value) = prefs.edit().putBoolean("squareTrack", value).apply()

    /** v159: the distance meter's calibration, real dioptres = focusCalA x lens + focusCalB (see Mechanism.focusCal). */
    var focusCalA: Float
        get() = prefs.getFloat("focusCalA", 1.10f)
        set(value) = prefs.edit().putFloat("focusCalA", value.coerceIn(0.5f, 2f)).apply()

    var focusCalB: Float
        get() = prefs.getFloat("focusCalB", 0.12f)
        set(value) = prefs.edit().putFloat("focusCalB", value.coerceIn(-1f, 1f)).apply()

    /** v158: white balance moves only past this, the larger of |ln r/g| and |ln b/g| in the circle (0.04 ≈ 4 %). */
    var trackDeltaWb: Float
        get() = prefs.getFloat("trackDeltaWb", 0.04f)
        set(value) = prefs.edit().putFloat("trackDeltaWb", value.coerceIn(0.005f, 0.5f)).apply()

    /** v158: ISO moves only past this many stops of error in the circle. */
    var trackDeltaIso: Float
        get() = prefs.getFloat("trackDeltaIso", 0.2f)
        set(value) = prefs.edit().putFloat("trackDeltaIso", value.coerceIn(0.05f, 2f)).apply()

    /** v158: focus moves only when the square's sharpness falls below this fraction of its best (0.75 = 25 % lower). */
    var trackFocusHold: Float
        get() = prefs.getFloat("trackFocusHold", 0.75f)
        set(value) = prefs.edit().putFloat("trackFocusHold", value.coerceIn(0.3f, 0.98f)).apply()

    /** v143: what a tap on the circle does: 0 exposure by ISO alone, 1 white balance. A long press changes it. */
    var circleMode: Int
        get() = prefs.getInt(CIRCLE_MODE, 0)
        set(value) = prefs.edit().putInt(CIRCLE_MODE, value.coerceIn(0, 1)).apply()

    /**
     * Which of the shapes are on the picture (bit 0 square, 1 circle) and which one a pinch resizes (0 square,
     * 1 circle). Marko, 2.10.2026: grey = not on the picture, white = on it, orange = the one the pinch changes,
     * only one at a time. v143: the triangle (bit 2, target 2) is gone.
     */
    var marksShown: Int
        get() = prefs.getInt(MARKS, 0b11) and 0b11
        set(value) = prefs.edit().putInt(MARKS, value and 0b11).apply()
    /** v173: the GREEN mark, the one every tap on the picture and every pinch goes to; -1 = none is green
     *  (Marko, 29.10.2026: "When there is a green color ... its default tapping is registered only for that circle or
     *  focus ... only one can be green at a time"). */
    var pinchTarget: Int
        get() = prefs.getInt(PINCH, 0).coerceIn(-1, 1)
        set(value) = prefs.edit().putInt(PINCH, value.coerceIn(-1, 1)).apply()

    /** v173: which marks take touches even while grey (hidden): bit 0 square, bit 1 circle; off by default
     *  (Marko, 29.10.2026: "Long pressing registers touches even if invisible ... by default they are off"). */
    var marksTouchHidden: Int
        get() = prefs.getInt(TOUCH_HIDDEN, 0) and 0b11
        set(value) = prefs.edit().putInt(TOUCH_HIDDEN, value and 0b11).apply()

    /** v173: the LUT the LUT key turns back on (0 = none yet). */
    var lastLutSlot: Int
        get() = prefs.getInt(LAST_LUT, 0)
        set(value) = prefs.edit().putInt(LAST_LUT, value).apply()

    /** SHOOT: 0 follows the phone's own rotation, 1 landscape, 2 portrait. */
    var shootMode: Int
        get() = prefs.getInt(SHOOT, 0)
        set(value) = prefs.edit().putInt(SHOOT, ((value % 3) + 3) % 3).apply()

    /**
     * Where takes and stills go: a folder the operator chose (any drive the
     * phone can see, a USB SSD included), or null for DCIM/Mantra Manual Camera.
     */
    var recordFolder: String?
        get() = prefs.getString(FOLDER, null)
        set(value) = prefs.edit().putString(FOLDER, value).apply()

    /** The last take, so PLAY can open it after a restart. */
    var lastTake: String?
        get() = prefs.getString(LAST_TAKE, null)
        set(value) = prefs.edit().putString(LAST_TAKE, value).apply()

    /** Zebra from this luma up, percent of full scale. */
    var zebraLevel: Int
        get() = prefs.getInt(ZEBRA, 95)
        set(value) = prefs.edit().putInt(ZEBRA, value.coerceIn(50, 100)).apply()

    /** Ten bit is asked for unless somebody has a reason not to. */
    var wantTenBit: Boolean
        get() = prefs.getBoolean(TEN_BIT, true)
        set(value) = prefs.edit().putBoolean(TEN_BIT, value).apply()

    // --- v91, the switchboard. v218 (Marko, 15.11.2026: "record records, and to start streaming we go live"):
    // FILE belongs to the RECORD key; NDI, the band site and YouTube belong to the LIVE key. Same saved toggles.

    /** FILE is armed unless he disarms it, so the record key still records after the upgrade. */
    var armFile: Boolean
        get() = prefs.getBoolean(ARM_FILE, true)
        set(value) = prefs.edit().putBoolean(ARM_FILE, value).apply()

    /** v218: NDI starts with the LIVE key, no longer when the camera opens. */
    var armNdi: Boolean
        get() = prefs.getBoolean(ARM_NDI, false)
        set(value) = prefs.edit().putBoolean(ARM_NDI, value).apply()

    /** v218: the paired band site starts with the LIVE key (on by default, as LIVE always went to the site). */
    var armSite: Boolean
        get() = prefs.getBoolean(ARM_SITE, true)
        set(value) = prefs.edit().putBoolean(ARM_SITE, value).apply()

    /** 1 = NDI HX, 2 = full NDI. */
    var ndiKind: Int
        get() = prefs.getInt(NDI_KIND, 1)
        set(value) = prefs.edit().putInt(NDI_KIND, if (value == 2) 2 else 1).apply()

    /** v135: the wire NDI goes out on (Wi-Fi or the USB tether), see [Routing]. */
    var ndiTransport: Routing.Transport
        get() = runCatching { Routing.Transport.valueOf(prefs.getString(NDI_TRANSPORT, null) ?: "") }
            .getOrDefault(Routing.Transport.WIFI)
        set(value) = prefs.edit().putString(NDI_TRANSPORT, value.name).apply()

    /**
     * v135: the sound travels inside the NDI stream. v218 (Marko, 15.11.2026: "if I'm streaming through my SoundLink
     * ... my phone does not need to send audio. It only needs to send a picture"): off by default, and switched off
     * once for everybody in v218 ([init]); the picture gets the sound's share of the bit rate.
     */
    var ndiAudio: Boolean
        get() = prefs.getBoolean(NDI_AUDIO, false)
        set(value) = prefs.edit().putBoolean(NDI_AUDIO, value).apply()

    /** v135: which microphone: [Routing.AUDIO_AUTO], [Routing.AUDIO_PHONE] or a device's [Routing.Input.key]. */
    var audioSource: String
        get() = prefs.getString(AUDIO_SOURCE, null)?.takeIf { it.isNotBlank() } ?: Routing.AUDIO_AUTO
        set(value) = prefs.edit().putString(AUDIO_SOURCE, value).apply()

    /** v135: two channels when the device has them (a USB-C interface, a two-transmitter wireless kit). */
    var audioStereo: Boolean
        get() = prefs.getBoolean(AUDIO_STEREO, false)
        set(value) = prefs.edit().putBoolean(AUDIO_STEREO, value).apply()

    /** v97: the picture goes through the GPU stage (true) or the direct path. */
    var gpuStage: Boolean
        get() = prefs.getBoolean(GPU_STAGE, true)
        set(value) = prefs.edit().putBoolean(GPU_STAGE, value).apply()

    /** v97: the stream's own bit rate when the GPU stage gives it an encoder. */
    var streamMbps: Int
        get() = prefs.getInt(STREAM_MBPS, 16)
        set(value) = prefs.edit().putInt(STREAM_MBPS, value.coerceIn(2, 50)).apply()

    // --- tracking focus (v99): every parameter, so he can experiment ---------------

    /** The search zone, as a multiple of the pattern (the pinched box), x10: 15..40. */
    /** v160: libmv's motion model for TRK (LibmvTracker.MODEL_*): LOC unless he chooses, as in Blender. */
    var trackModel: Int
        get() = prefs.getInt("trackModel", LibmvTracker.MODEL_LOC)
        set(value) = prefs.edit().putInt("trackModel", value.coerceIn(0, 5)).apply()

    /** v186: TRK on the GPU tracker (GpuTracker); off: libmv on the CPU, as to v185. */
    var trackGpu: Boolean
        get() = prefs.getBoolean("trackGpu", true)
        set(value) = prefs.edit().putBoolean("trackGpu", value).apply()

    /** v186: libmv beside the GPU tracker on the same frames, both in the trace, until the GPU one has won. */
    var trackCompare: Boolean
        get() = prefs.getBoolean("trackCompare", true)
        set(value) = prefs.edit().putBoolean("trackCompare", value).apply()

    var trackSearch: Int
        get() = prefs.getInt("trackSearch", 25)
        set(value) = prefs.edit().putInt("trackSearch", value.coerceIn(15, 40)).apply()

    /** Frames between searches: 1 is every frame, more spares the phone's heat. */
    var trackEvery: Int
        get() = prefs.getInt("trackEvery", 2)
        set(value) = prefs.edit().putInt("trackEvery", value.coerceIn(1, 10)).apply()

    /** Match confidence below which the mark says LOST, percent. */
    var trackConfidence: Int
        get() = prefs.getInt("trackConfidence", 60)
        set(value) = prefs.edit().putInt("trackConfidence", value.coerceIn(20, 95)).apply()

    /** How far the mark moves before focus is asked again, percent of the frame. */
    var trackTolerance: Int
        get() = prefs.getInt("trackTolerance", 4)
        set(value) = prefs.edit().putInt("trackTolerance", value.coerceIn(1, 25)).apply()

    /** How fast the mark follows the match, percent of the way per search. */
    var trackFollow: Int
        get() = prefs.getInt("trackFollow", 60)
        set(value) = prefs.edit().putInt("trackFollow", value.coerceIn(10, 100)).apply()

    /** v151: the still written last, and whether the last capture was a still (the round PLAY key opens it) or a take. */
    var lastStill: String?
        get() = prefs.getString("lastStill", null)
        set(value) = prefs.edit().putString("lastStill", value).apply()
    var lastIsStill: Boolean
        get() = prefs.getBoolean("lastIsStill", false)
        set(value) = prefs.edit().putBoolean("lastIsStill", value).apply()

    /** v149: the focus puller's meter on the camera's screen (FOCUS → FOCUS PULLER). */
    var focusPuller: Boolean
        get() = prefs.getBoolean("focusPuller", false)
        set(value) = prefs.edit().putBoolean("focusPuller", value).apply()

    /** v165: the status line on or off (the INFO key on the left rail). */
    var showStatus: Boolean
        get() = prefs.getBoolean("showStatus", true)
        set(value) = prefs.edit().putBoolean("showStatus", value).apply()

    /** v149: the meter's key points, dioptres in the order marked ([Mechanism.encodeKeys]). */
    var focusKeys: String
        get() = prefs.getString("focusKeys", "") ?: ""
        set(value) = prefs.edit().putString("focusKeys", value).apply()

    /** v148: the lens the camera was left on, by its number in the drawer (1 = L1); it opens on it again. */
    var lens: Int
        get() = prefs.getInt("lens", 1)
        set(value) = prefs.edit().putInt("lens", value.coerceIn(1, 16)).apply()

    /** v223: the stop it was left on, by its name ("1x main"); empty = the 1x main. The old index is not used. */
    var lensStop: String
        get() = prefs.getString("lensStop", "") ?: ""
        set(value) = prefs.edit().putString("lensStop", value).apply()

    /** v223, STAB: video stabilisation and OIS, on unless he switched it off. */
    var stabilise: Boolean
        get() = prefs.getBoolean("stabilise", true)
        set(value) = prefs.edit().putBoolean("stabilise", value).apply()

    /**
     * v147: the lens's speed, millimetres of distance in front of the camera per second (Marko, 26.10.2026: "a speed of
     * tracking and a speed of focusing ... let's put millimeters per second"). 0 is CAMERA: the camera's own glide.
     */
    var focusSpeedMmS: Int
        get() = prefs.getInt("focusSpeedMmS", 0)
        set(value) = prefs.edit().putInt("focusSpeedMmS", value.coerceIn(0, 1000)).apply()

    /** v147: the same for a tracked subject; 0 is CAMERA. */
    var trackSpeedMmS: Int
        get() = prefs.getInt("trackSpeedMmS", 0)
        set(value) = prefs.edit().putInt("trackSpeedMmS", value.coerceIn(0, 1000)).apply()

    /**
     * v145: the light's brightness, percent of what the lamp can give (Marko, 26.10.2026: "brightness control for the
     * LED"). The Pixel 7's lamp takes 45 levels while the camera runs (FLASH_STRENGTH_LEVEL, Android 15).
     */
    var torchLevel: Int
        get() = prefs.getInt("torchLevel", 100)
        set(value) = prefs.edit().putInt("torchLevel", value.coerceIn(1, 100)).apply()

    /**
     * v144: the adb door open or shut (Marko, 26.10.2026: "you need to add a switch ADB control, which is on by
     * default"). Shut, the camera answers adb only with "ADB control is off". adb itself cannot open or shut it.
     */
    var adbControl: Boolean
        get() = prefs.getBoolean("adbControl", true)
        set(value) = prefs.edit().putBoolean("adbControl", value).apply()

    /**
     * v144: every setting by its name, for adb (`mcam settings`, `mcam set fps 25`). Read and written through the
     * getters and setters above, so a value set over adb is held to the same limits as the screen's.
     */
    fun all(): Map<String, String> = javaClass.methods
        .filter { it.name.startsWith("get") && it.parameterCount == 0 && it.declaringClass == Settings::class.java }
        .map { it.name.removePrefix("get").replaceFirstChar { c -> c.lowercase() } to it }
        .filter { (name, _) -> name !in ADB_HIDDEN }
        .sortedBy { it.first }
        .associate { (name, getter) -> name to (getter.invoke(this)?.let { if (it is Set<*>) it.joinToString(",") else it.toString() } ?: "-") }

    /** v144: one setting by its name; returns what it is now, or why not. */
    fun set(name: String, value: String): String {
        if (name in ADB_HIDDEN) return "$name is not set over adb"
        val setter = javaClass.methods.firstOrNull {
            it.name.equals("set$name", ignoreCase = true) && it.parameterCount == 1 && it.declaringClass == Settings::class.java
        } ?: return "no setting $name: mcam settings lists them"
        val type = setter.parameterTypes[0]
        val v = value.trim()
        val arg: Any? = when {
            type == Int::class.javaPrimitiveType -> v.toIntOrNull()
            type == Long::class.javaPrimitiveType -> v.toLongOrNull()
            type == Float::class.javaPrimitiveType -> v.toFloatOrNull()
            type == Boolean::class.javaPrimitiveType -> when (v.lowercase()) { "on", "true", "1" -> true; "off", "false", "0" -> false; else -> null }
            // v153 (the review): only the nullable settings take "-" as nothing; the others get the text, "" included
            type == String::class.java -> if (v == "-" && name.lowercase() in NULLABLE) null else if (v == "-") "" else v
            type.isEnum -> type.enumConstants?.firstOrNull { (it as Enum<*>).name.equals(v, ignoreCase = true) }
            Set::class.java.isAssignableFrom(type) -> v.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            else -> return "$name cannot be set over adb"
        }
        if (arg == null && type != String::class.java) {
            val choices = if (type.isEnum) ": " + type.enumConstants!!.joinToString(" ") { (it as Enum<*>).name } else ""
            return "$name does not take \"$v\"$choices"
        }
        setter.invoke(this, arg)
        val canonical = setter.name.removePrefix("set").replaceFirstChar { it.lowercase() }
        return "$canonical=" + (all()[canonical] ?: "-")
    }

    private companion object {
        /** The door itself, and the wiring behind the screen, stay with the phone's owner. */
        val ADB_HIDDEN = setOf("adbControl", "prefs")
        /** The String settings that may be nothing (null): a folder, the last take, the last still. */
        val NULLABLE = setOf("recordfolder", "lasttake", "laststill")
        const val SOURCE = "sourceName"
        const val HOLD = "focusHoldMs"
        const val RACK = "focusRackMs"
        const val PEAK = "peakSensitivity"
        const val PEAK_COLOUR = "peakColour"
        const val BITRATE = "bitRateMbps"
        const val TEN_BIT = "wantTenBit"
        const val TURNS = "quarterTurns"
        const val WIDTH = "captureWidth"
        const val VERBOSE = "verboseSettings"
        const val FPS = "framesPerSecond"
        const val BOX = "focusBoxSize"
        const val TORCH = "torch"
        const val SHOW_OUTPUTS = "showOutputs"
        const val REFUSED_CURVES = "refusedCurves"
        const val CIRCLE_X = "circleX"
        const val CIRCLE_Y = "circleY"
        const val CIRCLE_SIZE = "circleSize"
        const val CIRCLE_MODE = "circleMode"
        const val MARKS = "marksShown"
        const val PINCH = "pinchTarget"
        const val TOUCH_HIDDEN = "marksTouchHidden"
        const val LAST_LUT = "lastLutSlot"
        const val BITRATE_AUTO = "bitRateAuto"
        const val SHOOT = "shootMode"
        const val FOLDER = "recordFolder"
        const val LAST_TAKE = "lastTake"
        const val ZEBRA = "zebraLevel"
        const val ARM_FILE = "armFile"
        const val ARM_NDI = "armNdi"
        const val ARM_SITE = "armSite"
        const val NDI_KIND = "ndiKind"
        const val GPU_STAGE = "gpuStage"
        const val STREAM_MBPS = "streamMbps"
        const val NDI_TRANSPORT = "ndiTransport"
        const val NDI_AUDIO = "ndiAudio"
        const val V218_SOUND_OFF = "v218NdiSoundOff"
        const val AUDIO_SOURCE = "audioSource"
        const val AUDIO_STEREO = "audioStereo"
    }

    /** HEVC at 30 frames: 720p 24, 1080p 40, 1440p 60, 4K 100 Mbit/s; by the frame rate, and a quarter more at
     *  10 bits. 720p24 8-bit = 19, 1080p24 = 32, 4K24 = 80, 4K30 10-bit = 125 (the most is 150). */
    fun autoMbps(width: Int, fps: Int, tenBit: Boolean): Int {
        val at30 = when { width >= 3840 -> 100.0; width >= 2560 -> 60.0; width >= 1920 -> 40.0; else -> 24.0 }
        val v = at30 * (fps.coerceIn(1, 120) / 30.0) * (if (tenBit) 1.25 else 1.0)
        return v.toInt().coerceIn(8, 150)
    }
}
