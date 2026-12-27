package dji.sampleV5.aircraft

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.graphics.createBitmap
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.sdk.keyvalue.value.common.EmptyMsg
import dji.v5.common.callback.CommonCallbacks
import dji.v5.common.error.IDJIError
import dji.v5.manager.datacenter.MediaDataCenter
import dji.v5.manager.interfaces.ICameraStreamManager
import dji.v5.manager.interfaces.ICameraStreamManager.AvailableCameraUpdatedListener
import dji.sampleV5.aircraft.models.BasicAircraftControlVM
import dji.sdk.keyvalue.value.gimbal.GimbalMode
import dji.v5.ux.core.widget.fpv.FPVWidget
import dji.v5.ux.util.ToastUtils
import java.nio.ByteBuffer
import java.util.Locale


class CameraActivity : AppCompatActivity() {
    private val basicAircraftControlVM = BasicAircraftControlVM()
    private var btnTakeOff: Button? = null
    private var btnLand: Button? = null
    private var btnSimulator: Button? = null
    private var btnGimbalPitchUp: Button? = null
    private var btnGimbalPitchDown: Button? = null
    private var btnGimbalYawLeft: Button? = null
    private var btnGimbalYawRight: Button? = null

    private var tvSimulatorState: TextView? = null

    private var trackedTarget: Detector.TargetBox? = null


    @SuppressLint("UseSwitchCompatOrMaterialCode")
    private var swtichToggleDetection: Switch? = null
    @SuppressLint("UseSwitchCompatOrMaterialCode")
    private var switchToggleTracking: Switch? = null
    @SuppressLint("UseSwitchCompatOrMaterialCode")
    private var switchToggleMotionComp: Switch? = null
    @SuppressLint("UseSwitchCompatOrMaterialCode")
    private var switchGimbalTogglePidTune: Switch? = null
    @SuppressLint("UseSwitchCompatOrMaterialCode")
    private var switchTranslationTogglePidTune: Switch? = null
    @SuppressLint("UseSwitchCompatOrMaterialCode")
    private var switchVerticalTogglePidTune: Switch? = null
    @SuppressLint("UseSwitchCompatOrMaterialCode")
    private var switchToggleGimbalDpad: Switch? = null
    @SuppressLint("UseSwitchCompatOrMaterialCode")
    private var switchToggleTranslationFollow: Switch? = null
    private var tvSsdDetTime: TextView? = null
    private var tvReidDetTime: TextView? = null
    private var ssdDetTime: Long = 0L
    private var reidDetTime: Long = 0L

    private var btnGimbalPidPitchKpIncrease: Button? = null
    private var btnGimbalPidPitchKpDecrease: Button? = null;
    private var btnGimbalPidPitchKiIncrease: Button? = null;
    private var btnGimbalPidPitchKiDecrease: Button? = null;
    private var btnGimbalPidPitchKdIncrease: Button? = null;
    private var btnGimbalPidPitchKdDecrease: Button? = null;

    private var btnGimbalPidRollKpIncrease: Button? = null;
    private var btnGimbalPidRollKpDecrease: Button? = null;
    private var btnGimbalPidRollKiIncrease: Button? = null;
    private var btnGimbalPidRollKiDecrease: Button? = null;
    private var btnGimbalPidRollKdIncrease: Button? = null;
    private var btnGimbalPidRollKdDecrease: Button? = null;

    private var btnGimbalPidYawKpIncrease: Button? = null;
    private var btnGimbalPidYawKpDecrease: Button? = null;
    private var btnGimbalPidYawKiIncrease: Button? = null;
    private var btnGimbalPidYawKiDecrease: Button? = null;
    private var btnGimbalPidYawKdIncrease: Button? = null;
    private var btnGimbalPidYawKdDecrease: Button? = null;

    private var tvGimbalPidPitchKp: TextView? = null
    private var tvGimbalPidPitchKi: TextView? = null
    private var tvGimbalPidPitchKd: TextView? = null

    private var tvGimbalPidRollKp: TextView? = null
    private var tvGimbalPidRollKi: TextView? = null
    private var tvGimbalPidRollKd: TextView? = null

    private var tvGimbalPidYawKp: TextView? = null
    private var tvGimbalPidYawKi: TextView? = null
    private var tvGimbalPidYawKd: TextView? = null

    private var btnTranslationPidPitchKpIncrease: Button? = null;
    private var btnTranslationPidPitchKpDecrease: Button? = null;
    private var btnTranslationPidPitchKiIncrease: Button? = null;
    private var btnTranslationPidPitchKiDecrease: Button? = null;
    private var btnTranslationPidPitchKdIncrease: Button? = null;
    private var btnTranslationPidPitchKdDecrease: Button? = null;

    private var btnTranslationPidRollKpIncrease: Button? = null;
    private var btnTranslationPidRollKpDecrease: Button? = null;
    private var btnTranslationPidRollKiIncrease: Button? = null;
    private var btnTranslationPidRollKiDecrease: Button? = null;
    private var btnTranslationPidRollKdIncrease: Button? = null;
    private var btnTranslationPidRollKdDecrease: Button? = null;

    private var btnTranslationPidYawKpIncrease: Button? = null;
    private var btnTranslationPidYawKpDecrease: Button? = null;
    private var btnTranslationPidYawKiIncrease: Button? = null;
    private var btnTranslationPidYawKiDecrease: Button? = null;
    private var btnTranslationPidYawKdIncrease: Button? = null;
    private var btnTranslationPidYawKdDecrease: Button? = null;

    private var btnTranslationPidVerticalKpIncrease: Button? = null;
    private var btnTranslationPidVerticalKpDecrease: Button? = null;
    private var btnTranslationPidVerticalKiIncrease: Button? = null;
    private var btnTranslationPidVerticalKiDecrease: Button? = null;
    private var btnTranslationPidVerticalKdIncrease: Button? = null;
    private var btnTranslationPidVerticalKdDecrease: Button? = null;

    private var tvTranslationPidPitchKp: TextView? = null
    private var tvTranslationPidPitchKi: TextView? = null
    private var tvTranslationPidPitchKd: TextView? = null

    private var tvTranslationPidRollKp: TextView? = null
    private var tvTranslationPidRollKi: TextView? = null
    private var tvTranslationPidRollKd: TextView? = null

    private var tvTranslationPidYawKp: TextView? = null
    private var tvTranslationPidYawKi: TextView? = null
    private var tvTranslationPidYawKd: TextView? = null

    private var tvTranslationPidVerticalKp: TextView? = null
    private var tvTranslationPidVerticalKi: TextView? = null
    private var tvTranslationPidVerticalKd: TextView? = null

    private var tvConfidence: TextView? = null
    private var tvIou: TextView? = null
    private var seekBarConfidence: SeekBar? = null
    private var seekBarIou: SeekBar? = null

    private var detectionOverlayView: DetectionOverlay? = null
    private var trackOverlayView: DetectionOverlay? = null
    private var linlayGimbalPidTune: LinearLayout? = null
    private var linlayTranslationPidTune: LinearLayout? = null
    private var linlayVerticalPidTune: LinearLayout? = null
    private var constlayGimbalDpad: ConstraintLayout? = null
    private var detector: Detector = Detector()
    private var tracker: Tracker = Tracker()
    private var gimbalController: GimbalController? = null
    private var translationController: TranslationController? = null
    private var detectionActive: Boolean = false

    val gimbal: ComponentIndexType = ComponentIndexType.LEFT_OR_MAIN
    private val mainHandler: Handler = Handler(Looper.getMainLooper())

    private lateinit var primaryFpvWidget: FPVWidget

    private val availableCameraUpdatedListener = object : AvailableCameraUpdatedListener {
        override fun onAvailableCameraUpdated(availableCameraList: MutableList<ComponentIndexType>) {
            if (availableCameraList.isNotEmpty()) {
                runOnUiThread {
                    primaryFpvWidget.updateVideoSource(availableCameraList[0])
                }
            }
        }

        override fun onCameraStreamEnableUpdate(cameraStreamEnableMap: MutableMap<ComponentIndexType, Boolean>) {
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.camera_view)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        btnTakeOff = findViewById(R.id.btn_takeoff)
        btnLand = findViewById(R.id.btn_land)
        btnSimulator = findViewById(R.id.btn_simulator)
        tvSimulatorState = findViewById(R.id.simulator_state_text)

        // Simulator State Listener
        val simStateListener = dji.v5.manager.aircraft.simulator.SimulatorStatusListener { state ->
            runOnUiThread {
                val sb = StringBuilder()
                sb.append("Simulated Aircraft:\n")
                sb.append("Roll: ${state.roll}\n")
                sb.append("Pitch: ${state.pitch}\n")
                sb.append("Yaw: ${state.yaw}\n")
                sb.append("Pos: (${state.positionX}, ${state.positionY}, ${state.positionZ})")
                tvSimulatorState?.text = sb.toString()
                tvSimulatorState?.visibility = View.VISIBLE
            }
        }

        // Flight Controller State Listener
        val fcStateListener = object : CommonCallbacks.KeyListener<dji.sdk.keyvalue.value.common.Attitude> {
            override fun onValueChange(oldValue: dji.sdk.keyvalue.value.common.Attitude?, newValue: dji.sdk.keyvalue.value.common.Attitude?) {
                val simManager = dji.v5.manager.aircraft.simulator.SimulatorManager.getInstance()
                if (newValue != null && !simManager.isSimulatorEnabled) {
                    runOnUiThread {
                        val sb = StringBuilder()
                        sb.append("Live Aircraft Attitude:\n")
                        sb.append(String.format(Locale.US, "Roll: %.2f\n", newValue.roll ?: 0.0))
                        sb.append(String.format("Pitch: %.2f\n", newValue.pitch ?: 0.0))
                        sb.append(String.format("Yaw: %.2f", newValue.yaw ?: 0.0))
                        tvSimulatorState?.text = sb.toString()
                        tvSimulatorState?.visibility = View.VISIBLE
                    }
                }
            }
        }
        
        val attitudeKey = dji.sdk.keyvalue.key.KeyTools.createKey(dji.sdk.keyvalue.key.FlightControllerKey.KeyAircraftAttitude)
        dji.v5.manager.KeyManager.getInstance().listen(attitudeKey, this, fcStateListener)

        // Simulator Button Click Listener
        btnSimulator?.setOnClickListener {
            val simManager = dji.v5.manager.aircraft.simulator.SimulatorManager.getInstance()
            if (simManager.isSimulatorEnabled) {
                simManager.disableSimulator(object : CommonCallbacks.CompletionCallback {
                    override fun onSuccess() {
                        ToastUtils.showToast("Simulator Disabled")
                        runOnUiThread { 
                            btnSimulator?.text = "Start Sim" 
                        }
                        simManager.removeSimulatorStateListener(simStateListener)
                    }
                    override fun onFailure(error: IDJIError) {
                        ToastUtils.showToast("Failed to disable Simulator: ${error.description()}")
                    }
                })
            } else {
                val loc = dji.sdk.keyvalue.value.common.LocationCoordinate2D(59.837479990263795, 17.64781477543628) // Far end of Ångström
                val settings = dji.v5.manager.aircraft.simulator.InitializationSettings.createInstance(loc, 10)
                simManager.enableSimulator(settings, object : CommonCallbacks.CompletionCallback {
                    override fun onSuccess() {
                        ToastUtils.showToast("Simulator Enabled")
                        runOnUiThread { 
                            btnSimulator?.text = "Stop Sim" 
                        }
                        simManager.addSimulatorStateListener(simStateListener)
                    }
                    override fun onFailure(error: IDJIError) {
                        ToastUtils.showToast("Failed to enable Simulator: ${error.description()}")
                    }
                })
            }
        }

        // Takeoff Button Click Listener
        btnTakeOff?.setOnClickListener {
            basicAircraftControlVM.startTakeOff(object :
                CommonCallbacks.CompletionCallbackWithParam<EmptyMsg> {
                override fun onSuccess(msg: EmptyMsg?) {
                    ToastUtils.showToast("Takeoff Succeeded")
                }

                override fun onFailure(error: IDJIError) {
                    ToastUtils.showToast("Takeoff Failed: ${error.description()}")
                }
            })
        }

        // Landing Button Click Listener
        btnLand?.setOnClickListener {
            basicAircraftControlVM.startLanding(object :
                CommonCallbacks.CompletionCallbackWithParam<EmptyMsg> {
                override fun onSuccess(msg: EmptyMsg?) {
                    ToastUtils.showToast("Landing Succeeded")
                }

                override fun onFailure(error: IDJIError) {
                    ToastUtils.showToast("Landing Failed: ${error.description()}")
                }
            })
        }

        gimbalController = GimbalController(this)
        gimbalController?.setGimbalMode(GimbalMode.FREE)

        translationController = TranslationController(this)

        detectionOverlayView = findViewById(R.id.detection_overlay)
        trackOverlayView = findViewById(R.id.track_overlay)
        trackOverlayView?.setColor(android.graphics.Color.GREEN)

        Thread {
            detector.loadModel(applicationContext, Detector.ModelTypes.SSD)
        }.start()
        Thread {
            detector.loadModel(applicationContext, Detector.ModelTypes.REID)
        }.start()

        primaryFpvWidget = findViewById(R.id.widget_primary_fpv)
        primaryFpvWidget.isCameraSourceNameVisible = false
        primaryFpvWidget.isCameraSourceSideVisible = false

        primaryFpvWidget.updateVideoSource(ComponentIndexType.LEFT_OR_MAIN)

        MediaDataCenter.getInstance().cameraStreamManager.addAvailableCameraUpdatedListener(
            availableCameraUpdatedListener
        )

        btnGimbalPitchUp = findViewById(R.id.gim_pitchup)
        btnGimbalPitchDown = findViewById(R.id.gim_pitchdown)
        btnGimbalYawLeft = findViewById(R.id.gim_yawleft)
        btnGimbalYawRight = findViewById(R.id.gim_yawright)

        switchToggleTracking = findViewById(R.id.enable_track)
        swtichToggleDetection = findViewById(R.id.enable_det)
        tvSsdDetTime = findViewById(R.id.det_ssd_time_text)
        tvReidDetTime = findViewById(R.id.det_reid_time_text)

        switchGimbalTogglePidTune = findViewById(R.id.gimbal_pid_tune_hide)
        linlayGimbalPidTune = findViewById(R.id.gimbal_pid_tune)

        switchToggleGimbalDpad = findViewById(R.id.gimbal_dpad_hide)
        constlayGimbalDpad = findViewById(R.id.gimbal_dpad)

        switchTranslationTogglePidTune = findViewById(R.id.translation_pid_hide)
        linlayTranslationPidTune = findViewById(R.id.translation_pid_tune)

        switchVerticalTogglePidTune = findViewById(R.id.vertical_pid_hide)
        linlayVerticalPidTune = findViewById(R.id.vertical_pid_tune)

        switchToggleMotionComp = findViewById(R.id.enable_motioncomp)

        switchToggleTranslationFollow = findViewById(R.id.enable_flight_follow)

        seekBarConfidence = findViewById(R.id.conf_slider)
        seekBarIou = findViewById(R.id.iou_slider)

        tvConfidence = findViewById(R.id.conf_slider_text)
        tvIou = findViewById(R.id.iou_slider_text)

        btnGimbalPidPitchKpIncrease = findViewById(R.id.gimbal_pid_pitch_kp_incr)
        btnGimbalPidPitchKpDecrease = findViewById(R.id.gimbal_pid_pitch_kp_decr)
        btnGimbalPidPitchKiIncrease = findViewById(R.id.gimbal_pid_pitch_ki_incr)
        btnGimbalPidPitchKiDecrease = findViewById(R.id.gimbal_pid_pitch_ki_decr)
        btnGimbalPidPitchKdIncrease = findViewById(R.id.gimbal_pid_pitch_kd_incr)
        btnGimbalPidPitchKdDecrease = findViewById(R.id.gimbal_pid_pitch_kd_decr)

        btnGimbalPidRollKpIncrease = findViewById(R.id.gimbal_pid_roll_kp_incr)
        btnGimbalPidRollKpDecrease = findViewById(R.id.gimbal_pid_roll_kp_decr)
        btnGimbalPidRollKiIncrease = findViewById(R.id.gimbal_pid_roll_ki_incr)
        btnGimbalPidRollKiDecrease = findViewById(R.id.gimbal_pid_roll_ki_decr)
        btnGimbalPidRollKdIncrease = findViewById(R.id.gimbal_pid_roll_kd_incr)
        btnGimbalPidRollKdDecrease = findViewById(R.id.gimbal_pid_roll_kd_decr)

        btnGimbalPidYawKpIncrease = findViewById(R.id.gimbal_pid_yaw_kp_incr)
        btnGimbalPidYawKpDecrease = findViewById(R.id.gimbal_pid_yaw_kp_decr)
        btnGimbalPidYawKiIncrease = findViewById(R.id.gimbal_pid_yaw_ki_incr)
        btnGimbalPidYawKiDecrease = findViewById(R.id.gimbal_pid_yaw_ki_decr)
        btnGimbalPidYawKdIncrease = findViewById(R.id.gimbal_pid_yaw_kd_incr)
        btnGimbalPidYawKdDecrease = findViewById(R.id.gimbal_pid_yaw_kd_decr)

        tvGimbalPidPitchKp = findViewById(R.id.gimbal_pid_pitch_kp_text)
        tvGimbalPidPitchKi = findViewById(R.id.gimbal_pid_pitch_ki_text)
        tvGimbalPidPitchKd = findViewById(R.id.gimbal_pid_pitch_kd_text)

        tvGimbalPidRollKp = findViewById(R.id.gimbal_pid_roll_kp_text)
        tvGimbalPidRollKi = findViewById(R.id.gimbal_pid_roll_ki_text)
        tvGimbalPidRollKd = findViewById(R.id.gimbal_pid_roll_kd_text)

        tvGimbalPidYawKp = findViewById(R.id.gimbal_pid_yaw_kp_text)
        tvGimbalPidYawKi = findViewById(R.id.gimbal_pid_yaw_ki_text)
        tvGimbalPidYawKd = findViewById(R.id.gimbal_pid_yaw_kd_text)

        // Pitch
        setupPidTuneButton(
            btnGimbalPidPitchKpIncrease,
            tvGimbalPidPitchKp,
            "Kp",
            { gimbalController?.kpPitch ?: gimbalController?.DEFAULT_PITCH_KP },
            { gimbalController?.kpPitch = it },
            gimbalController?.PITCH_KP_INTERVAL!!
        )
        setupPidTuneButton(
            btnGimbalPidPitchKpDecrease,
            tvGimbalPidPitchKp,
            "Kp",
            { gimbalController?.kpPitch ?: gimbalController?.DEFAULT_PITCH_KP },
            { gimbalController?.kpPitch = it },
            -gimbalController?.PITCH_KP_INTERVAL!!
        )
        setupPidTuneButton(
            btnGimbalPidPitchKiIncrease,
            tvGimbalPidPitchKi,
            "Ki",
            { gimbalController?.kiPitch ?: gimbalController?.DEFAULT_PITCH_KI },
            { gimbalController?.kiPitch = it },
            gimbalController?.PITCH_KI_INTERVAL!!
        )
        setupPidTuneButton(
            btnGimbalPidPitchKiDecrease,
            tvGimbalPidPitchKi,
            "Ki",
            { gimbalController?.kiPitch ?: gimbalController?.DEFAULT_PITCH_KI },
            { gimbalController?.kiPitch = it },
            -gimbalController?.PITCH_KI_INTERVAL!!
        )
        setupPidTuneButton(
            btnGimbalPidPitchKdIncrease,
            tvGimbalPidPitchKd,
            "Kd",
            { gimbalController?.kdPitch ?: gimbalController?.DEFAULT_PITCH_KI },
            { gimbalController?.kdPitch = it },
            gimbalController?.PITCH_KD_INTERVAL!!
        )
        setupPidTuneButton(
            btnGimbalPidPitchKdDecrease,
            tvGimbalPidPitchKd,
            "Kd",
            { gimbalController?.kdPitch ?: gimbalController?.DEFAULT_PITCH_KI },
            { gimbalController?.kdPitch = it },
            -gimbalController?.PITCH_KD_INTERVAL!!
        )

        // Roll
        setupPidTuneButton(
            btnGimbalPidRollKpIncrease,
            tvGimbalPidRollKp,
            "Kp",
            { gimbalController?.kpRoll ?: gimbalController?.DEFAULT_ROLL_KP },
            { gimbalController?.kpRoll = it },
            gimbalController?.ROLL_KP_INTERVAL!!
        )
        setupPidTuneButton(
            btnGimbalPidRollKpDecrease,
            tvGimbalPidRollKp,
            "Kp",
            { gimbalController?.kpRoll ?: gimbalController?.DEFAULT_ROLL_KP },
            { gimbalController?.kpRoll = it },
            -gimbalController?.ROLL_KP_INTERVAL!!
        )
        setupPidTuneButton(
            btnGimbalPidRollKiIncrease,
            tvGimbalPidRollKi,
            "Ki",
            { gimbalController?.kiRoll ?: gimbalController?.DEFAULT_ROLL_KI },
            { gimbalController?.kiRoll = it },
            gimbalController?.ROLL_KI_INTERVAL!!
        )
        setupPidTuneButton(
            btnGimbalPidRollKiDecrease,
            tvGimbalPidRollKi,
            "Ki",
            { gimbalController?.kiRoll ?: gimbalController?.DEFAULT_ROLL_KI },
            { gimbalController?.kiRoll = it },
            -gimbalController?.ROLL_KI_INTERVAL!!
        )
        setupPidTuneButton(
            btnGimbalPidRollKdIncrease,
            tvGimbalPidRollKd,
            "Kd",
            { gimbalController?.kdRoll ?: gimbalController?.DEFAULT_ROLL_KD },
            { gimbalController?.kdRoll = it },
            gimbalController?.ROLL_KD_INTERVAL!!
        )
        setupPidTuneButton(
            btnGimbalPidRollKdDecrease,
            tvGimbalPidRollKd,
            "Kd",
            { gimbalController?.kdRoll ?: gimbalController?.DEFAULT_ROLL_KD },
            { gimbalController?.kdRoll = it },
            -gimbalController?.ROLL_KD_INTERVAL!!
        )

        // Yaw
        setupPidTuneButton(
            btnGimbalPidYawKpIncrease,
            tvGimbalPidYawKp,
            "Kp",
            { gimbalController?.kpYaw ?: gimbalController?.DEFAULT_YAW_KP },
            { gimbalController?.kpYaw = it },
            gimbalController?.YAW_KP_INTERVAL!!
        )
        setupPidTuneButton(
            btnGimbalPidYawKpDecrease,
            tvGimbalPidYawKp,
            "Kp",
            { gimbalController?.kpYaw ?: gimbalController?.DEFAULT_YAW_KP },
            { gimbalController?.kpYaw = it },
            -gimbalController?.YAW_KP_INTERVAL!!
        )
        setupPidTuneButton(
            btnGimbalPidYawKiIncrease,
            tvGimbalPidYawKi,
            "Ki",
            { gimbalController?.kiYaw ?: gimbalController?.DEFAULT_YAW_KI },
            { gimbalController?.kiYaw = it },
            gimbalController?.YAW_KI_INTERVAL!!
        )
        setupPidTuneButton(
            btnGimbalPidYawKiDecrease,
            tvGimbalPidYawKi,
            "Ki",
            { gimbalController?.kiYaw ?: gimbalController?.DEFAULT_YAW_KI },
            { gimbalController?.kiYaw = it },
            -gimbalController?.YAW_KI_INTERVAL!!
        )
        setupPidTuneButton(
            btnGimbalPidYawKdIncrease,
            tvGimbalPidYawKd,
            "Kd",
            { gimbalController?.kdYaw ?: gimbalController?.DEFAULT_YAW_KD },
            { gimbalController?.kdYaw = it },
            gimbalController?.YAW_KD_INTERVAL!!
        )
        setupPidTuneButton(
            btnGimbalPidYawKdDecrease,
            tvGimbalPidYawKd,
            "Kd",
            { gimbalController?.kdYaw ?: gimbalController?.DEFAULT_YAW_KD },
            { gimbalController?.kdYaw = it },
            -gimbalController?.YAW_KD_INTERVAL!!
        )

        btnTranslationPidPitchKpIncrease = findViewById(R.id.translation_pid_pitch_kp_incr)
        btnTranslationPidPitchKpDecrease = findViewById(R.id.translation_pid_pitch_kp_decr)
        btnTranslationPidPitchKiIncrease = findViewById(R.id.translation_pid_pitch_ki_incr)
        btnTranslationPidPitchKiDecrease = findViewById(R.id.translation_pid_pitch_ki_decr)
        btnTranslationPidPitchKdIncrease = findViewById(R.id.translation_pid_pitch_kd_incr)
        btnTranslationPidPitchKdDecrease = findViewById(R.id.translation_pid_pitch_kd_decr)

        btnTranslationPidRollKpIncrease = findViewById(R.id.translation_pid_roll_kp_incr)
        btnTranslationPidRollKpDecrease = findViewById(R.id.translation_pid_roll_kp_decr)
        btnTranslationPidRollKiIncrease = findViewById(R.id.translation_pid_roll_ki_incr)
        btnTranslationPidRollKiDecrease = findViewById(R.id.translation_pid_roll_ki_decr)
        btnTranslationPidRollKdIncrease = findViewById(R.id.translation_pid_roll_kd_incr)
        btnTranslationPidRollKdDecrease = findViewById(R.id.translation_pid_roll_kd_decr)

        btnTranslationPidYawKpIncrease = findViewById(R.id.translation_pid_yaw_kp_incr)
        btnTranslationPidYawKpDecrease = findViewById(R.id.translation_pid_yaw_kp_decr)
        btnTranslationPidYawKiIncrease = findViewById(R.id.translation_pid_yaw_ki_incr)
        btnTranslationPidYawKiDecrease = findViewById(R.id.translation_pid_yaw_ki_decr)
        btnTranslationPidYawKdIncrease = findViewById(R.id.translation_pid_yaw_kd_incr)
        btnTranslationPidYawKdDecrease = findViewById(R.id.translation_pid_yaw_kd_decr)

        btnTranslationPidVerticalKpIncrease = findViewById(R.id.translation_pid_vertical_kp_incr)
        btnTranslationPidVerticalKpDecrease = findViewById(R.id.translation_pid_vertical_kp_decr)
        btnTranslationPidVerticalKiIncrease = findViewById(R.id.translation_pid_vertical_ki_incr)
        btnTranslationPidVerticalKiDecrease = findViewById(R.id.translation_pid_vertical_ki_decr)
        btnTranslationPidVerticalKdIncrease = findViewById(R.id.translation_pid_vertical_kd_incr)
        btnTranslationPidVerticalKdDecrease = findViewById(R.id.translation_pid_vertical_kd_decr)

        tvTranslationPidPitchKp = findViewById(R.id.translation_pid_pitch_kp_text)
        tvTranslationPidPitchKi = findViewById(R.id.translation_pid_pitch_ki_text)
        tvTranslationPidPitchKd = findViewById(R.id.translation_pid_pitch_kd_text)

        tvTranslationPidRollKp = findViewById(R.id.translation_pid_roll_kp_text)
        tvTranslationPidRollKi = findViewById(R.id.translation_pid_roll_ki_text)
        tvTranslationPidRollKd = findViewById(R.id.translation_pid_roll_kd_text)

        tvTranslationPidYawKp = findViewById(R.id.translation_pid_yaw_kp_text)
        tvTranslationPidYawKi = findViewById(R.id.translation_pid_yaw_ki_text)
        tvTranslationPidYawKd = findViewById(R.id.translation_pid_yaw_kd_text)

        tvTranslationPidVerticalKp = findViewById(R.id.translation_pid_vertical_kp_text)
        tvTranslationPidVerticalKi = findViewById(R.id.translation_pid_vertical_ki_text)
        tvTranslationPidVerticalKd = findViewById(R.id.translation_pid_vertical_kd_text)

        // Pitch
        setupPidTuneButton(
            btnTranslationPidPitchKpIncrease,
            tvTranslationPidPitchKp,
            "Kp",
            { translationController?.kpPitch ?: translationController?.DEFAULT_PITCH_KP },
            { translationController?.kpPitch = it },
            translationController?.PITCH_KP_INTERVAL!!
        )
        setupPidTuneButton(
            btnTranslationPidPitchKpDecrease,
            tvTranslationPidPitchKp,
            "Kp",
            { translationController?.kpPitch ?: translationController?.DEFAULT_PITCH_KP },
            { translationController?.kpPitch = it },
            -translationController?.PITCH_KP_INTERVAL!!
        )
        setupPidTuneButton(
            btnTranslationPidPitchKiIncrease,
            tvTranslationPidPitchKi,
            "Ki",
            { translationController?.kiPitch ?: translationController?.DEFAULT_PITCH_KI },
            { translationController?.kiPitch = it },
            translationController?.PITCH_KI_INTERVAL!!
        )
        setupPidTuneButton(
            btnTranslationPidPitchKiDecrease,
            tvTranslationPidPitchKi,
            "Ki",
            { translationController?.kiPitch ?: translationController?.DEFAULT_PITCH_KI },
            { translationController?.kiPitch = it },
            -translationController?.PITCH_KI_INTERVAL!!
        )
        setupPidTuneButton(
            btnTranslationPidPitchKdIncrease,
            tvTranslationPidPitchKd,
            "Kd",
            { translationController?.kdPitch ?: translationController?.DEFAULT_PITCH_KD },
            { translationController?.kdPitch = it },
            translationController?.PITCH_KD_INTERVAL!!
        )
        setupPidTuneButton(
            btnTranslationPidPitchKdDecrease,
            tvTranslationPidPitchKd,
            "Kd",
            { translationController?.kdPitch ?: translationController?.DEFAULT_PITCH_KD },
            { translationController?.kdPitch = it },
            -translationController?.PITCH_KD_INTERVAL!!
        )

        // Roll
        setupPidTuneButton(
            btnTranslationPidRollKpIncrease,
            tvTranslationPidRollKp,
            "Kp",
            { translationController?.kpRoll ?: translationController?.DEFAULT_ROLL_KP },
            { translationController?.kpRoll = it },
            translationController?.ROLL_KP_INTERVAL!!
        )
        setupPidTuneButton(
            btnTranslationPidRollKpDecrease,
            tvTranslationPidRollKp,
            "Kp",
            { translationController?.kpRoll ?: translationController?.DEFAULT_ROLL_KP },
            { translationController?.kpRoll = it },
            -translationController?.ROLL_KP_INTERVAL!!
        )
        setupPidTuneButton(
            btnTranslationPidRollKiIncrease,
            tvTranslationPidRollKi,
            "Ki",
            { translationController?.kiRoll ?: translationController?.DEFAULT_ROLL_KI },
            { translationController?.kiRoll = it },
            translationController?.ROLL_KI_INTERVAL!!
        )
        setupPidTuneButton(
            btnTranslationPidRollKiDecrease,
            tvTranslationPidRollKi,
            "Ki",
            { translationController?.kiRoll ?: translationController?.DEFAULT_ROLL_KI },
            { translationController?.kiRoll = it },
            -translationController?.ROLL_KI_INTERVAL!!
        )
        setupPidTuneButton(
            btnTranslationPidRollKdIncrease,
            tvTranslationPidRollKd,
            "Kd",
            { translationController?.kdRoll ?: translationController?.DEFAULT_ROLL_KD },
            { translationController?.kdRoll = it },
            translationController?.ROLL_KD_INTERVAL!!
        )
        setupPidTuneButton(
            btnTranslationPidRollKdDecrease,
            tvTranslationPidRollKd,
            "Kd",
            { translationController?.kdRoll ?: translationController?.DEFAULT_ROLL_KD },
            { translationController?.kdRoll = it },
            -translationController?.ROLL_KD_INTERVAL!!
        )

        // Yaw
        setupPidTuneButton(
            btnTranslationPidYawKpIncrease,
            tvTranslationPidYawKp,
            "Kp",
            { translationController?.kpYaw ?: translationController?.DEFAULT_YAW_KP },
            { translationController?.kpYaw = it },
            translationController?.YAW_KP_INTERVAL!!
        )
        setupPidTuneButton(
            btnTranslationPidYawKpDecrease,
            tvTranslationPidYawKp,
            "Kp",
            { translationController?.kpYaw ?: translationController?.DEFAULT_YAW_KP },
            { translationController?.kpYaw = it },
            -translationController?.YAW_KP_INTERVAL!!
        )
        setupPidTuneButton(
            btnTranslationPidYawKiIncrease,
            tvTranslationPidYawKi,
            "Ki",
            { translationController?.kiYaw ?: translationController?.DEFAULT_YAW_KI },
            { translationController?.kiYaw = it },
            translationController?.YAW_KI_INTERVAL!!
        )
        setupPidTuneButton(
            btnTranslationPidYawKiDecrease,
            tvTranslationPidYawKi,
            "Ki",
            { translationController?.kiYaw ?: translationController?.DEFAULT_YAW_KI },
            { translationController?.kiYaw = it },
            -translationController?.YAW_KI_INTERVAL!!
        )
        setupPidTuneButton(
            btnTranslationPidYawKdIncrease,
            tvTranslationPidYawKd,
            "Kd",
            { translationController?.kdYaw ?: translationController?.DEFAULT_YAW_KD },
            { translationController?.kdYaw = it },
            translationController?.YAW_KD_INTERVAL!!
        )
        setupPidTuneButton(
            btnTranslationPidYawKdDecrease,
            tvTranslationPidYawKd,
            "Kd",
            { translationController?.kdYaw ?: translationController?.DEFAULT_YAW_KD },
            { translationController?.kdYaw = it },
            -translationController?.YAW_KD_INTERVAL!!
        )

        // Vertical
        setupPidTuneButton(
            btnTranslationPidVerticalKpIncrease,
            tvTranslationPidVerticalKp,
            "Kp",
            { translationController?.kpVertical ?: translationController?.DEFAULT_VERTICAL_KP },
            { translationController?.kpVertical = it },
            translationController?.VERTICAL_KP_INTERVAL!!
        )
        setupPidTuneButton(
            btnTranslationPidVerticalKpDecrease,
            tvTranslationPidVerticalKp,
            "Kp",
            { translationController?.kpVertical ?: translationController?.DEFAULT_VERTICAL_KP },
            { translationController?.kpVertical = it },
            -translationController?.VERTICAL_KP_INTERVAL!!
        )
        setupPidTuneButton(
            btnTranslationPidVerticalKiIncrease,
            tvTranslationPidVerticalKi,
            "Ki",
            { translationController?.kiVertical ?: translationController?.DEFAULT_VERTICAL_KI },
            { translationController?.kiVertical = it },
            translationController?.VERTICAL_KI_INTERVAL!!
        )
        setupPidTuneButton(
            btnTranslationPidVerticalKiDecrease,
            tvTranslationPidVerticalKi,
            "Ki",
            { translationController?.kiVertical ?: translationController?.DEFAULT_VERTICAL_KI },
            { translationController?.kiVertical = it },
            -translationController?.VERTICAL_KI_INTERVAL!!
        )
        setupPidTuneButton(
            btnTranslationPidVerticalKdIncrease,
            tvTranslationPidVerticalKd,
            "Kd",
            { translationController?.kdVertical ?: translationController?.DEFAULT_VERTICAL_KD },
            { translationController?.kdVertical = it },
            translationController?.VERTICAL_KD_INTERVAL!!
        )
        setupPidTuneButton(
            btnTranslationPidVerticalKdDecrease,
            tvTranslationPidVerticalKd,
            "Kd",
            { translationController?.kdVertical ?: translationController?.DEFAULT_VERTICAL_KD },
            { translationController?.kdVertical = it },
            -translationController?.VERTICAL_KD_INTERVAL!!
        )

        setupGimbalButton(btnGimbalPitchUp, pitchSpeed = 15.0, yawSpeed = 0.0)
        setupGimbalButton(btnGimbalPitchDown, pitchSpeed = -15.0, yawSpeed = 0.0)
        setupGimbalButton(btnGimbalYawLeft, pitchSpeed = 0.0, yawSpeed = -15.0)
        setupGimbalButton(btnGimbalYawRight, pitchSpeed = 0.0, yawSpeed = 15.0)

        if (seekBarConfidence != null) {
            seekBarConfidence!!.setOnSeekBarChangeListener(object :
                SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(
                    seekBar: SeekBar?, progress: Int, fromUser: Boolean
                ) {
                    tvConfidence?.text = "Confidence: $progress%"
                    detector.setConfidenceThreshold(progress / 100.0f)
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) {}

                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
            tvConfidence?.text = "Confidence: ${seekBarConfidence!!.progress}%"
            detector.setConfidenceThreshold(seekBarConfidence!!.progress / 100.0f)
        }

        if (seekBarIou != null) {
            seekBarIou!!.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(
                    seekBar: SeekBar?, progress: Int, fromUser: Boolean
                ) {
                    tvIou?.text = "IoU: " + progress + "%"
                    detector.setIouThreshold(progress / 100.0f)
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) {}

                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
            tvIou?.text = "IoU: " + seekBarIou!!.getProgress() + "%"
            detector.setIouThreshold(seekBarIou!!.progress / 100.0f)
        }

        setupToggle(swtichToggleDetection) { isChecked ->
            detectionActive = isChecked
            if (isChecked) {
                if (!detector.isSsdModelLoaded()) {
                    Thread {
                        detector.loadModel(applicationContext, Detector.ModelTypes.SSD)
                    }.start()
                }
                if (!detector.isReidModelLoaded()) {
                    Thread {
                        detector.loadModel(applicationContext, Detector.ModelTypes.REID)
                    }.start()
                }
                startFrameCapture()
                tvSsdDetTime?.text = "Detection running: " + ssdDetTime + "ms"
                tvReidDetTime?.text = "Detection running: " + reidDetTime + "ms"
            } else {
                stopFrameCapture()
                tracker.reset()
                detectionOverlayView?.clear()
                trackOverlayView?.clear()
                tvSsdDetTime?.text = "Detection not running"
                tvReidDetTime?.text = "Detection not running"
            }
        }

        setupToggle(switchToggleTracking) { isChecked ->
            trackingActive = isChecked
            if (!isChecked) {
                tracker.reset()
            }
        }

        setupToggle(switchToggleMotionComp) { isChecked ->
            tracker.motionCompActive = isChecked
        }

        setupToggle(switchToggleTranslationFollow) { isChecked ->
            followActive = isChecked
            if (isChecked) {
                startVirtualStick {
                    trackedTarget?.let {
                        translationController?.enableFollowing(it)
                    }
                }
            } else {
                translationController?.disableFollowing()
            }
        }

        linlayGimbalPidTune?.visibility = if (switchGimbalTogglePidTune?.isChecked == true) View.VISIBLE else View.GONE
        setupToggle(switchGimbalTogglePidTune) { isChecked ->
            if (isChecked) {
                linlayGimbalPidTune?.visibility = View.VISIBLE
            } else {
                linlayGimbalPidTune?.visibility = View.GONE
            }
        }

        linlayTranslationPidTune?.visibility = if (switchTranslationTogglePidTune?.isChecked == true) View.VISIBLE else View.GONE
        setupToggle(switchTranslationTogglePidTune) { isChecked ->
            if (isChecked) {
                linlayTranslationPidTune?.visibility = View.VISIBLE
            } else {
                linlayTranslationPidTune?.visibility = View.GONE
            }
        }

        linlayVerticalPidTune?.visibility = if (switchVerticalTogglePidTune?.isChecked == true) View.VISIBLE else View.GONE
        setupToggle(switchVerticalTogglePidTune) { isChecked ->
            if (isChecked) {
                linlayVerticalPidTune?.visibility = View.VISIBLE
            } else {
                linlayVerticalPidTune?.visibility = View.GONE
            }
        }

        constlayGimbalDpad?.visibility = if (switchToggleGimbalDpad?.isChecked == true) View.VISIBLE else View.GONE
        setupToggle(switchToggleGimbalDpad) { isChecked ->
            if (isChecked) {
                constlayGimbalDpad?.visibility = View.VISIBLE
            } else {
                constlayGimbalDpad?.visibility = View.GONE
            }
        }
    }

    private val frameListener =
        ICameraStreamManager.CameraFrameListener { frameData, offset, length, width, height, format ->
            if (!detectionActive) return@CameraFrameListener

            val bitmap: Bitmap = createBitmap(width, height)
            bitmap.copyPixelsFromBuffer(ByteBuffer.wrap(frameData, offset, length))

            val result = detector.detect(bitmap)

            val gc = gimbalController
            val gimbalPitchDeg = if (gc?.isGimbalStateValid == true) gc.currentPitch else null
            val gimbalYawDeg = if (gc?.isGimbalStateValid == true) gc.currentYaw else null

            trackedTarget = if (trackingActive) {
                tracker.track(
                    result.targets,
                    gimbalPitchDeg,
                    gimbalYawDeg
                )
            } else {
                null
            }
            bitmap.recycle()

            mainHandler.post {
                ssdDetTime = result.inferenceSsdTimeMs
                reidDetTime = tracker.lastReidTimeMs

                tvSsdDetTime?.text = "SSD Detection running: " + ssdDetTime + "ms"
                tvReidDetTime?.text = "ReID Detection running: " + reidDetTime + "ms"

                // Always show raw detections
                detectionOverlayView?.setTargets(result.targets)
                
                if (trackingActive) {
                    if (trackedTarget != null) {
                        trackOverlayView?.setTargets(listOf(trackedTarget!!))
                        gimbalController?.updateTarget(trackedTarget?.rect, System.currentTimeMillis())
                        
                        if (followActive) {
                            if (translationController?.isFollowing == false) {
                                translationController?.enableFollowing(trackedTarget!!)
                            }
                            translationController?.update(trackedTarget!!)
                        }
                        
                        Log.d("Detection", "Tracker predicted target: ${trackedTarget?.rect}")
                    } else {
                        trackOverlayView?.clear()
                        gimbalController?.updateTarget(null, System.currentTimeMillis())
                        
                        if (followActive) {
                            translationController?.update(null)
                        }
                        Log.d("Detection", "No target tracked")
                    }
                } else {
                    // When tracking is disabled, simply show raw detections
                    trackOverlayView?.clear()
                    gimbalController?.updateTarget(null, System.currentTimeMillis())
                }
            }
        }

    fun startFrameCapture(cameraIndex: ComponentIndexType = ComponentIndexType.LEFT_OR_MAIN) {
        MediaDataCenter.getInstance().cameraStreamManager.addFrameListener(
            cameraIndex,
            ICameraStreamManager.FrameFormat.RGBA_8888, // Supported: RGBA_8888, NV21, YUV420_888, YUY2
            frameListener
        )
    }

    fun stopFrameCapture() {
        MediaDataCenter.getInstance().cameraStreamManager.removeFrameListener(frameListener)
    }


    @SuppressLint("ClickableViewAccessibility")
    private fun setupGimbalButton(
        button: Button?, pitchSpeed: Double, yawSpeed: Double
    ) {
        button?.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    gimbalController?.rotateGimbalBySpeed(pitchSpeed, yawSpeed)
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    gimbalController?.rotateGimbalBySpeed(0.0, 0.0)
                    true
                }

                else -> false
            }
        }
    }

    private fun setupPidTuneButton(
        button: Button?,
        textView: TextView?,
        label: String,
        getValue: () -> Double?,
        setValue: (Double) -> Unit,
        delta: Double
    ) {
        getValue()?.let { updatePidText(textView, label, it) }

        button?.setOnClickListener {
            val currentValue = getValue() ?: return@setOnClickListener
            val newValue = currentValue + delta
            setValue(newValue)
            updatePidText(textView, label, newValue)
        }
    }

    private fun updatePidText(textView: TextView?, label: String, value: Double) {
        val formatted = if (value % 1.0 == 0.0) {
            String.format(Locale.US, "%s: %.0f", label, value)
        } else {
            String.format(Locale.US, "%s: %.2f", label, value)
        }
        textView?.text = formatted
    }

    private fun setupToggle(
        @SuppressLint("UseSwitchCompatOrMaterialCode") switchView: Switch?,
        onToggle: (Boolean) -> Unit
    ) {
        switchView?.setOnCheckedChangeListener { _, isChecked ->
            onToggle(isChecked)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        gimbalController?.cleanup()
        translationController?.cleanup()
        dji.v5.manager.KeyManager.getInstance().cancelListen(this)
        MediaDataCenter.getInstance().cameraStreamManager.removeAvailableCameraUpdatedListener(
            availableCameraUpdatedListener
        )
    }
}