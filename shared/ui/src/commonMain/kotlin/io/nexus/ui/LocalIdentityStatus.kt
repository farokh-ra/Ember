package io.nexus.ui

import androidx.compose.runtime.staticCompositionLocalOf
import io.nexus.core.api.IdentityStatus

/**
 * Identity status provided by the platform shell.
 *
 * Screens use this to report the real local identity state. It
 * never implies that a profile was published or that a peer is reachable.
 */
public val LocalIdentityStatus =
    staticCompositionLocalOf {
        IdentityStatus.unavailable()
    }
