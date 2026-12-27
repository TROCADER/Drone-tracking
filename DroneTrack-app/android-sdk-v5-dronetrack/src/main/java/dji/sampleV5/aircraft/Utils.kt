package dji.sampleV5.aircraft

import dji.sdk.keyvalue.value.common.RectF
import kotlin.math.atan
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.math.tan

var trackingActive: Boolean = false
var followActive: Boolean = false

const val aspectRatio: Double = 16.0 / 9.0
const val diagFOV: Double = 82.1
const val verticalFOV = 42.80
const val horizontalFOV = 69.73

// https://www.litchiutilities.com/docs/fov.php
val vertFOV: Double =
    2 * atan(tan(diagFOV / 2.0) / sqrt(1.0 + aspectRatio.pow(2.0)))
val horizFOV: Double =
    2 * atan(aspectRatio * (diagFOV / 2.0) / sqrt(1.0 + aspectRatio.pow(2.0)))

class PidController(
    private var kp: Double,
    private var ki: Double,
    private var kd: Double,
    private var minOutput: Double,
    private var maxOutput: Double,
    private var maxIntegral: Double,
    private var refreshRate: Double
) {
    constructor(
        kp: Double,
        ki: Double,
        kd: Double,
        maxOutput: Double,
        maxIntegral: Double,
        refreshRate: Double
    ) : this(kp, ki, kd, -maxOutput, maxOutput, maxIntegral, refreshRate)

    private var prevError: Double = 0.0
    private var integral: Double = 0.0
    private var lastTimeMs: Long = 0

    fun setGains(kp: Double, ki: Double, kd: Double) {
        this.kp = kp
        this.ki = ki
        this.kd = kd
    }

    fun setMaxOutput(minOutput: Double, maxOutput: Double) {
        this.minOutput = minOutput
        this.maxOutput = maxOutput
    }

    fun setOutputLimits(minOutput: Double, maxOutput: Double) {
        this.minOutput = minOutput
        this.maxOutput = maxOutput
    }

    fun setMaxIntegral(maxIntegral: Double) {
        this.maxIntegral = maxIntegral
    }

    fun compute(error: Double, currentTimeMs: Long): Double {
        val isFirstSample = lastTimeMs == 0L
        var dt: Double = 1.0 / refreshRate
        if (!isFirstSample && currentTimeMs > lastTimeMs) {
            dt = (currentTimeMs - lastTimeMs) / 1000.0
        }
        lastTimeMs = currentTimeMs

        val pTerm = kp * error

        integral += error * dt
        integral = max(-maxIntegral, min(maxIntegral, integral))
        val iTerm = ki * integral

        val derivative = if (isFirstSample) {
            0.0
        } else {
            (error - prevError) / dt
        }
        prevError = error
        val dTerm = kd * derivative

        val output = pTerm + iTerm + dTerm
        return max(minOutput, min(maxOutput, output))
    }

    fun reset() {
        prevError = 0.0
        integral = 0.0
        lastTimeMs = 0
    }
}

fun calculateIoU(a: RectF, b: RectF): Float {
    val aLeft = a.left ?: 0.0
    val aTop = a.top ?: 0.0
    val aRight = a.right ?: 0.0
    val aBottom = a.bottom ?: 0.0

    val bLeft = b.left ?: 0.0
    val bTop = b.top ?: 0.0
    val bRight = b.right ?: 0.0
    val bBottom = b.bottom ?: 0.0

    val x1 = max(aLeft, bLeft)
    val y1 = max(aTop, bTop)
    val x2 = min(aRight, bRight)
    val y2 = min(aBottom, bBottom)

    val intersectionArea = max(0.0, x2 - x1) * max(0.0, y2 - y1)
    val areaA = max(0.0, aRight - aLeft) * max(0.0, aBottom - aTop)
    val areaB = max(0.0, bRight - bLeft) * max(0.0, bBottom - bTop)

    val unionArea = areaA + areaB - intersectionArea
    if (unionArea <= 0) return 0.0f
    return (intersectionArea / unionArea).toFloat()
}

fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
    var dot = 0.0f
    var normA = 0.0f
    var normB = 0.0f
    for (i in a.indices) {
        dot += a[i] * b[i]
        normA += a[i] * a[i]
        normB += b[i] * b[i]
    }
    return (dot / (sqrt(normA.toDouble()) * sqrt(normB.toDouble()))).toFloat()
}