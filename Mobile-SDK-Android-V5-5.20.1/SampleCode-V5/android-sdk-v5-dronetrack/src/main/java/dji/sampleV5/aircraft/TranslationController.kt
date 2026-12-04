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

    val DEFAULT_PITCH_KP: Double = 50.0
    val DEFAULT_PITCH_KI: Double = 0.0
    val DEFAULT_PITCH_KD: Double = 0.0

    val DEFAULT_ROLL_KP: Double = 50.0
    val DEFAULT_ROLL_KI: Double = 0.0
    val DEFAULT_ROLL_KD: Double = 0.0

    val DEFAULT_YAW_KP: Double = 50.0
    val DEFAULT_YAW_KI: Double = 0.0
    val DEFAULT_YAW_KD: Double = 0.0

    val DEFAULT_ASCENT_KP: Double = 50.0
    val DEFAULT_ASCENT_KI: Double = 0.0
    val DEFAULT_ASCENT_KD: Double = 0.0

    val DEFAULT_DESCENT_KP: Double = 50.0
    val DEFAULT_DESCENT_KI: Double = 0.0
    val DEFAULT_DESCENT_KD: Double = 0.0
    private val pidControllerTranslationPitch = PidController(DEFAULT_PITCH_KP, DEFAULT_PITCH_KI, DEFAULT_PITCH_KD, maxHorizontalSpeed, maxIntegral, refreshRate)
    private val pidControllerTranslationRoll = PidController(DEFAULT_ROLL_KP, DEFAULT_ROLL_KI, DEFAULT_ROLL_KD, maxHorizontalSpeed, maxIntegral, refreshRate)
    private val pidControllerTranslationYaw = PidController(DEFAULT_YAW_KP, DEFAULT_YAW_KI, DEFAULT_YAW_KD, maxHorizontalSpeed, maxIntegral, refreshRate)
    private val pidControllerVerticalAscent = PidController(DEFAULT_ASCENT_KP, DEFAULT_ASCENT_KI, DEFAULT_ASCENT_KD, maxAscentSpeed, maxIntegral, refreshRate)
    private val pidControllerVerticalDescent = PidController(DEFAULT_DESCENT_KP, DEFAULT_DESCENT_KI, DEFAULT_DESCENT_KD, maxDescentSpeed, maxIntegral, refreshRate)


    var kpPitch: Double = DEFAULT_PITCH_KP
        set(value) {
            field = max(0.0, value)
            pidControllerTranslationPitch.setGains(field, kiPitch, kdPitch)
        }
    var kiPitch: Double = DEFAULT_PITCH_KI
        set(value) {
            field = max(0.0, value)
            pidControllerTranslationPitch.setGains(kpPitch, field, kdPitch)
        }
    var kdPitch: Double = DEFAULT_PITCH_KD
        set(value) {
            field = max(0.0, value)
            pidControllerTranslationPitch.setGains(kpPitch, kiPitch, field)
        }

    var kpRoll: Double = DEFAULT_ROLL_KP
        set(value) {
            field = max(0.0, value)
            pidControllerTranslationRoll.setGains(field, kiRoll, kdRoll)
        }
    var kiRoll: Double = DEFAULT_ROLL_KI
        set(value) {
            field = max(0.0, value)
            pidControllerTranslationRoll.setGains(kpRoll, field, kdRoll)
        }
    var kdRoll: Double = DEFAULT_ROLL_KD
        set(value) {
            field = max(0.0, value)
            pidControllerTranslationRoll.setGains(kpRoll, kiRoll, field)
        }

    var kpYaw: Double = DEFAULT_YAW_KP
        set(value) {
            field = max(0.0, value)
            pidControllerTranslationYaw.setGains(field, kiYaw, kdYaw)
        }
    var kiYaw: Double = DEFAULT_YAW_KI
        set(value) {
            field = max(0.0, value)
            pidControllerTranslationYaw.setGains(kpYaw, field, kdYaw)
        }
    var kdYaw: Double = DEFAULT_YAW_KD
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
        // Pitch and Roll are swapped due to how the coordinates in BODY-mode are defined
        // There probably is some more elegant solution to this, but appears to work atm.
        // https://developer.dji.com/doc/mobile-sdk-tutorial/en/basic-introduction/basic-concepts/flight-control.html
        param.roll = pitchSpeed
        param.pitch = rollSpeed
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