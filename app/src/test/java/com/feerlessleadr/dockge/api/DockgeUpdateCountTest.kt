package com.feerlessleadr.dockge.api

import org.junit.Assert.assertEquals
import org.junit.Test

class DockgeUpdateCountTest {
    private fun image(stack: String, image: String) = ImageUpdate(
        stack = stack, image = image, localDigest = "sha256:a", remoteDigest = "sha256:b",
        hasUpdate = true, lastChecked = null, ignored = false, error = null,
    )

    @Test fun dockgeImageIsLeftOutOfCountsButOtherStacksStay() {
        val updates = ServerUpdates(true, listOf(
            image("dockge", "ghcr.io/aerya/dockge-enhanced:latest"),
            image("web", "nginx:latest"),
        ))
        assertEquals(2, updates.availableCount)
        val filtered = updates.withoutDockgeImages("aerya/dockge-enhanced")
        assertEquals(1, filtered.availableCount)
        assertEquals(listOf("web"), filtered.images.map { it.stack })
    }
}
