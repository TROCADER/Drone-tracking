package dji.sampleV5.aircraft

import kotlin.math.max

class TranslationController(val activity: CameraActivity) {
    private val TAG = "TranslationController"

    val refreshRate: Double = 10.0 // # Hz

    val maxDegPitchUp: Double = 40.0
    val maxDegPitchDown: Double = -40.0

    // Assumed, no specification
    val maxDegRollLeft: Double = -40.0
    val maxDegRollRight: Double = 40.0

    // TODO: No limit
    val maxDegYawLeft: Double = -0.0
    val maxDegYawRight: Double = 0.0

    private var maxSpeed: Double = 100.0 // degrees/sec
    private var maxIntegral: Double = 10.0
    private var deadZone: Double = 0.05 // % of screen dimensions

    private val pidControllerTranslationPitch = PidController(100.0, 0.0, 0.0, maxSpeed, maxIntegral, refreshRate)
    private val pidControllerTranslationRoll = PidController(100.0, 0.0, 0.0, maxSpeed, maxIntegral, refreshRate)
    private val pidControllerTranslationYaw = PidController(100.0, 0.0, 0.0, maxSpeed, maxIntegral, refreshRate)


    var kpPitch: Double = 100.0
        set(value) {
            field = max(0.0, value)
            pidControllerTranslationPitch.setGains(field, kiPitch, kdPitch)
        }
    var kiPitch: Double = 0.0
        set(value) {
            field = max(0.0, value)
            pidControllerTranslationPitch.setGains(kpPitch, field, kdPitch)
        }
    var kdPitch: Double = 0.0
        set(value) {
            field = max(0.0, value)
            pidControllerTranslationPitch.setGains(kpPitch, kiPitch, field)
        }

    var kpRoll: Double = 100.0
        set(value) {
            field = max(0.0, value)
            pidControllerTranslationRoll.setGains(field, kiRoll, kdRoll)
        }
    var kiRoll: Double = 0.0
        set(value) {
            field = max(0.0, value)
            pidControllerTranslationRoll.setGains(kpRoll, field, kdRoll)
        }
    var kdRoll: Double = 0.0
        set(value) {
            field = max(0.0, value)
            pidControllerTranslationRoll.setGains(kpRoll, kiRoll, field)
        }

    var kpYaw: Double = 100.0
        set(value) {
            field = max(0.0, value)
            pidControllerTranslationYaw.setGains(field, kiYaw, kdYaw)
        }
    var kiYaw: Double = 0.0
        set(value) {
            field = max(0.0, value)
            pidControllerTranslationYaw.setGains(kpYaw, field, kdYaw)
        }
    var kdYaw: Double = 0.0
        set(value) {
            field = max(0.0, value)
            pidControllerTranslationYaw.setGains(kpYaw, kiYaw, field)
        }

    private var currentPitch: Double = 0.0
    private var currentYaw: Double = 0.0
    private var currentRoll: Double = 0.0

    var lastCommandedTranslationPitchSpeed: Double = 0.0
        private set
    var lastCommandedTranslationYawSpeed: Double = 0.0
        private set

    private var isTranslationStateValid = true
    private var lastRunTimestampMs: Long = 0L

    fun reset() {
        pidControllerTranslationPitch.reset()
        pidControllerTranslationRoll.reset()
        pidControllerTranslationYaw.reset()
    }

    private fun sendTranslationSpeed(pitchSpeed: Double, yawSpeed: Double, rollSpeed: Double) {
        lastCommandedTranslationPitchSpeed = pitchSpeed
        lastCommandedTranslationYawSpeed = yawSpeed
        // activity.rotateGimbalBySpeed(pitchSpeed, yawSpeed, rollSpeed)
    }
}