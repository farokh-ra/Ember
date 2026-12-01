package io.nexus.core.client

import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Checks the Windows DPAPI store against the real crypt32/kernel32 APIs.
 *
 * The regression this covers is a fresh install where the first secret could
 * not be written: `LocalFree` was looked up on crypt32, so sealing threw and the
 * core stayed unavailable until the user wiped the data root.
 */
@EnabledOnOs(OS.WINDOWS)
class DpapiSecretStoreTest {
    @Test
    fun writesTheSealedSecretAndReloadsTheSameBytes(
        @TempDir directory: Path,
    ) {
        val first = DpapiSecretStore(directory.toString()).loadOrCreate()

        assertEquals(32, first.size)
        val secretFile = directory.resolve("local-secret.bin")
        assertTrue(Files.isRegularFile(secretFile), "the sealed secret file should exist")
        val sealed = Files.readAllBytes(secretFile)
        assertTrue(sealed.size > FILE_MAGIC_BYTES, "the sealed payload should be longer than the magic")
        assertContentEquals("EMB1".encodeToByteArray(), sealed.copyOfRange(0, FILE_MAGIC_BYTES))

        val second = DpapiSecretStore(directory.toString()).loadOrCreate()
        assertContentEquals(first, second, "a reload should unseal the same secret")
    }

    private companion object {
        private const val FILE_MAGIC_BYTES = 4
    }
}
