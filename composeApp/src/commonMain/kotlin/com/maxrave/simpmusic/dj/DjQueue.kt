package com.maxrave.simpmusic.dj

/** null slots are spoken tracks; numbers point to music rows, never count announcements. */
internal fun djQueueOrder(count: Int, interval: Int, offset: Int = 0, spoken: Boolean = true): List<Int?> {
    require(interval == 5 || interval == 7)
    return buildList {
        repeat(count) { index ->
            if (spoken && (offset + index) % interval == 0) add(null)
            add(index)
        }
    }
}
