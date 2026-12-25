package com.github.nrfr.manager

import android.content.Context
import android.os.PersistableBundle
import android.telephony.CarrierConfigManager
import android.telephony.SubscriptionManager

/** Reads and temporarily overrides ONE carrier config key for the SIM in slot 0 (phoneId 0). */
object SmsThreshold {
    private const val KEY = "smsToMmsTextThreshold"

    data class State(val subId: Int, val sim: String, val value: Int?)

    fun read(context: Context): State {
        var state: State? = null
        DelegatedCarrierConfigOverride.runWithShellPermission {
            val sim = context.getSystemService(SubscriptionManager::class.java)
                .getActiveSubscriptionInfoForSimSlotIndex(0) ?: error("No SIM in slot 1")
            val config = context.getSystemService(CarrierConfigManager::class.java)
                .getConfigForSubId(sim.subscriptionId)
            val value = config?.takeIf { it.containsKey(KEY) }?.getInt(KEY)
            state = State(sim.subscriptionId, sim.carrierName.toString(), value)
        }
        return state!!
    }

    fun apply(context: Context, value: Int): State =
        write(context, PersistableBundle().apply { putInt(KEY, value) }) { it == value }

    /** Removes all temporary overrides on this SIM. */
    fun clear(context: Context, before: Int?): State =
        write(context, null) { before == null || it != before }

    private fun write(context: Context, bundle: PersistableBundle?, done: (Int?) -> Boolean): State {
        val subId = read(context).subId
        val direct = runCatching {
            DelegatedCarrierConfigOverride.overrideConfig(context, subId, bundle, persistent = false)
        }
        if (direct.isFailure && !PrivilegedCarrierConfigRunner.overrideConfig(context, subId, bundle)) {
            throw direct.exceptionOrNull()!!
        }
        var state = read(context)
        repeat(40) {
            if (done(state.value)) return state
            Thread.sleep(250)
            state = read(context)
        }
        // Clearing may legitimately leave the number unchanged.
        if (bundle == null) return state
        error("Value did not change. " + (direct.exceptionOrNull()?.message ?: ""))
    }
}
