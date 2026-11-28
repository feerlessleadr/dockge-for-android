package com.feerlessleadr.dockge.ui.instances

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.feerlessleadr.dockge.DockgeApp
import com.feerlessleadr.dockge.data.ServerStacks
import com.feerlessleadr.dockge.api.Stack
import com.feerlessleadr.dockge.api.StackDetail
import com.feerlessleadr.dockge.api.StackStatus
import com.feerlessleadr.dockge.core.Instance
import com.feerlessleadr.dockge.data.ConnectionState
import com.feerlessleadr.dockge.api.DockgeSocket
import com.feerlessleadr.dockge.api.ServerUpdates
import com.feerlessleadr.dockge.api.SelfUpdatePolicy
import com.feerlessleadr.dockge.api.SocketState
import com.feerlessleadr.dockge.data.UpdateAll
import com.feerlessleadr.dockge.data.UpdateAllState
import com.feerlessleadr.dockge.data.UpdateTarget
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.onEach
import com.feerlessleadr.dockge.data.SelfUpdateState
import com.feerlessleadr.dockge.data.Action
import com.feerlessleadr.dockge.data.ActionOutcome
import com.feerlessleadr.dockge.data.ContainerAction
import com.feerlessleadr.dockge.data.ActionState
import com.feerlessleadr.dockge.data.StackAction
import com.feerlessleadr.dockge.data.StackActionRunner
import com.feerlessleadr.dockge.data.StackDetailLoader
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class InstanceRow(
    val instance: Instance,
    val state: ConnectionState,
    val stackCount: Int?,
    val runningCount: Int?,
    /** More than 1 when other Dockge servers are linked to this instance. */
    val serverCount: Int = 1,
    /** Stacks with an image update on all servers, or null until the server was asked. */
    val updateCount: Int? = null,
    /** True when the Dockge-Enhanced image of this instance has a newer version (the safe self-update offers it). */
    val dockgeUpdate: Boolean = false,
    /** Why the Dockge update status could not be read (shown on the card), or null. */
    val dockgeUpdateNote: String? = null,
) {
    /** Stacks with an image update plus Dockge itself when it has one. */
    val updateTotal: Int get() = (updateCount ?: 0) + if (dockgeUpdate) 1 else 0
}

data class ActionKey(val instanceId: String, val endpoint: String, val stackName: String)

/** [target] is what the action works on (the stack's or the container's name). */
data class ActionUi(val key: ActionKey, val action: Action, val target: String, val state: ActionState)

class InstancesViewModel(app: Application) : AndroidViewModel(app) {
    private val container = (app as DockgeApp).container

    val rows: StateFlow<List<InstanceRow>> = combine(
        container.instances.instances, container.sessions.states, container.sessions.stackLists, container.sessions.updates,
        container.sessions.selfUpdate,
    ) { list, states, stacks, updates, self ->
        list.map {
            val servers = stacks[it.id]
            // Only this instance's own stacks: a linked server is its own instance in the app now.
            val own = servers?.firstOrNull { sv -> sv.endpoint.isEmpty() }?.stacks
            InstanceRow(
                instance = it,
                state = states[it.id] ?: ConnectionState.Connecting,
                stackCount = own?.size,
                runningCount = own?.count { st -> st.status == StackStatus.Running },
                serverCount = 1,
                updateCount = updates[it.id]?.get("")?.withoutDockgeImages(self[it.id]?.status?.repo ?: UpdateAll.DEFAULT_DOCKGE_REPO)?.availableCount,
                dockgeUpdate = self[it.id]?.status?.updateAvailable == true,
                dockgeUpdateNote = self[it.id]?.takeIf { st -> st.status == null }?.error,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val alerts get() = container.alerts

    fun get(id: String): Instance? = container.instances.get(id)

    fun add(name: String, address: String, color: Long): Result<Instance> = container.instances.add(name, address, color)

    fun update(id: String, name: String, address: String, color: Long): Result<Instance> =
        container.instances.update(id, name, address, color)

    fun delete(id: String) = container.instances.delete(id)

    fun reconnect(id: String) = container.sessions.reconnect(id)

    fun signOut(id: String) {
        container.sessions.session(id)?.signOut()
        // signOut() stops the session; a fresh one shows the sign-in form again.
        container.sessions.reconnect(id)
    }

    fun submitCredentials(id: String, username: String, password: String) =
        container.sessions.session(id)?.submitCredentials(username, password)

    fun submitCode(id: String, code: String) = container.sessions.session(id)?.submitCode(code)

    /** The diagnostics log of one instance (debug builds show it). */
    fun log(id: String) = container.sessions.log(id)

    /** The connection state of one instance (for banners on the stack screens). */
    fun connection(id: String): Flow<ConnectionState> = container.sessions.states.map { it[id] ?: ConnectionState.Disconnected }

    /** The last pushed stack list of one instance, or null before the first push. */
    fun stacks(id: String): Flow<List<ServerStacks>?> = container.sessions.stackLists.map { it[id] }

    /** This instance's own stacks (not those of linked servers), or null before the first stack list. */
    fun ownStacks(id: String): Flow<List<Stack>?> = container.sessions.stackLists.map { lists -> lists[id]?.firstOrNull { it.endpoint.isEmpty() }?.stacks }

    /** The image watcher's result per server endpoint of one instance, or null before the first answer. */
    fun updates(id: String): Flow<Map<String, ServerUpdates>?> = combine(container.sessions.updates, container.sessions.selfUpdate) { all, self ->
        val repo = self[id]?.status?.repo ?: UpdateAll.DEFAULT_DOCKGE_REPO
        all[id]?.mapValues { (_, servers) -> servers.withoutDockgeImages(repo) }
    }

    /** Asks the instance's servers for their update status now (read only). */
    suspend fun refreshUpdates(id: String) = container.sessions.refreshUpdates(id)

    /** The Dockge-Enhanced update state of one instance, or null before the first status request. */
    fun selfUpdate(id: String): Flow<SelfUpdateState?> = container.sessions.selfUpdate.map { it[id] }

    /** Starts the safe Dockge self-update (backup, health check, rollback on the server). The caller shows the confirm dialog first. */
    fun updateDockge(instanceId: String) = container.sessions.startSelfUpdate(instanceId)

    /** Asks the server about its own update now (read only). */
    suspend fun refreshSelfUpdate(id: String) = container.sessions.refreshSelfUpdate(id)

    /** Asks the server to check the registry for a Dockge update now, then reads the result (what the web does on its Updates tab). */
    suspend fun checkSelfUpdate(id: String) = container.sessions.refreshSelfUpdate(id, forceCheck = true)

    /**
     * The name of this instance's own Dockge stack, found from the server's image list (which names every stack and its
     * images, before the Dockge image is hidden from the update views), or null when it cannot be told.
     */
    fun dockgeStack(id: String): Flow<String?> = combine(container.sessions.updates, container.sessions.selfUpdate) { all, self ->
        val repo = self[id]?.status?.repo
        all[id]?.get("")?.images?.firstOrNull { SelfUpdatePolicy.isDockgeImage(it.image, repo ?: SelfUpdatePolicy.DEFAULT_REPO) }?.stack
    }

    /** Starts an update of the whole stack: pull, then recreate. The caller shows the confirm dialog first. */
    fun updateStack(instanceId: String, endpoint: String, stackName: String) = runAction(instanceId, endpoint, stackName, StackAction.Update)

    /** The stacks "update all" would update now on this instance (Dockge itself is never one of them). */
    fun updateAllTargets(instanceId: String): List<UpdateTarget> = UpdateAll.plan(
        container.sessions.stackLists.value[instanceId].orEmpty().filter { it.endpoint.isEmpty() },
        container.sessions.updates.value[instanceId].orEmpty().filterKeys { it.isEmpty() },
        container.sessions.selfUpdate.value[instanceId]?.status?.repo,
    )

    private val _updateAll = MutableStateFlow<UpdateAllState?>(null)

    /** The "update all" run of this app session, or null before the first one. Lives here so leaving the screen does not lose it. */
    val updateAll: StateFlow<UpdateAllState?> = _updateAll.asStateFlow()

    /**
     * Updates every stack in [updateAllTargets], one after another, with the same server call as the stack's own Update
     * button. Returns a refusal message, or null when the run started. The caller shows the confirm dialog first.
     */
    fun startUpdateAll(instanceId: String): String? {
        if (_updateAll.value?.running == true) return "An update all is already running."
        if (_action.value?.state?.running == true) return "Another action is running. Wait for it to finish."
        val self = container.sessions.selfUpdate.value[instanceId]
        if (self?.watching == true || SelfUpdatePolicy.isActive(self?.status?.operation)) return "Dockge is updating itself. Wait for that to finish."
        val targets = updateAllTargets(instanceId)
        if (targets.isEmpty()) return "No stacks have updates to install."
        val socket = container.sessions.session(instanceId)?.socket ?: return "This instance is not connected."
        viewModelScope.launch {
            UpdateAll.run(
                targets = targets,
                isConnected = { socket.state.value is SocketState.Connected },
                runOne = { t, onOutput ->
                    StackActionRunner.run(socket, t.stackName, t.endpoint, StackAction.Update)
                        .onEach { onOutput(it.output) }
                        .last().outcome ?: ActionOutcome.Failed("No result from the server.")
                },
                onChange = { _updateAll.value = it },
            )
            container.sessions.refreshUpdates(instanceId)
        }
        return null
    }

    /** Closes a finished "update all" summary. A running one cannot be dismissed. */
    fun dismissUpdateAll() {
        if (_updateAll.value?.running == false) _updateAll.value = null
    }

    private val _action = MutableStateFlow<ActionUi?>(null)

    /** The write action that is running or just ended (one at a time, app wide). The detail screen of its stack shows it. */
    val action: StateFlow<ActionUi?> = _action.asStateFlow()

    /** Starts [action] on a stack. Ignored while another action is running. Lives in the ViewModel so leaving the screen or rotating does not lose the output. */
    fun runAction(instanceId: String, endpoint: String, stackName: String, action: StackAction) =
        launchAction(ActionKey(instanceId, endpoint, stackName), action, stackName) { socket ->
            StackActionRunner.run(socket, stackName, endpoint, action)
        }

    /** Start, stop or restart one container of a stack. [target] is its name, for the titles. */
    fun runContainerAction(instanceId: String, endpoint: String, stackName: String, containerId: String, target: String, action: ContainerAction) =
        launchAction(ActionKey(instanceId, endpoint, stackName), action, target) { socket ->
            StackActionRunner.runContainer(socket, stackName, containerId, endpoint, action)
        }

    private fun launchAction(key: ActionKey, action: Action, target: String, start: (DockgeSocket) -> Flow<ActionState>) {
        if (_action.value?.state?.running == true) return
        if (_updateAll.value?.running == true) {
            _action.value = ActionUi(key, action, target, ActionState(outcome = ActionOutcome.Failed("An update all is running. Wait for it to finish.")))
            return
        }
        val socket = container.sessions.session(key.instanceId)?.socket
        if (socket == null) {
            _action.value = ActionUi(key, action, target, ActionState(outcome = ActionOutcome.Failed("This instance is not connected.")))
            return
        }
        _action.value = ActionUi(key, action, target, ActionState())
        viewModelScope.launch {
            start(socket).collect { _action.value = ActionUi(key, action, target, it) }
        }
    }

    /** Clears a finished action. A running one cannot be dismissed. */
    fun dismissAction() {
        if (_action.value?.state?.running == false) _action.value = null
    }

    /** Read-only: service status and container list of one stack on one server ("" = the instance itself). */
    suspend fun loadDetail(instanceId: String, endpoint: String, stackName: String): Result<StackDetail> {
        val session = container.sessions.session(instanceId)
            ?: return Result.failure(IllegalStateException("This instance is not connected."))
        return StackDetailLoader.load(session.socket, stackName, endpoint)
    }
}
