package dji.sampleV5.aircraft

import dji.sampleV5.aircraft.Detector.TargetBox
import android.graphics.Bitmap
import android.os.SystemClock
import org.jetbrains.kotlinx.multik.api.mk
import org.jetbrains.kotlinx.multik.api.ndarray
import kotlin.math.atan
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.math.pow

typealias TargetFeature = FloatArray

class Tracker {
    private var kFilter: Kalman? = null
    private var missedFrames = 0
    private val maxMissedFrames = 15

    private val aspectRatio: Double = 16.0 / 9.0
    private val diagFOV: Double = 82.1
    private val verticalFOV = 42.80
    private val horizontalFOV = 69.73
    var motionCompActive: Boolean = false

    // https://www.litchiutilities.com/docs/fov.php
    private val vertFOV: Double =
        2 * atan(tan(diagFOV / 2.0) / sqrt(1.0 + aspectRatio.pow(2.0)))
    private val horizFOV: Double =
        2 * atan(aspectRatio * (diagFOV / 2.0) / sqrt(1.0 + aspectRatio.pow(2.0)))
    private var lastTimeMs = 0L
    var lastReidTimeMs = 0L

    private val gallery = ReIDGallery()

    fun track(
        targets: List<TargetBox>,
        bitmap: Bitmap,
        detector: Detector,
        gimbalPitchSpeed: Double = 0.0,
        gimbalYawSpeed: Double = 0.0,
        gimbalRollSpeed: Double = 0.0
    ): TargetBox? {
        val currentTimeMs = System.currentTimeMillis()
        val actualDt = if (lastTimeMs > 0) (currentTimeMs - lastTimeMs) / 1000.0 else 0.1
        lastTimeMs = currentTimeMs

        if (kFilter == null) {
            if (targets.isNotEmpty()) {
                val initialTarget = targets.maxByOrNull { it.score } ?: targets.first()
                kFilter = Kalman(initialTarget.rect)
                missedFrames = 0
                val startTime = SystemClock.uptimeMillis()
                gallery.addToGallery(detector.extractFeature(bitmap, initialTarget.rect), Long.MAX_VALUE)
                lastReidTimeMs = SystemClock.uptimeMillis() - startTime
                return initialTarget
            }
            return null
        }

        val kalmanFilter = kFilter!!

        val dtRatio = actualDt / 0.1
        val u = if (motionCompActive && (gimbalPitchSpeed != 0.0 || gimbalYawSpeed != 0.0)) {
            val topVelocity = (gimbalPitchSpeed / verticalFOV) * dtRatio
            val leftVelocity = (-gimbalYawSpeed / horizontalFOV) * dtRatio
            mk.ndarray(mk[topVelocity, leftVelocity])
        } else {
            null
        }

        kalmanFilter.updateTimeStep(actualDt)
        kalmanFilter.predict(u)
        val trackedRect = kalmanFilter.currentEstimateRect()

        val startTime = SystemClock.uptimeMillis()
        var selectedBox: TargetBox? = null
        var bestSim = -1.0f

        var bestFeature: TargetFeature? = null

        if (!gallery.isEmpty()) {
            for (box in targets) {
                val feature = detector.extractFeature(bitmap, box.rect) ?: continue
                for (targetFeature in gallery.targetFeatureGallery) {
                    if (targetFeature == null) continue

                    val sim = cosineSimilarity(targetFeature.featureVec, feature)
                    if (sim > bestSim) {
                        bestSim = sim
                        selectedBox = box
                        bestFeature = feature
                    }
                }
            }
        }
        lastReidTimeMs = SystemClock.uptimeMillis() - startTime

        if (bestSim > 0.0f) {
            if (bestSim in 0.80f..0.95f && bestFeature != null) {
                gallery.addToGallery(bestFeature, SystemClock.uptimeMillis())
            }
        } else if (selectedBox != null) {
            val fallbackFeature = detector.extractFeature(bitmap, selectedBox.rect)
            gallery.addToGallery(fallbackFeature, SystemClock.uptimeMillis())
        }

        if (selectedBox != null) {
            kalmanFilter.update(
                mk.ndarray(
                    mk[
                        selectedBox.rect.top ?: 0.0,
                        selectedBox.rect.left ?: 0.0,
                        (selectedBox.rect.right ?: 0.0) - (selectedBox.rect.left ?: 0.0),
                        (selectedBox.rect.bottom ?: 0.0) - (selectedBox.rect.top ?: 0.0)
                    ]
                )
            )
            missedFrames = 0
            
            if (bestFeature != null) {
                gallery.addToGallery(bestFeature, SystemClock.uptimeMillis())
            }

            return TargetBox(
                kalmanFilter.currentEstimateRect(),
                selectedBox.label,
                selectedBox.score
            )
        } else {
            missedFrames++
            if (missedFrames > maxMissedFrames) {
                reset()
                return null
            }
            return TargetBox(kalmanFilter.currentEstimateRect(), "Target", 1.0f)
        }
    }


    fun reset() {
        kFilter = null
        missedFrames = 0
        lastTimeMs = 0L
        gallery.resetGallery()
    }
}