package com.med.sleepmanager.rules

import com.med.sleepmanager.integration.raofflineproxy.RaOfflineProxyQueueState
import com.med.sleepmanager.integration.raofflineproxy.RaOfflineProxyStatus

/** The one sentence on the card of an app: what sleep does to it, or what is missing. */
enum class AppCardText {
    LEFT_ALONE,
    CHECKING,
    WAITED_FOR,
    NOT_WAITED_FOR,
    DISCONNECTED,
    TURNED_OFF,
    PAUSED,
    STOPPED,
    STOPPED_AFTER_QUEUE,
    STOPPED_BY_BROADCAST,
    ALREADY_DISCONNECTED,
    ALREADY_PAUSED,
    ALREADY_STOPPED,
    KEY_MAPPER_TOO_OLD,
    KEY_MAPPER_NOT_SEEN,
    BASIC_SYNC_TOO_OLD,
    BASIC_SYNC_NOT_STARTED,
    BASIC_SYNC_REMOTE_CONTROL,
    PROXY_TOO_OLD,
    PROXY_PERMISSION,
    PROXY_PERMISSION_REINSTALL,
    PROXY_BATTERY,
    PROXY_NO_ANSWER,
    PROXY_UNSUPPORTED
}

/** What the button of a card that needs attention does. */
enum class AppCardAction { OPEN, ALLOW_CONTROL, ALLOW_BATTERY }

data class AppCard(
    val text: AppCardText,
    val problem: Boolean = false,
    val action: AppCardAction? = null,
    val switchShown: Boolean = true,
    val switchEnabled: Boolean = true
)

/** Decides what the card of each app says. The app is always installed here. */
object AppCardRules {
    /** slot. itself is never touched: sleep only waits for it, or not. */
    fun slot(waited: Boolean) =
        AppCard(if (waited) AppCardText.WAITED_FOR else AppCardText.NOT_WAITED_FOR)

    fun tailscale(managed: Boolean) = usable(managed, AppCardText.DISCONNECTED)

    fun jamesDsp(managed: Boolean) = usable(managed, AppCardText.TURNED_OFF)

    /** Nothing tells whether Syncthing accepts broadcasts, so the card says it is needed. */
    fun syncthing(managed: Boolean) = usable(managed, AppCardText.STOPPED_BY_BROADCAST)

    fun keyMapper(managed: Boolean, compatible: Boolean, stateKnown: Boolean): AppCard =
        when {
            !compatible -> problem(AppCardText.KEY_MAPPER_TOO_OLD, managed)
            // Mappings are never paused while their state is unknown.
            managed && !stateKnown ->
                problem(AppCardText.KEY_MAPPER_NOT_SEEN, true, AppCardAction.OPEN)
            else -> usable(managed, AppCardText.PAUSED)
        }

    fun basicSync(
        managed: Boolean,
        neverStarted: Boolean,
        stateApi: Boolean,
        stateKnown: Boolean,
        probeComplete: Boolean
    ): AppCard =
        when {
            neverStarted ->
                problem(AppCardText.BASIC_SYNC_NOT_STARTED, managed, AppCardAction.OPEN)
            // Older versions still stop for people who already use this option.
            !stateApi ->
                if (managed) {
                    usable(true, AppCardText.STOPPED)
                } else {
                    problem(AppCardText.BASIC_SYNC_TOO_OLD, false)
                }
            stateKnown -> usable(managed, AppCardText.STOPPED)
            !probeComplete -> AppCard(AppCardText.CHECKING, switchEnabled = managed)
            else -> problem(AppCardText.BASIC_SYNC_REMOTE_CONTROL, managed, AppCardAction.OPEN)
        }

    fun raOfflineProxy(
        managed: Boolean,
        providerAvailable: Boolean,
        controlPermission: Boolean,
        permissionCanBeAsked: Boolean,
        batteryUnrestricted: Boolean,
        status: RaOfflineProxyStatus?,
        probeComplete: Boolean
    ): AppCard =
        when {
            !providerAvailable -> problem(AppCardText.PROXY_TOO_OLD, managed)
            !controlPermission ->
                if (permissionCanBeAsked) {
                    problem(AppCardText.PROXY_PERMISSION, managed, AppCardAction.ALLOW_CONTROL)
                } else {
                    problem(AppCardText.PROXY_PERMISSION_REINSTALL, managed)
                }
            !batteryUnrestricted ->
                problem(AppCardText.PROXY_BATTERY, managed, AppCardAction.ALLOW_BATTERY)
            status == null ->
                if (probeComplete) {
                    problem(AppCardText.PROXY_NO_ANSWER, managed, AppCardAction.OPEN)
                } else {
                    AppCard(AppCardText.CHECKING, switchEnabled = managed)
                }
            !RaOfflineProxyPolicy.isSupportedApiVersion(status.version) ->
                problem(AppCardText.PROXY_UNSUPPORTED, managed)
            status.queue.state == RaOfflineProxyQueueState.CACHING ||
                status.queue.state == RaOfflineProxyQueueState.WAITING ->
                usable(managed, AppCardText.STOPPED_AFTER_QUEUE)
            else -> usable(managed, AppCardText.STOPPED)
        }

    /** Sleep changes nothing to an app that is already off, and waking does not start it. */
    internal fun given(card: AppCard, state: LiveState?): AppCard =
        when {
            card.text == AppCardText.DISCONNECTED && state == LiveState.NOT_CONNECTED ->
                card.copy(text = AppCardText.ALREADY_DISCONNECTED)
            card.text == AppCardText.PAUSED && state == LiveState.PAUSED ->
                card.copy(text = AppCardText.ALREADY_PAUSED)
            card.text == AppCardText.STOPPED && state == LiveState.STOPPED ->
                card.copy(text = AppCardText.ALREADY_STOPPED)
            else -> card
        }

    private fun usable(managed: Boolean, whenManaged: AppCardText) =
        AppCard(if (managed) whenManaged else AppCardText.LEFT_ALONE)

    /** An app that cannot be controlled can still be switched off, never on. */
    private fun problem(text: AppCardText, managed: Boolean, action: AppCardAction? = null) =
        AppCard(text, problem = true, action = action, switchShown = managed)
}
