package dji.sampleV5.aircraft

import android.util.Log
import dji.sampleV5.aircraft.Detector.TargetBox
import dji.sdk.keyvalue.key.FlightControllerKey
import dji.sdk.keyvalue.key.GimbalKey
import dji.sdk.keyvalue.key.KeyTools
import dji.sdk.keyvalue.value.flightcontroller.FlightCoordinateSystem
import dji.sdk.keyvalue.value.flightcontroller.RollPitchControlMode
import dji.sdk.keyvalue.value.flightcontroller.VerticalControlMode
import dji.sdk.keyvalue.value.flightcontroller.VirtualStickFlightControlParam
import dji.sdk.keyvalue.value.flightcontroller.YawControlMode
import dji.v5.manager.KeyManager
import dji.v5.manager.aircraft.simulator.SimulatorManager
import dji.v5.manager.aircraft.virtualstick.VirtualStickManager
import dji.v5.manager.aircraft.virtualstick.VirtualStickRange
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sign
import kotlin.math.sin

class TranslationController(val activity: CameraActivity) {
    val PITCH_KP_INTERVAL = 0.5
    val PITCH_KI_INTERVAL = 0.1
    val PITCH_KD_INTERVAL = 0.1

    val ROLL_KP_INTERVAL = 0.5
    val ROLL_KI_INTERVAL = 0.1
    val ROLL_KD_INTERVAL = 0.1

    val YAW_KP_INTERVAL = 0.5
    val YAW_KI_INTERVAL = 0.1
    val YAW_KD_INTERVAL = 0.1

    val VERTICAL_KP_INTERVAL = 0.1
    val VERTICAL_KI_INTERVAL = 0.01
    val VERTICAL_KD_INTERVAL = 0.01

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
    val maxYawSpeed: Double = VirtualStickRange.YAW_CONTROL_MAX_ANGULAR_VELOCITY.toDouble() // deg/s

    val minHeightOverGround: Double = 1.5 // m
    val maxHeightOverGround: Double = 8.0 // m

    private var maxIntegral: Double = 10.0
    private var deadZone: Double = 0.05 // % of screen dimensions
    private var yawDeadZoneDeg: Double = 5.0 // deg (gimbal handles small offsets smoothly)

    private val minSlantRangeRatio: Double = 0.2
    private val maxSlantRangeRatio: Double = 5.0
    private val minValidBoxHeight: Double = 1e-3

    val DEFAULT_PITCH_KP: Double = 10.0
    val DEFAULT_PITCH_KI: Double = 0.0
    val DEFAULT_PITCH_KD: Double = 0.0

    val DEFAULT_ROLL_KP: Double = 10.0
    val DEFAULT_ROLL_KI: Double = 0.0
    val DEFAULT_ROLL_KD: Double = 0.0

    val DEFAULT_YAW_KP: Double = 2.5
    val DEFAULT_YAW_KI: Double = 0.0
    val DEFAULT_YAW_KD: Double = 0.0

    val DEFAULT_VERTICAL_KP: Double = 3.0
    val DEFAULT_VERTICAL_KI: Double = 0.0
    val DEFAULT_VERTICAL_KD: Double = 0.0

    private val pidControllerTranslationPitch = PidController(DEFAULT_PITCH_KP, DEFAULT_PITCH_KI, DEFAULT_PITCH_KD, maxHorizontalSpeed, maxIntegral, refreshRate)
    private val pidControllerTranslationRoll = PidController(DEFAULT_ROLL_KP, DEFAULT_ROLL_KI, DEFAULT_ROLL_KD, maxHorizontalSpeed, maxIntegral, refreshRate)
    private val pidControllerTranslationYaw = PidController(DEFAULT_YAW_KP, DEFAULT_YAW_KI, DEFAULT_YAW_KD, maxYawSpeed, maxIntegral, refreshRate)
    private val pidControllerVertical = PidController(
        DEFAULT_VERTICAL_KP,
        DEFAULT_VERTICAL_KI,
        DEFAULT_VERTICAL_KD,
        -maxDescentSpeed,
        maxAscentSpeed,
        maxIntegral,
        refreshRate
    )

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

    var kpVertical: Double = DEFAULT_VERTICAL_KP
        set(value) {
            field = max(0.0, value)
            pidControllerVertical.setGains(field, kiVertical, kdVertical)
        }
    var kiVertical: Double = DEFAULT_VERTICAL_KI
        set(value) {
            field = max(0.0, value)
            pidControllerVertical.setGains(kpVertical, field, kdVertical)
        }
    var kdVertical: Double = DEFAULT_VERTICAL_KD
        set(value) {
            field = max(0.0, value)
            pidControllerVertical.setGains(kpVertical, kiVertical, field)
        }

    @Volatile
    private var currentGimbalPitchDeg: Double = 0.0
    @Volatile
    private var currentGimbalYawDeg: Double = 0.0
    @Volatile
    private var currentGimbalRollDeg: Double = 0.0
    @Volatile
    private var currentGimbalYawRelativeDeg: Double = 0.0
    @Volatile
    private var isGimbalAttitudeValid: Boolean = false
    @Volatile
    private var isGimbalPitchLimited: Boolean = false

    @Volatile
    private var currentUltrasonicHeightM: Double? = null
    @Volatile
    private var currentBaroAltitudeM: Double? = null

    var lastCommandedTranslationPitchSpeed: Double = 0.0
        private set
    var lastCommandedTranslationYawSpeed: Double = 0.0
        private set
    var lastCommandedVerticalSpeed: Double = 0.0
        private set

    private var isTranslationStateValid = true
    private var lastRunTimestampMs: Long = 0L

    init {
        startListeners()
    }

    private fun startListeners() {
        val keyManager = KeyManager.getInstance()

        val gimbalAttitudeKey = KeyTools.createKey(GimbalKey.KeyGimbalAttitude, activity.gimbal)
        keyManager.listen(gimbalAttitudeKey, this) { _, newValue ->
            if (newValue != null) {
                currentGimbalPitchDeg = newValue.pitch ?: currentGimbalPitchDeg
                currentGimbalYawDeg = newValue.yaw ?: currentGimbalYawDeg
                currentGimbalRollDeg = newValue.roll ?: currentGimbalRollDeg
                isGimbalAttitudeValid = true
            }
        }

        val gimbalYawRelativeKey = KeyTools.createKey(GimbalKey.KeyYawRelativeToAircraftHeading, activity.gimbal)
        keyManager.listen(gimbalYawRelativeKey, this) { _, newValue ->
            if (newValue != null) {
                currentGimbalYawRelativeDeg = newValue
            }
        }

        val gimbalLimitKey = KeyTools.createKey(GimbalKey.KeyLimitationState, activity.gimbal)
        keyManager.listen(gimbalLimitKey, this) { _, newValue ->
            if (newValue != null) {
                isGimbalPitchLimited = newValue.pitch ?: false
            }
        }

        val ultrasonicHeightKey = KeyTools.createKey(FlightControllerKey.KeyUltrasonicHeight)
        keyManager.listen(ultrasonicHeightKey, this) { _, newValue ->
            if (newValue != null) {
                // KeyUltrasonicHeight is reported in decimeters
                currentUltrasonicHeightM = newValue / 10.0
            }
        }

        val altitudeKey = KeyTools.createKey(FlightControllerKey.KeyAltitude)
        keyManager.listen(altitudeKey, this) { _, newValue ->
            if (newValue != null) {
                currentBaroAltitudeM = newValue
            }
        }
    }

    fun cleanup() {
        KeyManager.getInstance().cancelListen(this)
    }

    fun reset() {
        pidControllerTranslationPitch.reset()
        pidControllerTranslationRoll.reset()
        pidControllerTranslationYaw.reset()
        pidControllerVertical.reset()
    }

    private fun getCurrentHeightOverGroundM(): Double? {
        val simEnabled = SimulatorManager.getInstance().isSimulatorEnabled
        if (!simEnabled) {
            val ultrasonic = currentUltrasonicHeightM
            if (ultrasonic != null && ultrasonic > 0.0) {
                return ultrasonic
            }
        }
        return currentBaroAltitudeM
    }

    private fun computeEffectiveTargetPitchDeg(box: TargetBox): Double {
        val top = box.rect.top ?: 0.0
        val bottom = box.rect.bottom ?: 0.0
        val targetCenterY = (top + bottom) / 2.0
        // targetCenterY > 0.5 means target is below frame center (Y counted downwards)
        return currentGimbalPitchDeg - (targetCenterY - 0.5) * verticalFOV
    }

    private fun computeEffectiveTargetYawDeg(box: TargetBox): Double {
        val left = box.rect.left ?: 0.0
        val right = box.rect.right ?: 0.0
        val targetCenterX = (left + right) / 2.0
        // targetCenterX > 0.5 means target is right of frame center (positive = clockwise yaw)
        return currentGimbalYawRelativeDeg + (targetCenterX - 0.5) * horizontalFOV
    }

    private fun sendTranslationSpeed(
        pitchSpeed: Double,
        yawSpeed: Double,
        rollSpeed: Double,
        verticalSpeed: Double = 0.0
    ) {
        val clampedYawSpeed = yawSpeed.coerceIn(
            VirtualStickRange.YAW_CONTROL_MIN_ANGULAR_VELOCITY.toDouble(),
            VirtualStickRange.YAW_CONTROL_MAX_ANGULAR_VELOCITY.toDouble()
        )
        val clampedVerticalSpeed = verticalSpeed.coerceIn(
            VirtualStickRange.VERTICAL_CONTROL_MIN_VELOCITY.toDouble(),
            VirtualStickRange.VERTICAL_CONTROL_MAX_VELOCITY.toDouble()
        )
        lastCommandedTranslationPitchSpeed = pitchSpeed
        lastCommandedTranslationYawSpeed = clampedYawSpeed
        lastCommandedVerticalSpeed = clampedVerticalSpeed

        val param = VirtualStickFlightControlParam()
        // Pitch and Roll are swapped due to how the coordinates in BODY-mode are defined
        // There probably is some more elegant solution to this, but appears to work atm.
        // https://developer.dji.com/doc/mobile-sdk-tutorial/en/basic-introduction/basic-concepts/flight-control.html
        param.roll = pitchSpeed
        param.pitch = rollSpeed
        param.yaw = clampedYawSpeed
        param.verticalThrottle = clampedVerticalSpeed
        param.rollPitchControlMode = RollPitchControlMode.VELOCITY
        param.yawControlMode = YawControlMode.ANGULAR_VELOCITY
        param.verticalControlMode = VerticalControlMode.VELOCITY
        param.rollPitchCoordinateSystem = FlightCoordinateSystem.BODY

        VirtualStickManager.getInstance().sendVirtualStickAdvancedParam(param)
    }

    var isFollowing: Boolean = false
        private set

    private var initialTargetHeight: Float? = null
    private var initialNormalizedHeight: Double? = null

    fun enableFollowing(initialBox: TargetBox) {
        val top = initialBox.rect.top ?: 0.0
        val bottom = initialBox.rect.bottom ?: 0.0
        initialTargetHeight = (bottom - top).toFloat()
        initialNormalizedHeight = if (isGimbalAttitudeValid) {
            val initialPitchDeg = computeEffectiveTargetPitchDeg(initialBox)
            sin(Math.toRadians(-initialPitchDeg))
        } else {
            null
        }
        isFollowing = true
        reset()
    }

    fun disableFollowing() {
        isFollowing = false
        initialTargetHeight = null
        initialNormalizedHeight = null
        reset()
        sendTranslationSpeed(0.0, 0.0, 0.0, 0.0)
    }

    fun update(currentBox: TargetBox?) {
        if (!isFollowing) return
        val targetHeight = initialTargetHeight ?: return

        if (currentBox == null) {
            reset()
            sendTranslationSpeed(0.0, 0.0, 0.0, 0.0)
            return
        }

        val top = currentBox.rect.top ?: 0.0
        val bottom = currentBox.rect.bottom ?: 0.0
        val currentHeight = (bottom - top).toFloat()
        val heightError = targetHeight - currentHeight

        val currentTimeMs = System.currentTimeMillis()
        val pitchSpeed = pidControllerTranslationPitch.compute(heightError.toDouble(), currentTimeMs)

        val targetCenterX = ((currentBox.rect.left ?: 0.0) + (currentBox.rect.right ?: 0.0)) / 2.0
        val boxYawDeg = (targetCenterX - 0.5) * horizontalFOV
        val effectiveYawDeg = computeEffectiveTargetYawDeg(currentBox)
        var yawSpeed = 0.0
        if (abs(effectiveYawDeg) < yawDeadZoneDeg) {
            pidControllerTranslationYaw.reset()
        } else {
            val yawErrorDeg = effectiveYawDeg - sign(effectiveYawDeg) * yawDeadZoneDeg
            yawSpeed = pidControllerTranslationYaw.compute(yawErrorDeg, currentTimeMs)
        }
        Log.d(
            TAG,
            "Yaw: gimbalRelYaw=%.2f boxYaw=%.2f effYaw=%.2f cmd=%.2f".format(
                currentGimbalYawRelativeDeg,
                boxYawDeg,
                effectiveYawDeg,
                yawSpeed
            )
        )

        var verticalSpeed = 0.0
        if (isGimbalPitchLimited) {
            pidControllerVertical.reset()
            Log.w(TAG, "Gimbal pitch at physical limit ($currentGimbalPitchDeg deg), pausing vertical control")
        } else if (isGimbalAttitudeValid && currentHeight > minValidBoxHeight && targetHeight > minValidBoxHeight) {
            val effectivePitchDeg = computeEffectiveTargetPitchDeg(currentBox)
            val slantRangeRatio = (targetHeight.toDouble() / currentHeight.toDouble())
                .coerceIn(minSlantRangeRatio, maxSlantRangeRatio)
            val currentNormalizedHeight = slantRangeRatio * sin(Math.toRadians(-effectivePitchDeg))
            val referenceHeight = initialNormalizedHeight
            if (referenceHeight == null) {
                initialNormalizedHeight = currentNormalizedHeight
            } else {
                val verticalError = referenceHeight - currentNormalizedHeight

                if (abs(verticalError) < deadZone) {
                    pidControllerVertical.reset()
                } else {
                    verticalSpeed = pidControllerVertical.compute(verticalError, currentTimeMs)
                }

                Log.d(
                    TAG,
                    "Vertical: gimbalPitch=%.2f effPitch=%.2f ratio=%.2f err=%.3f cmd=%.2f h=%.2f".format(
                        currentGimbalPitchDeg,
                        effectivePitchDeg,
                        slantRangeRatio,
                        verticalError,
                        verticalSpeed,
                        getCurrentHeightOverGroundM() ?: Double.NaN
                    )
                )
            }
        }

        val heightOverGround = getCurrentHeightOverGroundM()
        if (heightOverGround != null) {
            if (heightOverGround <= minHeightOverGround && verticalSpeed < 0.0) {
                verticalSpeed = 0.0
                pidControllerVertical.reset()
                Log.w(TAG, "Min height reached ($heightOverGround m <= $minHeightOverGround m), blocking descent")
            } else if (heightOverGround >= maxHeightOverGround && verticalSpeed > 0.0) {
                verticalSpeed = 0.0
                pidControllerVertical.reset()
                Log.w(TAG, "Max height reached ($heightOverGround m >= $maxHeightOverGround m), blocking ascent")
            }
        }

        // TODO: Add roll
        sendTranslationSpeed(pitchSpeed, yawSpeed, 0.0, verticalSpeed)
    }
}