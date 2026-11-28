package com.feerlessleadr.dockge.data

import com.feerlessleadr.dockge.api.SelfUpdateStatus

/**
 * What the app knows about the Dockge-Enhanced update of one instance. [status] is the last answer; it is kept while
 * Dockge is down (during its own update), so the card can show the progress of the run.
 */
data class SelfUpdateState(
    val status: SelfUpdateStatus? = null,
    /** False when the last status request failed, for example while Dockge restarts. */
    val reachable: Boolean = false,
    /** True from the moment the app asked for an update until the server reports its end (or the watch gives up). */
    val watching: Boolean = false,
    /** Why the last status request failed (unreachable, login refused ...). A later successful read clears it. */
    val error: String? = null,
    /** Why a start was refused (no update, not signed in, another run active ...). Only a new start clears it. */
    val notice: String? = null,
)
