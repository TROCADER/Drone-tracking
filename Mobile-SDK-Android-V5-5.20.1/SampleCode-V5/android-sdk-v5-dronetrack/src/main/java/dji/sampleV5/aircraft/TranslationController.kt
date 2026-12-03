package dji.sampleV5.aircraft

import kotlin.math.max
import dji.sampleV5.aircraft.Detector.TargetBox
import dji.sdk.keyvalue.value.flightcontroller.VirtualStickFlightControlParam
import dji.sdk.keyvalue.value.flightcontroller.RollPitchControlMode
import dji.sdk.keyvalue.value.flightcontroller.YawControlMode
import dji.sdk.keyvalue.value.flightcontroller.VerticalControlMode
import dji.sdk.keyvalue.value.flightcontroller.FlightCoordinateSystem
import dji.v5.manager.aircraft.virtualstick.VirtualStickManager

class TranslationController(val activity: CameraActivity) {
    private val TAG = "TranslationController"

    val refreshRate: Double = 25.0 // # Hz

    val maxDegPitchUp: Double = 40.0
    val maxDegPitchDown: Double = -40.0

    // Assumed, no specification
    val maxDegRollLeft: Double = -40.0
    val maxDegRollRight: Double = 40.0

    // TODO: No limit
    val maxDegYawLeft: Double = -0.0
    val maxDegYawRight: Double = 0.0

    val maxAscentSpeed: Double = 5.0 // m/s
    val maxDescentSpeed: Double = 3.5 // m/s
    val maxHorizontalSpeed: Double = 16.0 // m/s

    private var maxIntegral: Double = 10.0
    private var deadZone: Double = 0.05 // % of screen dimensions

    private val pidControllerTranslationPitch = PidController(100.0, 0.0, 0.0, maxHorizontalSpeed, maxIntegral, refreshRate)
    private val pidControllerTranslationRoll = PidController(100.0, 0.0, 0.0, maxHorizontalSpeed, maxIntegral, refreshRate)
    private val pidControllerTranslationYaw = PidController(100.0, 0.0, 0.0, maxHorizontalSpeed, maxIntegral, refreshRate)
    private val pidControllerVerticalAscent = PidController(100.0, 0.0, 0.0, maxAscentSpeed, maxIntegral, refreshRate)
    private val pidControllerVerticalDescent = PidController(100.0, 0.0, 0.0, maxDescentSpeed, maxIntegral, refreshRate)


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
        
        val param = VirtualStickFlightControlParam()
        param.pitch = pitchSpeed
        param.roll = rollSpeed
        param.yaw = yawSpeed
        param.verticalThrottle = 0.0
        param.rollPitchControlMode = RollPitchControlMode.VELOCITY
        param.yawControlMode = YawControlMode.ANGULAR_VELOCITY
        param.verticalControlMode = VerticalControlMode.VELOCITY
        param.rollPitchCoordinateSystem = FlightCoordinateSystem.BODY

        VirtualStickManager.getInstance().sendVirtualStickAdvancedParam(param)
    }

    var isFollowing: Boolean = false
        private set
    
    private var initialTargetHeight: Float? = null

    fun enableFollowing(initialBox: TargetBox) {
        val top = initialBox.rect.top ?: 0.0
        val bottom = initialBox.rect.bottom ?: 0.0
        initialTargetHeight = (bottom - top).toFloat()
        isFollowing = true
        reset()
    }

    fun disableFollowing() {
        isFollowing = false
        initialTargetHeight = null
        reset()
        sendTranslationSpeed(0.0, 0.0, 0.0)
    }

    fun update(currentBox: TargetBox?) {
        if (!isFollowing) return
        val targetHeight = initialTargetHeight ?: return
        
        if (currentBox == null) {
            // Target lost, stop translation
            sendTranslationSpeed(0.0, 0.0, 0.0)
            return
        }

        val top = currentBox.rect.top ?: 0.0
        val bottom = currentBox.rect.bottom ?: 0.0
        val currentHeight = (bottom - top).toFloat()
        val error = targetHeight - currentHeight
        
        val currentTimeMs = System.currentTimeMillis()
        val pitchSpeed = pidControllerTranslationPitch.compute(error.toDouble(), currentTimeMs)

        // TODO: Add yaw and roll
        sendTranslationSpeed(pitchSpeed, 0.0, 0.0)
    }
}