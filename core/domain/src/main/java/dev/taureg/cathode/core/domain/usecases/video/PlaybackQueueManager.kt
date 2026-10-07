/*
 * Copyright (c) 2026 mittwerk
 *
 * This program is free software: you can redistribute it and/or modify it under
 * the terms of the GNU General Public License as published by the Free Software Foundation,
 * either version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY;
 * without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program.
 * If not, see <https://www.gnu.org/licenses/>.
 */

package dev.taureg.cathode.core.domain.usecases.video

import dev.taureg.cathode.core.domain.CathodeVideoList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlaybackQueueManager @Inject constructor() {

    companion object {
        const val INITIAL_CHUNK_SIZE = 15
        const val CHUNK_SIZE = 15
        const val MAX_CAPACITY = 45
        const val MAX_HISTORY = 15
        const val PREFETCH_THRESHOLD = 5
    }

    private val _queue = MutableStateFlow<List<CathodeVideoList>>(emptyList())
    val queue: StateFlow<List<CathodeVideoList>> = _queue.asStateFlow()

    private val _currentVideoUuid = MutableStateFlow<String?>(null)
    val currentVideoUuid: StateFlow<String?> = _currentVideoUuid.asStateFlow()

    fun setQueue(
        videos: List<CathodeVideoList>,
        startUuid: String? = null,
        maxCapacity: Int = MAX_CAPACITY,
        maxHistory: Int = MAX_HISTORY,
    ) {
        val targetUuid = startUuid ?: videos.firstOrNull()?.uuid
        val windowed = if (videos.size > maxCapacity) {
            trimListToWindow(
                list = videos,
                currentUuid = targetUuid,
                maxCapacity = maxCapacity,
                maxHistory = maxHistory,
            )
        } else {
            videos
        }

        _queue.value = windowed
        _currentVideoUuid.value = if (windowed.any { it.uuid == targetUuid }) {
            targetUuid
        } else {
            windowed.firstOrNull()?.uuid
        }
    }

    fun appendChunk(
        newVideos: List<CathodeVideoList>,
        maxCapacity: Int = MAX_CAPACITY,
        maxHistory: Int = MAX_HISTORY,
    ) {
        if (newVideos.isEmpty()) return

        _queue.update { current ->
            val existingUuids = current.mapTo(HashSet()) { it.uuid }
            val uniqueNew = newVideos.filterNot { it.uuid in existingUuids }
            if (uniqueNew.isEmpty()) return@update current

            val combined = current + uniqueNew
            trimListToWindow(
                list = combined,
                currentUuid = _currentVideoUuid.value,
                maxCapacity = maxCapacity,
                maxHistory = maxHistory,
            )
        }
        if (_currentVideoUuid.value == null) {
            _currentVideoUuid.value = _queue.value.firstOrNull()?.uuid
        }
    }

    fun setCurrentVideo(
        uuid: String,
        maxCapacity: Int = MAX_CAPACITY,
        maxHistory: Int = MAX_HISTORY,
    ) {
        if (_queue.value.any { it.uuid == uuid }) {
            _currentVideoUuid.value = uuid
            trimSlidingWindow(maxCapacity, maxHistory)
        }
    }

    fun addToQueue(
        video: CathodeVideoList,
        maxCapacity: Int = MAX_CAPACITY,
        maxHistory: Int = MAX_HISTORY,
    ) {
        _queue.update { current ->
            if (current.any { it.uuid == video.uuid }) current
            else {
                trimListToWindow(
                    list = current + video,
                    currentUuid = _currentVideoUuid.value,
                    maxCapacity = maxCapacity,
                    maxHistory = maxHistory,
                )
            }
        }
        if (_currentVideoUuid.value == null) {
            _currentVideoUuid.value = video.uuid
        }
    }

    fun playNextInQueue(
        video: CathodeVideoList,
        currentUuid: String?,
        maxCapacity: Int = MAX_CAPACITY,
        maxHistory: Int = MAX_HISTORY,
    ) {
        val targetUuid = currentUuid ?: _currentVideoUuid.value
        if (video.uuid == targetUuid) return

        _queue.update { current ->
            val listWithoutTarget = current.filterNot { it.uuid == video.uuid }
            val currentIndex = listWithoutTarget.indexOfFirst { it.uuid == targetUuid }

            val inserted = buildList(listWithoutTarget.size + 1) {
                if (currentIndex != -1) {
                    addAll(listWithoutTarget.subList(0, currentIndex + 1))
                    add(video)
                    addAll(listWithoutTarget.subList(currentIndex + 1, listWithoutTarget.size))
                } else {
                    add(video)
                    addAll(listWithoutTarget)
                }
            }
            trimListToWindow(
                list = inserted,
                currentUuid = _currentVideoUuid.value,
                maxCapacity = maxCapacity,
                maxHistory = maxHistory,
            )
        }
    }

    fun setQueueIfEmpty(videos: List<CathodeVideoList>, startUuid: String? = null) {
        if (_queue.value.isEmpty()) {
            setQueue(videos, startUuid)
        }
    }

    fun removeFromQueue(videoUuid: String) {
        _queue.update { current -> current.filterNot { it.uuid == videoUuid } }
        if (_currentVideoUuid.value == videoUuid) {
            _currentVideoUuid.value = _queue.value.firstOrNull()?.uuid
        }
    }

    fun clearQueue() {
        _queue.value = emptyList()
        _currentVideoUuid.value = null
    }

    fun getNextVideo(currentUuid: String? = _currentVideoUuid.value): CathodeVideoList? {
        val currentQueue = _queue.value
        val currentIndex = currentQueue.indexOfFirst { it.uuid == currentUuid }
        if (currentIndex == -1) return null
        return currentQueue.getOrNull(currentIndex + 1)
    }

    fun getPreviousVideo(currentUuid: String? = _currentVideoUuid.value): CathodeVideoList? {
        val currentQueue = _queue.value
        val currentIndex = currentQueue.indexOfFirst { it.uuid == currentUuid }
        if (currentIndex <= 0) return null
        return currentQueue.getOrNull(currentIndex - 1)
    }

    fun playNext(
        maxCapacity: Int = MAX_CAPACITY,
        maxHistory: Int = MAX_HISTORY,
    ): CathodeVideoList? {
        val next = getNextVideo()
        if (next != null) {
            _currentVideoUuid.value = next.uuid
            trimSlidingWindow(maxCapacity, maxHistory)
        }
        return next
    }

    fun playPrevious(): CathodeVideoList? {
        val prev = getPreviousVideo()
        if (prev != null) {
            _currentVideoUuid.value = prev.uuid
        }
        return prev
    }

    fun moveItem(fromIndex: Int, toIndex: Int) {
        _queue.update { current ->
            if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) {
                return@update current
            }
            current.toMutableList().apply {
                add(toIndex, removeAt(fromIndex))
            }
        }
    }

    fun remainingUpcomingCount(currentUuid: String? = _currentVideoUuid.value): Int {
        val currentQueue = _queue.value
        val currentIndex = currentQueue.indexOfFirst { it.uuid == currentUuid }
        if (currentIndex == -1) return 0
        return (currentQueue.size - 1 - currentIndex).coerceAtLeast(0)
    }

    fun shouldPrefetchMore(
        threshold: Int = PREFETCH_THRESHOLD,
        currentUuid: String? = _currentVideoUuid.value,
    ): Boolean {
        return remainingUpcomingCount(currentUuid) <= threshold
    }

    fun trimSlidingWindow(
        maxCapacity: Int = MAX_CAPACITY,
        maxHistory: Int = MAX_HISTORY,
    ) {
        _queue.update { current ->
            trimListToWindow(
                list = current,
                currentUuid = _currentVideoUuid.value,
                maxCapacity = maxCapacity,
                maxHistory = maxHistory,
            )
        }
    }

    private fun trimListToWindow(
        list: List<CathodeVideoList>,
        currentUuid: String?,
        maxCapacity: Int = MAX_CAPACITY,
        maxHistory: Int = MAX_HISTORY,
    ): List<CathodeVideoList> {
        val currentIndex = list.indexOfFirst { it.uuid == currentUuid }
        if (currentIndex == -1) {
            return if (list.size > maxCapacity) list.take(maxCapacity) else list
        }

        val dropHeadCount = if (currentIndex > maxHistory) currentIndex - maxHistory else 0
        val afterHeadTrim = if (dropHeadCount > 0) list.drop(dropHeadCount) else list

        return if (afterHeadTrim.size > maxCapacity) {
            afterHeadTrim.take(maxCapacity)
        } else {
            afterHeadTrim
        }
    }
}
