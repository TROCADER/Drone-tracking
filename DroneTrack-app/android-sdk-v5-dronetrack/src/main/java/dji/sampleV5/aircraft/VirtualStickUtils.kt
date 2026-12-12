package dji.sampleV5.aircraft

import dji.v5.common.callback.CommonCallbacks
import dji.v5.common.error.IDJIError
import dji.v5.manager.aircraft.virtualstick.VirtualStickManager
import dji.v5.manager.aircraft.virtualstick.VirtualStickState
import dji.v5.manager.aircraft.virtualstick.VirtualStickStateListener

val vsManager = VirtualStickManager.getInstance()

fun startVirtualStick(onReady: () -> Unit) {
    vsManager.init()

    vsManager.setVirtualStickStateListener(object : VirtualStickStateListener {
        override fun onVirtualStickStateUpdate(stickState: VirtualStickState) {
            if (!stickState.isVirtualStickEnable) {
            }
        }

        override fun onChangeReasonUpdate(reason: dji.sdk.keyvalue.value.flightcontroller.FlightControlAuthorityChangeReason) {
        }
    })

    vsManager.enableVirtualStick(object : CommonCallbacks.CompletionCallback {
        override fun onSuccess() {
            vsManager.setVirtualStickAdvancedModeEnabled(true)
            onReady()
        }

        override fun onFailure(error: IDJIError) {
        }
    })
}
