package com.krishna.zevu.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

/**
 * Centralized event coordinator backed by the Rust `PriorityEngine` via JNI.
 * Thread-safe, deduplicating, expiration-aware, and supports pinning + manual switching.
 */
object EventHub {

    private val eventsById = ConcurrentHashMap<String, IslandEvent>()

    private val _activeEvent = MutableStateFlow<IslandEvent?>(null)
    val activeEvent: StateFlow<IslandEvent?> = _activeEvent.asStateFlow()

    private val _allEvents = MutableStateFlow<List<IslandEvent>>(emptyList())
    val allEvents: StateFlow<List<IslandEvent>> = _allEvents.asStateFlow()

    private val _overlayRunning = MutableStateFlow(false)
    val overlayRunning: StateFlow<Boolean> = _overlayRunning.asStateFlow()

    private val _listenerConnected = MutableStateFlow(false)
    val listenerConnected: StateFlow<Boolean> = _listenerConnected.asStateFlow()

    private val _mediaActive = MutableStateFlow(false)
    val mediaActive: StateFlow<Boolean> = _mediaActive.asStateFlow()

    fun setOverlayRunning(running: Boolean) {
        _overlayRunning.value = running
    }

    fun setListenerConnected(connected: Boolean) {
        _listenerConnected.value = connected
    }

    fun setMediaActive(active: Boolean) {
        _mediaActive.value = active
    }

    @Synchronized
    fun post(event: IslandEvent, prioritizeMediaOverNotifications: Boolean = true) {
        val now = System.currentTimeMillis()
        // Remove stale entries sharing the same dedupKey so memory stays tight
        eventsById.entries.removeIf { it.key != event.id && event.dedupKey.isNotEmpty() && it.value.dedupKey == event.dedupKey }
        eventsById[event.id] = event

        val priorityOverride = if (!prioritizeMediaOverNotifications) {
            when (event.type) {
                EventType.MESSAGE -> 260
                EventType.NOTIFICATION -> 280
                EventType.MEDIA -> 350
                else -> 0
            }
        } else {
            0
        }

        val activeId = RustBridge.pushEvent(
            id = event.id,
            dedupKey = event.dedupKey,
            kindCode = event.type.rustCode,
            priorityOverride = priorityOverride,
            createdMs = now,
            ttlMs = event.ttlMs,
            pinned = event.pinned,
            urgent = event.urgent
        )
        syncState(activeId, now)
    }

    @Synchronized
    fun updateInPlace(id: String, transform: (IslandEvent) -> IslandEvent) {
        val existing = eventsById[id] ?: return
        val updated = transform(existing)
        eventsById[id] = updated
        syncState(RustBridge.getActiveEventId(), System.currentTimeMillis())
    }

    @Synchronized
    fun remove(id: String) {
        eventsById.remove(id)
        val activeId = RustBridge.removeEvent(id)
        syncState(activeId, System.currentTimeMillis())
    }

    @Synchronized
    fun togglePin(id: String) {
        val existing = eventsById[id] ?: return
        val nextPinned = !existing.pinned
        eventsById[id] = existing.copy(pinned = nextPinned)
        val activeId = RustBridge.setPinned(id, nextPinned)
        syncState(activeId, System.currentTimeMillis())
    }

    @Synchronized
    fun cycle(direction: Int): IslandEvent? {
        val activeId = RustBridge.cycleEvent(direction)
        syncState(activeId, System.currentTimeMillis())
        return _activeEvent.value
    }

    @Synchronized
    fun pruneExpired() {
        val now = System.currentTimeMillis()
        eventsById.entries.removeIf { (_, ev) ->
            !ev.pinned && ev.ttlMs > 0L && (ev.timestampMs + ev.ttlMs) <= now
        }
        val activeId = RustBridge.getActiveEventId(now)
        syncState(activeId, now)
    }

    @Synchronized
    fun clearAll() {
        eventsById.clear()
        RustBridge.clearEvents()
        _activeEvent.value = null
        _allEvents.value = emptyList()
    }

    private fun syncState(rustActiveId: String?, now: Long) {
        val orderedIds = RustBridge.getOrderedIds(now)
        val ordered = if (orderedIds.isNotEmpty()) {
            orderedIds.mapNotNull { eventsById[it] }
        } else {
            eventsById.values.sortedWith(
                compareBy<IslandEvent> { it.type.rustCode }.thenByDescending { it.timestampMs }
            )
        }
        _allEvents.value = ordered
        _activeEvent.value = when {
            rustActiveId != null && eventsById.containsKey(rustActiveId) -> eventsById[rustActiveId]
            else -> ordered.firstOrNull()
        }
    }
}
