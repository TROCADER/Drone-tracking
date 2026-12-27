package dji.sampleV5.aircraft

import dji.sampleV5.aircraft.Detector.TargetBox
import android.graphics.Bitmap
import android.os.SystemClock
import org.jetbrains.kotlinx.multik.api.mk
import org.jetbrains.kotlinx.multik.api.ndarray

typealias TargetFeature = FloatArray

class Tracker {
    private var kFilter: Kalman? = null
    private var missedFrames = 0
    private val maxMissedFrames = 15

    var motionCompActive: Boolean = false

    private var lastTimeMs = 0L
    private var prevGimbalPitchDeg: Double? = null
    private var prevGimbalYawDeg: Double? = null
    var lastReidTimeMs = 0L

    private val gallery = ReIDGallery()

    private fun wrapAngleDeg(deg: Double): Double {
        return ((deg + 180.0) % 360.0 + 360.0) % 360.0 - 180.0
    }

    fun track(
        targets: List<TargetBox>,
        gimbalPitchDeg: Double? = null,
        gimbalYawDeg: Double? = null
    ): TargetBox? {
        val currentTimeMs = System.currentTimeMillis()
        val rawDt = if (lastTimeMs > 0) (currentTimeMs - lastTimeMs) / 1000.0 else 0.1
        val actualDt = rawDt.coerceIn(1e-3, 0.5)
        lastTimeMs = currentTimeMs

        if (kFilter == null) {
            if (targets.isNotEmpty()) {
                val initialTarget = targets.maxByOrNull { it.score } ?: targets.first()
                kFilter = Kalman(initialTarget.rect)
                missedFrames = 0
                prevGimbalPitchDeg = gimbalPitchDeg
                prevGimbalYawDeg = gimbalYawDeg
                val startTime = SystemClock.uptimeMillis()
                gallery.addToGallery( initialTarget.featureVector, Long.MAX_VALUE)
                lastReidTimeMs = SystemClock.uptimeMillis() - startTime
                return initialTarget
            }
            return null
        }

        val kalmanFilter = kFilter!!

        val deltaPitchDeg = if (gimbalPitchDeg != null && prevGimbalPitchDeg != null) {
            gimbalPitchDeg - prevGimbalPitchDeg!!
        } else {
            0.0
        }
        val deltaYawDeg = if (gimbalYawDeg != null && prevGimbalYawDeg != null) {
            wrapAngleDeg(gimbalYawDeg - prevGimbalYawDeg!!)
        } else {
            0.0
        }
        if (gimbalPitchDeg != null) prevGimbalPitchDeg = gimbalPitchDeg
        if (gimbalYawDeg != null) prevGimbalYawDeg = gimbalYawDeg

        val u = if (motionCompActive && (deltaPitchDeg != 0.0 || deltaYawDeg != 0.0)) {
            val topVelocity = (deltaPitchDeg / verticalFOV) / actualDt
            val leftVelocity = (-deltaYawDeg / horizontalFOV) / actualDt
            mk.ndarray(mk[topVelocity, leftVelocity])
        } else {
            null
        }

        kalmanFilter.updateTimeStep(actualDt)
        kalmanFilter.predict(u)

        val startTime = SystemClock.uptimeMillis()
        val selection = selectTargetBox(targets)
        lastReidTimeMs = SystemClock.uptimeMillis() - startTime

        if (selection != null) {
            val (selectedBox, bestFeature) = selection;
            return applySelectionToTrack(kalmanFilter, selectedBox, bestFeature)
        } else {
            missedFrames++
            if (missedFrames > maxMissedFrames) {
                reset()
                return null
            }
            return TargetBox(kalmanFilter.currentEstimateRect(), "Target", 1.0f, null)
        }
    }

    private fun applySelectionToTrack(
        kalmanFilter: Kalman,
        selectedBox: TargetBox,
        bestFeature: TargetFeature
    ): TargetBox {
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

        //FIXME: Deeply sus
        gallery.addToGallery(bestFeature, SystemClock.uptimeMillis())


        return TargetBox(
            kalmanFilter.currentEstimateRect(),
            selectedBox.label,
            selectedBox.score,
            bestFeature
        )
    }

    private fun selectTargetBox(
        targets: List<TargetBox>,
    ): Pair<TargetBox, TargetFeature>? {
        //TODO: We should probobly error here. This should
        //      never be called with uninitalized Kalman filter
        if (gallery.isEmpty()) {
            return null;
        }

        var selectedBox: TargetBox? = null
        var bestSim = -1.0f

        var bestFeature: TargetFeature? = null

        for (box in targets) {
            val feature = box.featureVector ?: continue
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

        //TODO: Replace with linear assignment solution
        if (bestSim > 0.0f) {
            if (bestSim in 0.80f..0.95f && bestFeature != null) {
                gallery.addToGallery(bestFeature, SystemClock.uptimeMillis())
            }
        } else if (selectedBox != null) {
            val fallbackFeature = bestFeature;
            gallery.addToGallery(fallbackFeature, SystemClock.uptimeMillis())
        }

        if (selectedBox != null){
            return Pair(selectedBox, bestFeature!!)
        } else {
            return null
        }
    }


    fun reset() {
        kFilter = null
        missedFrames = 0
        lastTimeMs = 0L
        prevGimbalPitchDeg = null
        prevGimbalYawDeg = null
        gallery.resetGallery()
    }
}