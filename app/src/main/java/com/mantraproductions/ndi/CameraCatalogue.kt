package com.mantraproductions.ndi

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.util.Log

/**
 * Every camera this phone actually has, named the way a person would name it.
 *
 * Phones no longer have a front and a back camera. They have a main, an ultra
 * wide, a telephoto, sometimes a depth sensor that cannot take a picture at
 * all, and often a logical camera that is really several of those fused. The
 * app was opening whichever one came first in the list, which on most phones
 * is the main sensor and on some is whatever the vendor felt like.
 *
 * So they are enumerated, described by what they are rather than by their id,
 * and the ones that cannot produce a usable picture are left out.
 */
object CameraCatalogue {

    data class Lens(
        /** The camera to open. For a physical sub-lens this is its parent. */
        val id: String,
        /**
         * The physical sub-camera to point the session at, or null for the
         * camera itself.
         *
         * A Pixel does not put its ultra wide in `cameraIdList`. The back
         * camera is one *logical* camera that fuses several physical ones and
         * decides between them by zoom, so asking the list for the lenses of a
         * Pixel 7 answers "back and front" — which is why L3 and L4 were dark
         * on a phone with three lenses. The real ones are behind
         * `getPhysicalCameraIds()` and are reached by naming one on each
         * OutputConfiguration.
         */
        val physicalId: String? = null,
        val facing: String,
        val focalLengthMm: Float,
        /** Roughly what it would be called on a full frame body. */
        val equivalentMm: Int,
        val isLogical: Boolean,
        val maxResolution: String,
        /** v130: the widest aperture the lens publishes (its f-number), 0 when it says nothing. */
        val aperture: Float = 0f,
        /** v130: the largest still it delivers, in megapixels (from [maxResolution]). */
        val megapixels: Int = 0,
        /** v183: it has a focus motor (a minimum focus distance above zero); false is a fixed-focus lens. */
        val canFocus: Boolean = true,
        /**
         * v223, THE REAL LENSES (Marko, 13.12.2026: "I think I have more than three lenses ... you now really detect
         * that I actually have only three"): the zoom ratio asked of the opened camera (CONTROL_ZOOM_RATIO), 1 for a
         * camera opened as it is. A stop of a logical camera is reached by its zoom ratio, so changing between the
         * back stops needs no new session.
         */
        val zoom: Float = 1f,
        /** v223: the key's own words: "0.7x" over "ultra wide", "1x" over "main", "2x" over "crop", "front". */
        val keyLabel: String = "",
        val keySub: String = "",
        /** v223: the physical sensor this stop looks through (for what the lens can do), or null for [id] itself. */
        val sensorId: String? = null
    ) {
        /**
         * The name the operator sees. A focal length says more than an id, and
         * the word says more than the number to anybody who is not a stills
         * photographer.
         */
        val label: String
            get() {
                if (keyLabel.isNotEmpty()) return if (keySub.isNotEmpty() && keySub != keyLabel) "$keyLabel $keySub" else keyLabel
                val kind = when {
                    equivalentMm <= 0 -> ""
                    equivalentMm < 20 -> "Ultra wide"
                    equivalentMm < 32 -> "Wide"
                    equivalentMm < 70 -> "Main"
                    else -> "Tele"
                }
                if (physicalId != null) {
                    return "$facing $kind ${equivalentMm}mm".replace("  ", " ").trim()
                }
                val mm = if (equivalentMm > 0) " ${equivalentMm}mm" else ""
                val fused = if (isLogical) " (fused)" else ""
                return "$facing  $kind$mm$fused".replace("  ", " ").trim()
            }
    }

    /**
     * @param usableOnly drops cameras that cannot deliver a normal picture:
     *        depth and infrared sensors appear in the list and produce nothing
     *        an operator would recognise as a shot.
     */
    fun lenses(context: Context, usableOnly: Boolean = true): List<Lens> {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return emptyList()
        // v223: the stops the phone really has (zoom ratio on its logical cameras); the old list only where a phone
        // offers no zoom ratio (Android 10 and older, or a HAL without CONTROL_ZOOM_RATIO_RANGE)
        if (usableOnly && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { stops(manager) }.onFailure { Log.w(TAG, "stops", it) }.getOrNull()
                ?.takeIf { it.isNotEmpty() }?.let { return it }
        }

        return try {
            val found = mutableListOf<Lens>()

            for (id in manager.cameraIdList) {
                val c = try {
                    manager.getCameraCharacteristics(id)
                } catch (e: Exception) {
                    Log.w(TAG, "camera $id", e); continue
                }

                val capabilities = c.get(
                    CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES
                ) ?: IntArray(0)

                val backwardCompatible = capabilities.contains(
                    CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_BACKWARD_COMPATIBLE
                )
                if (usableOnly && !backwardCompatible) continue

                val isLogical = capabilities.contains(
                    CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_LOGICAL_MULTI_CAMERA
                )

                found.add(describe(id, null, c, isLogical))

                // The physical lenses hiding inside a logical camera. On a
                // Pixel this is where the ultra wide lives, and on a 7 Pro the
                // telephoto; without this the app offers "back and front" and
                // calls it four lenses.
                if (isLogical && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    for (physical in c.physicalCameraIds) {
                        if (physical in manager.cameraIdList) continue   // already listed
                        val pc = try {
                            manager.getCameraCharacteristics(physical)
                        } catch (e: Exception) {
                            Log.w(TAG, "physical camera $physical", e); continue
                        }
                        found.add(describe(id, physical, pc, isLogical = false))
                    }
                }
            }

            // Two entries at the same focal length and facing are the logical
            // camera and the physical one behind it saying the same thing, and
            // a rail with the same lens on it twice is worse than one lens.
            found
                .distinctBy { it.facing to it.equivalentMm }
                .sortedWith(compareBy({ it.facing != "Back" }, { it.equivalentMm }))
        } catch (e: Exception) {
            Log.w(TAG, "enumerate", e)
            emptyList()
        }
    }

    private fun describe(
        id: String,
        physicalId: String?,
        c: CameraCharacteristics,
        isLogical: Boolean
    ): Lens {
        val facing = when (c.get(CameraCharacteristics.LENS_FACING)) {
            CameraCharacteristics.LENS_FACING_FRONT -> "Front"
            CameraCharacteristics.LENS_FACING_BACK -> "Back"
            else -> "External"
        }

        val focal = c.get(
            CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS
        )?.firstOrNull() ?: 0f

        val sensor = c.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
        val equivalent = if (sensor != null && focal > 0f && sensor.width > 0) {
            // 35mm equivalent from the sensor's own width, which is the only
            // honest way to compare two phone lenses.
            Math.round(focal * (36f / sensor.width))
        } else 0

        val largest = c.get(
            CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP
        )?.getOutputSizes(android.graphics.ImageFormat.JPEG)
            ?.maxByOrNull { it.width.toLong() * it.height }

        return Lens(
            id = id,
            physicalId = physicalId,
            facing = facing,
            focalLengthMm = focal,
            equivalentMm = equivalent,
            isLogical = isLogical,
            maxResolution = largest?.let { "${it.width}x${it.height}" } ?: "unknown",
            aperture = c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)?.minOrNull() ?: 0f,
            megapixels = largest?.let { Math.round(it.width.toLong() * it.height / 1_000_000.0).toInt() } ?: 0,
            canFocus = (c.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f) > 0f
        )
    }

    // ---- v223: THE STOPS ----------------------------------------------------------------------------------------

    /** What Camera2 says about one camera (logical or physical), reduced to what the planner needs; testable. */
    data class Cam(
        val id: String,
        val facing: String,
        val focalMm: Float,
        val sensorWidthMm: Float,
        val zoomMin: Float = 1f,
        val zoomMax: Float = 1f,
        val physicalIds: List<String> = emptyList(),
        val minFocus: Float = 0f,
        val aperture: Float = 0f,
        val megapixels: Int = 0,
        val maxResolution: String = "unknown",
        val usable: Boolean = true
    ) {
        val equivalent: Float get() = if (focalMm > 0f && sensorWidthMm > 0f) focalMm * 36f / sensorWidthMm else 0f
        val hasZoom: Boolean get() = zoomMax > zoomMin
    }

    /** "0.7x", "1x", "2x", "2.5x", from a ratio. */
    fun ratioLabel(r: Float): String {
        val tenth = Math.round(r * 10f) / 10f
        return if (kotlin.math.abs(tenth - Math.round(tenth)) < 0.05f) "${Math.round(tenth)}x"
        else String.format(java.util.Locale.ROOT, "%.1fx", tenth)
    }

    /**
     * The keys a phone deserves, from its cameras alone.
     *
     * A logical back camera (the Pixel 7's "0" fuses 2, 3 and 4) is ONE camera with several stops along its zoom
     * ratio: 1x is the camera itself; each physical camera behind it is a stop at its focal length over the main's
     * (the Pixel 7's ultra wide, 16.8 mm over 25 mm = 0.67, which is exactly CONTROL_ZOOM_RATIO_RANGE's lower end);
     * a physical camera with the main's own focal length on a smaller sensor is the main sensor's centre crop, not
     * a telephoto (the Pixel 7's "4": 6.81 mm on 4.9 mm instead of 9.8 mm = the 2x), and it says so. A zoom range
     * that starts under 1 without a physical camera to show it still means an ultra wide is there. A front camera
     * is one key, whatever crops it has inside (the Pixel 7's 5 and 6 are one sensor). A camera in the list that is
     * a physical member of a logical one is not offered twice.
     */
    fun plan(cams: Map<String, Cam>, listed: List<String>): List<Lens> {
        val members = listed.mapNotNull { cams[it] }.flatMap { it.physicalIds }.toSet()
        val out = mutableListOf<Lens>()
        var fronts = 0
        for (id in listed) {
            val c = cams[id] ?: continue
            if (!c.usable || id in members) continue
            fun stop(zoom: Float, word: String, sensor: Cam?, label: String = ratioLabel(zoom)) = Lens(
                id = id, physicalId = null, facing = c.facing, focalLengthMm = (sensor ?: c).focalMm,
                equivalentMm = Math.round(c.equivalent * zoom), isLogical = c.physicalIds.isNotEmpty(),
                maxResolution = (sensor ?: c).maxResolution, aperture = (sensor ?: c).aperture,
                megapixels = (sensor ?: c).megapixels, canFocus = (sensor ?: c).minFocus > 0f,
                zoom = zoom, keyLabel = label, keySub = word, sensorId = sensor?.id
            )
            when (c.facing) {
                "Front" -> {
                    fronts++
                    out += stop(1f, "", null, if (fronts == 1) "front" else "front $fronts")
                }
                "Back" -> {
                    val stops = mutableListOf(stop(1f, "main", null))
                    val main = c
                    for (pid in c.physicalIds) {
                        val p = cams[pid] ?: continue
                        if (main.equivalent <= 0f || p.equivalent <= 0f) continue
                        val ratio = p.equivalent / main.equivalent
                        val sameGlass = kotlin.math.abs(p.focalMm - main.focalMm) < 0.05f
                        val stopAt = when {
                            ratio < 0.95f -> if (c.hasZoom) maxOf(ratio, c.zoomMin) else continue
                            ratio > 1.05f -> if (c.hasZoom && ratio <= c.zoomMax + 0.01f) ratio else continue
                            else -> continue    // the main itself
                        }
                        val word = when { ratio < 0.95f -> "ultra wide"; sameGlass -> "crop"; else -> "tele" }
                        // v224: a lens with its own glass is opened as that physical camera. Measured on the Pixel 7
                        // (13.12.2026): CONTROL_ZOOM_RATIO 0.67 on the logical camera was accepted and the HAL stayed
                        // on the main sensor (4K, HLG asked, the GPU stage's surfaces): no wider picture. A crop of the
                        // main sensor stays a zoom ratio (2x crops for real, with no new session).
                        stops += if (sameGlass) stop(stopAt, word, p) else stop(stopAt, word, p).copy(physicalId = p.id)
                    }
                    if (c.zoomMin < 0.95f && stops.none { it.zoom < 0.95f }) stops += stop(c.zoomMin, "ultra wide", null).copy(canFocus = false)
                    out += stops.sortedBy { it.zoom }.fold(mutableListOf<Lens>()) { acc, l ->
                        if (acc.none { kotlin.math.abs(it.zoom - l.zoom) < 0.1f }) acc += l; acc
                    }
                }
                else -> out += stop(1f, "external", null, "ext")
            }
        }
        // back first, wide to long; then the front; then anything else
        return out.sortedWith(compareBy({ when (it.facing) { "Back" -> 0; "Front" -> 1; else -> 2 } }, { it.zoom }))
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.R)
    private fun stops(manager: CameraManager): List<Lens> {
        val listed = manager.cameraIdList.toList()
        val cams = mutableMapOf<String, Cam>()
        fun read(id: String): Cam? = cams[id] ?: runCatching {
            val c = manager.getCameraCharacteristics(id)
            val caps = c.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES) ?: IntArray(0)
            val logical = caps.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_LOGICAL_MULTI_CAMERA)
            val zoom = c.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE)
            val largest = c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                ?.getOutputSizes(android.graphics.ImageFormat.JPEG)?.maxByOrNull { it.width.toLong() * it.height }
            Cam(
                id = id,
                facing = when (c.get(CameraCharacteristics.LENS_FACING)) {
                    CameraCharacteristics.LENS_FACING_FRONT -> "Front"; CameraCharacteristics.LENS_FACING_BACK -> "Back"; else -> "External"
                },
                focalMm = c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull() ?: 0f,
                sensorWidthMm = c.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)?.width ?: 0f,
                zoomMin = zoom?.lower ?: 1f, zoomMax = zoom?.upper ?: 1f,
                physicalIds = if (logical) c.physicalCameraIds.toList() else emptyList(),
                minFocus = c.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f,
                aperture = c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)?.minOrNull() ?: 0f,
                megapixels = largest?.let { Math.round(it.width.toLong() * it.height / 1_000_000.0).toInt() } ?: 0,
                maxResolution = largest?.let { "${it.width}x${it.height}" } ?: "unknown",
                usable = caps.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_BACKWARD_COMPATIBLE)
            ).also { cams[id] = it }
        }.onFailure { Log.w(TAG, "camera $id", it) }.getOrNull()
        for (id in listed) read(id)?.physicalIds?.forEach { read(it) }
        // a phone whose cameras answer no zoom ratio at all gets the old list
        if (cams.values.none { it.hasZoom }) return emptyList()
        return plan(cams, listed).also { stops ->
            Log.i(TAG, "stops: " + stops.joinToString { "${it.label} [${it.id}@${it.zoom}${it.sensorId?.let { s -> " via $s" } ?: ""}]" })
        }
    }

    private const val TAG = "CameraCatalogue"
}
