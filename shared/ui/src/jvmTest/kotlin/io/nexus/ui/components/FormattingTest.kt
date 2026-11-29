package io.nexus.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals

class FormattingTest {
    @Test
    fun bytesBelowOneKilobyteStayInBytes() {
        assertEquals("0 B", formatByteSize(0))
        assertEquals("512 B", formatByteSize(512))
    }

    @Test
    fun largerSizesUseBinaryUnits() {
        assertEquals("1 KB", formatByteSize(1_024))
        assertEquals("1.5 KB", formatByteSize(1_536))
        assertEquals("1 MB", formatByteSize(1_048_576))
        assertEquals("2.5 GB", formatByteSize(2_684_354_560))
    }

    @Test
    fun aNegativeSizeIsNotRenderedAsBytes() {
        assertEquals("—", formatByteSize(-1))
    }
}
