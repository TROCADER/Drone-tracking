package dji.sampleV5.aircraft

import android.util.Log
import dji.sdk.keyvalue.key.GimbalKey
import dji.sdk.keyvalue.key.KeyTools
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.sdk.keyvalue.value.common.RectF
import dji.sdk.keyvalue.value.gimbal.GimbalMode
import dji.sdk.keyvalue.value.common.EmptyMsg
import dji.sdk.keyvalue.value.gimbal.CtrlInfo
import dji.sdk.keyvalue.value.gimbal.GimbalSpeedRotation
import dji.v5.common.callback.CommonCallbacks
import dji.v5.common.error.IDJIError
import dji.v5.manager.KeyManager
import kotlin.math.abs
import kotlin.math.max

class GimbalController(val activity: CameraActivity) {
    val PITCH_KP_INTERVAL = 5.0
    val PITCH_KI_INTERVAL = 1.0
    val PITCH_KD_INTERVAL = 1.0

    val ROLL_KP_INTERVAL = 5.0
    val ROLL_KI_INTERVAL = 1.0
    val ROLL_KD_INTERVAL = 1.0

    val YAW_KP_INTERVAL = 5.0
    val YAW_KI_INTERVAL = 1.0
    val YAW_KD_INTERVAL = 1.0
    private val TAG = "GimbalTrackingController"

    val gimbal: ComponentIndexType
        get() = activity.gimbal

    private val refreshRate: Double = 10.0 // # Hz

    private val maxDegPitchUp: Double = 80.0
    private val maxDegPitchDown: Double = -135.0

    private val maxDegRollLeft: Double = -135.0
    private val maxDegRollRight: Double = 45.0

    private val maxDegYawLeft: Double = -30.0
    private val maxDegYawRight: Double = 30.0

    private val maxSpeed: Double = 100.0 // degrees/sec
    private val maxIntegral: Double = 10.0
    private val deadZone: Double = 0.05 // % of screen dimensions

    val DEFAULT_PITCH_KP: Double = 100.0
    val DEFAULT_PITCH_KI: Double = 0.0
    val DEFAULT_PITCH_KD: Double = 0.0

    val DEFAULT_ROLL_KP: Double = 100.0
    val DEFAULT_ROLL_KI: Double = 0.0
    val DEFAULT_ROLL_KD: Double = 0.0

    val DEFAULT_YAW_KP: Double = 100.0
    val DEFAULT_YAW_KI: Double = 0.0
    val DEFAULT_YAW_KD: Double = 0.0

    private val pidControllerGimbalPitch = PidController(DEFAULT_PITCH_KP, DEFAULT_PITCH_KI, DEFAULT_PITCH_KD, maxSpeed, maxIntegral, refreshRate)
    private val pidControllerGimbalRoll = PidController(DEFAULT_ROLL_KP, DEFAULT_ROLL_KI, DEFAULT_ROLL_KD, maxSpeed, maxIntegral, refreshRate)
    private val pidControllerGimbalYaw = PidController(DEFAULT_YAW_KP, DEFAULT_YAW_KI, DEFAULT_YAW_KD, maxSpeed, maxIntegral, refreshRate)

    var kpPitch: Double = DEFAULT_PITCH_KP
        set(value) {
            field = max(0.0, value)
            pidControllerGimbalPitch.setGains(field, kiPitch, kdPitch)
        }
    var kiPitch: Double = DEFAULT_PITCH_KI
        set(value) {
            field = max(0.0, value)
            pidControllerGimbalPitch.setGains(kpPitch, field, kdPitch)
        }
    var kdPitch: Double = DEFAULT_PITCH_KD
        set(value) {
            field = max(0.0, value)
            pidControllerGimbalPitch.setGains(kpPitch, kiPitch, field)
        }

    var kpRoll: Double = DEFAULT_ROLL_KP
        set(value) {
            field = max(0.0, value)
            pidControllerGimbalRoll.setGains(field, kiRoll, kdRoll)
        }
    var kiRoll: Double = DEFAULT_ROLL_KI
        set(value) {
            field = max(0.0, value)
            pidControllerGimbalRoll.setGains(kpRoll, field, kdRoll)
        }
    var kdRoll: Double = DEFAULT_ROLL_KD
        set(value) {
            field = max(0.0, value)
            pidControllerGimbalRoll.setGains(kpRoll, kiRoll, field)
        }

    var kpYaw: Double = DEFAULT_YAW_KP
        set(value) {
            field = max(0.0, value)
            pidControllerGimbalYaw.setGains(field, kiYaw, kdYaw)
        }
    var kiYaw: Double = DEFAULT_YAW_KI
        set(value) {
            field = max(0.0, value)
            pidControllerGimbalYaw.setGains(kpYaw, field, kdYaw)
        }
    var kdYaw: Double = DEFAULT_YAW_KD
        set(value) {
            field = max(0.0, value)
            pidControllerGimbalYaw.setGains(kpYaw, kiYaw, field)
        }

    @Volatile
    var currentPitch: Double = 0.0
        private set
    @Volatile
    var currentYaw: Double = 0.0
        private set
    @Volatile
    var currentYawRelative: Double = 0.0
        private set
    @Volatile
    var currentRoll: Double = 0.0
        private set

    var lastCommandedGimbalPitchSpeed: Double = 0.0
        private set
    var lastCommandedGimbalYawSpeed: Double = 0.0
        private set
    var lastCommandedGimbalRollSpeed: Double = 0.0
        private set

    @Volatile
    var isGimbalStateValid = false
        private set
    @Volatile
    private var isRelativeYawValid = false
    @Volatile
    private var isGimbalYawLimited = false
    private var lastRunTimestampMs: Long = 0L

    init {
        startListeners()
    }

    private fun startListeners() {
        val keyManager = KeyManager.getInstance()

        val attitudeKey = KeyTools.createKey(GimbalKey.KeyGimbalAttitude, gimbal)
        keyManager.listen(attitudeKey, this) { _, newValue ->
            if (newValue != null) {
                currentPitch = newValue.pitch ?: currentPitch
                currentYaw = newValue.yaw ?: currentYaw
                currentRoll = newValue.roll ?: currentRoll
                isGimbalStateValid = true
            }
        }

        val yawRelativeKey = KeyTools.createKey(GimbalKey.KeyYawRelativeToAircraftHeading, gimbal)
        keyManager.listen(yawRelativeKey, this) { _, newValue ->
            if (newValue != null) {
                currentYawRelative = newValue
                isRelativeYawValid = true
            }
        }

        val limitKey = KeyTools.createKey(GimbalKey.KeyLimitationState, gimbal)
        keyManager.listen(limitKey, this) { _, newValue ->
            if (newValue != null) {
                isGimbalYawLimited = newValue.yaw ?: false
            }
        }
    }

    fun cleanup() {
        KeyManager.getInstance().cancelListen(this)
    }

    fun reset() {
        pidControllerGimbalPitch.reset()
        pidControllerGimbalRoll.reset()
        pidControllerGimbalYaw.reset()
    }

    private fun sendGimbalSpeed(pitchSpeed: Double, yawSpeed: Double, rollSpeed: Double) {
        lastCommandedGimbalPitchSpeed = pitchSpeed
        lastCommandedGimbalYawSpeed = yawSpeed
        lastCommandedGimbalRollSpeed = rollSpeed
        this.rotateGimbalBySpeed(pitchSpeed, yawSpeed, rollSpeed)
    }

    @Synchronized
    fun updateTarget(targetBoundingBox: RectF?, timestampMs: Long) {
        if (!trackingActive) {
            return
        }

        // Rate limiting: enforce minimum 100 ms interval (10 Hz refresh rate)
        if (lastRunTimestampMs != 0L) {
            val timeSinceLastRun: Long = timestampMs - lastRunTimestampMs
            val minIntervalMs: Double = 1000.0 / refreshRate
            if (timeSinceLastRun < minIntervalMs) {
                return  // Only run PID loop 10 times a second
            }
        }
        lastRunTimestampMs = timestampMs

        if (targetBoundingBox == null) {
            // Target lost: stop gimbal movement and reset PID state
            reset()
            sendGimbalSpeed(0.0, 0.0, 0.0)
            return
        }

        // Calculate center of detected target bounding box in normalized coordinates [0.0, 1.0]
        val left = targetBoundingBox.left ?: 0.0
        val right = targetBoundingBox.right ?: 0.0
        val top = targetBoundingBox.top ?: 0.0
        val bottom = targetBoundingBox.bottom ?: 0.0

        val targetCenterX: Double = (left + right) / 2.0
        val targetCenterY: Double = (top + bottom) / 2.0

        // Offset errors relative to frame center (center = 50%
        val errorX = targetCenterX - 0.5
        val errorY = targetCenterY - 0.5

        // Apply deadband (deadzone) filter: if target is within deadzone, stop movement on that axis
        var yawSpeed = 0.0
        if (abs(errorX) < deadZone) {
            pidControllerGimbalYaw.reset()
        } else {
            // error > 0 (target right of center) -> turn right (positive yawSpeed)
            yawSpeed = pidControllerGimbalYaw.compute(errorX, timestampMs)
        }

        var pitchSpeed = 0.0
        if (abs(errorY) < deadZone) {
            pidControllerGimbalPitch.reset()
        } else {
            // error > 0 (target below center) -> pitch down (negative pitchSpeed)
            pitchSpeed = pidControllerGimbalPitch.compute(-errorY, timestampMs)
        }

        if (isGimbalStateValid) {
            if (currentPitch <= maxDegPitchDown && pitchSpeed < 0.0) {
                pitchSpeed = 0.0
                pidControllerGimbalPitch.reset()
                Log.w(TAG, "Pitch lower physical limit reached ($currentPitch deg)")
            } else if (currentPitch >= maxDegPitchUp && pitchSpeed > 0.0) {
                pitchSpeed = 0.0
                pidControllerGimbalPitch.reset()
                Log.w(TAG, "Pitch upper physical limit reached ($currentPitch deg)")
            }
        }

        if (isRelativeYawValid) {
            if ((currentYawRelative <= maxDegYawLeft || (isGimbalYawLimited && currentYawRelative < 0.0)) && yawSpeed < 0.0) {
                yawSpeed = 0.0
                pidControllerGimbalYaw.reset()
                Log.w(TAG, "Yaw left physical limit reached (rel=$currentYawRelative deg)")
            } else if ((currentYawRelative >= maxDegYawRight || (isGimbalYawLimited && currentYawRelative > 0.0)) && yawSpeed > 0.0) {
                yawSpeed = 0.0
                pidControllerGimbalYaw.reset()
                Log.w(TAG, "Yaw right physical limit reached (rel=$currentYawRelative deg)")
            }
        }

        sendGimbalSpeed(pitchSpeed, yawSpeed, 0.0)
    }

    fun rotateGimbalBySpeed(pitchSpeed: Double, yawSpeed: Double, rollSpeed: Double = 0.0) {
        val rotation = GimbalSpeedRotation(pitchSpeed, yawSpeed, rollSpeed, CtrlInfo())
        KeyManager.getInstance().performAction(
            KeyTools.createKey(GimbalKey.KeyRotateBySpeed, gimbal),
            rotation,
            object : CommonCallbacks.CompletionCallbackWithParam<EmptyMsg> {
                override fun onSuccess(msg: EmptyMsg?) {}
                override fun onFailure(error: IDJIError) {}
            })
    }

    fun setGimbalMode(
        mode: GimbalMode,
        gimbalIndex: ComponentIndexType = ComponentIndexType.LEFT_OR_MAIN
    ) {
        val key = KeyTools.createKey(GimbalKey.KeyGimbalMode, gimbalIndex)

        KeyManager.getInstance().setValue(
            key,
            mode,
            object : CommonCallbacks.CompletionCallback {
                override fun onSuccess() {
                    Log.d("Gimbal", "Successfully set gimbal mode to $mode")
                }

                override fun onFailure(error: IDJIError) {
                    Log.e("Gimbal", "Failed to set gimbal mode: ${error.description()}")
                }
            }
        )
    }

}