package dji.sampleV5.aircraft

import kotlin.math.max
import kotlin.math.min

var trackingActive: Boolean = false

class PidController(
    private var kp: Double,
    private var ki: Double,
    private var kd: Double,
    private var maxOutput: Double,
    private var maxIntegral: Double,
    private var refreshRate: Double
) {
    private var prevError: Double = 0.0
    private var integral: Double = 0.0
    private var lastTimeMs: Long = 0

    fun setGains(kp: Double, ki: Double, kd: Double) {
        this.kp = kp
        this.ki = ki
        this.kd = kd
    }

    fun setMaxOutput(maxOutput: Double) {
        this.maxOutput = maxOutput
    }

    fun setMaxIntegral(maxIntegral: Double) {
        this.maxIntegral = maxIntegral
    }

    fun compute(error: Double, currentTimeMs: Long): Double {
        var dt: Double = 1.0 / refreshRate
        if (lastTimeMs != 0L && currentTimeMs > lastTimeMs) {
            dt = (currentTimeMs - lastTimeMs) / 1000.0
        }
        lastTimeMs = currentTimeMs

        val pTerm = kp * error

        integral += error * dt
        integral = max(-maxIntegral, min(maxIntegral, integral))
        val iTerm = ki * integral

        val derivative = (error - prevError) / dt
        prevError = error
        val dTerm = kd * derivative

        val output = pTerm + iTerm + dTerm
        return max(-maxOutput, min(maxOutput, output))
    }

    fun reset() {
        prevError = 0.0
        integral = 0.0
        lastTimeMs = 0
    }
}
