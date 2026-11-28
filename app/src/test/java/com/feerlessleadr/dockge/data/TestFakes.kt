package com.feerlessleadr.dockge.data

import com.feerlessleadr.dockge.api.DockgeSocket
import com.feerlessleadr.dockge.api.SocketState
import com.feerlessleadr.dockge.core.Instance
import com.feerlessleadr.dockge.core.InstanceStore
import com.feerlessleadr.dockge.core.TokenVault
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.JsonElement

internal class FakeSocket : DockgeSocket {
    val stateFlow = MutableStateFlow<SocketState>(SocketState.Disconnected)
    override val state: StateFlow<SocketState> = stateFlow
    val calls = mutableListOf<Pair<String, List<JsonElement>>>()
    var handler: (String, List<JsonElement>) -> JsonElement = { e, _ -> error("unexpected call $e") }
    var autoConnect = true
    var closed = false
    private var generation = 0

    override fun connect() {
        stateFlow.value = SocketState.Connecting
        if (autoConnect) stateFlow.value = SocketState.Connected(++generation)
    }

    override fun close() {
        closed = true
        stateFlow.value = SocketState.Disconnected
    }

    /** For tests that need a call that suspends (never answers, or answers later). */
    var suspendHandler: (suspend (String, List<JsonElement>) -> JsonElement)? = null

    override suspend fun call(event: String, args: List<JsonElement>, timeoutMs: Long): JsonElement {
        calls += event to args
        suspendHandler?.let { return it(event, args) }
        return handler(event, args)
    }

    val pushes = MutableSharedFlow<Pair<String, List<JsonElement>>>(extraBufferCapacity = 64)

    override fun events(event: String): Flow<List<JsonElement>> = pushes.filter { it.first == event }.map { it.second }

    fun push(event: String, vararg args: JsonElement) { pushes.tryEmit(event to args.toList()) }

    fun reconnect() {
        stateFlow.value = SocketState.Disconnected
        stateFlow.value = SocketState.Connected(++generation)
    }
}

internal class MemoryVault : TokenVault {
    val map = mutableMapOf<String, String>()
    override fun get(instanceId: String) = map[instanceId]
    override fun put(instanceId: String, token: String) { map[instanceId] = token }
    override fun remove(instanceId: String) { map.remove(instanceId) }
}

internal class MemoryInstanceStore(var saved: List<Instance> = emptyList()) : InstanceStore {
    var saves = 0
    override fun load(): List<Instance> = saved
    override fun save(instances: List<Instance>) { saved = instances; saves++ }
}

/** Stands in for the Dockge self-update REST calls in tests that are not about them: no network, an immediate refusal. */
internal object NoSelfUpdateApi : com.feerlessleadr.dockge.api.SelfUpdateApi {
    override suspend fun check(baseUrl: String, token: String): com.feerlessleadr.dockge.api.SelfUpdateStatus =
        throw com.feerlessleadr.dockge.api.ApiException("No self-update server in this test.")

    override suspend fun status(baseUrl: String, token: String): com.feerlessleadr.dockge.api.SelfUpdateStatus =
        throw com.feerlessleadr.dockge.api.ApiException("No self-update server in this test.")

    override suspend fun start(baseUrl: String, token: String, targetImage: String): com.feerlessleadr.dockge.api.SelfUpdateOperation =
        throw com.feerlessleadr.dockge.api.ApiException("No self-update server in this test.")
}
