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
    private var targetFeature: FloatArray? = null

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
                targetFeature = detector.extractFeature(bitmap, initialTarget.rect)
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

        if (targetFeature != null) {
            for (box in targets) {
                val feature = detector.extractFeature(bitmap, box.rect)
                if (feature != null) {
                    val sim = detector.cosineSimilarity(targetFeature!!, feature)
                    if (sim > bestSim) {
                        bestSim = sim
                        selectedBox = box
                    }
                }
            }
        }
        lastReidTimeMs = SystemClock.uptimeMillis() - startTime

        if (selectedBox == null) {
            val maxIouBox = targets.maxByOrNull { calculateIoU(it.rect, trackedRect) }
            val maxIou = maxIouBox?.let { calculateIoU(it.rect, trackedRect) } ?: 0f
            if (maxIou > 0f) {
                selectedBox = maxIouBox
            }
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
            // Return predicted box with default values if missed but not yet reset
            return TargetBox(kalmanFilter.currentEstimateRect(), "Target", 1.0f)
        }
    }

    fun reset() {
        kFilter = null
        missedFrames = 0
        lastTimeMs = 0L
        targetFeature = null
    }
}