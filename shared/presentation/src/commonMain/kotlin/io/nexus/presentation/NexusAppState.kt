package io.nexus.presentation

import io.nexus.presentation.navigation.AppDestination
import io.nexus.presentation.navigation.NavigationState

/**
 * Immutable application state shared by both shells.
 *
 * The state is platform-free so navigation, theme, and identity transitions can
 * be covered by JVM tests. The identity itself lives in the core and is
 * surfaced separately, never stored here.
 */
public data class NexusAppState(
    public val navigation: NavigationState,
    public val themeMode: ThemeMode,
    public val displayName: String?,
) {
    /** The screen currently shown. */
    public val destination: AppDestination
        get() = navigation.current

    /** Primary section highlighted in navigation chrome. */
    public val activeSection: AppDestination?
        get() = navigation.activeSection

    /** True when a back action can pop to another screen. */
    public val canGoBack: Boolean
        get() = navigation.canGoBack

    /** Pushes a screen onto the current journey. */
    public fun navigateTo(destination: AppDestination): NexusAppState = copy(navigation = navigation.push(destination))

    /** Switches primary section and resets that section's stack. */
    public fun selectSection(destination: AppDestination): NexusAppState =
        copy(navigation = navigation.selectSection(destination))

    /** Pops one screen. At the root this is a no-op. */
    public fun back(): NexusAppState = copy(navigation = navigation.back())

    /** Lands in the app after a real local identity was created. */
    public fun completeIdentityOnboarding(displayName: String? = null): NexusAppState =
        copy(
            navigation = NavigationState.of(AppDestination.Explore),
            displayName = displayName?.trim()?.takeIf { it.isNotEmpty() },
        )

    /** Changes the saved appearance preference. */
    public fun setThemeMode(mode: ThemeMode): NexusAppState = copy(themeMode = mode)

    /** Serializes the full app state into platform-saveable strings. */
    public fun toPersistenceTokens(): List<String> =
        buildList {
            add(PERSISTENCE_VERSION)
            add(themeMode.name)
            add(displayName.orEmpty())
            add(navigation.backStack.size.toString())
            addAll(navigation.toRouteTokens())
        }

    public companion object {
        private const val PERSISTENCE_VERSION: String = "nexus-app-state-v2"
        private const val HEADER_SIZE: Int = 4
        private const val TOKEN_THEME: Int = 1
        private const val TOKEN_DISPLAY_NAME: Int = 2
        private const val TOKEN_ROUTE_COUNT: Int = 3

        /** Creates the first-launch state. */
        public fun initial(
            themeMode: ThemeMode = ThemeMode.SYSTEM,
            firstLaunch: Boolean = true,
        ): NexusAppState =
            NexusAppState(
                navigation =
                    if (firstLaunch) {
                        NavigationState.initial()
                    } else {
                        NavigationState.of(AppDestination.Explore)
                    },
                themeMode = themeMode,
                displayName = null,
            )

        /**
         * Restores app state from persistence tokens.
         *
         * Invalid versions, malformed fields, and unknown routes return null so
         * the shell can safely fall back to a first-launch state.
         */
        @Suppress("ReturnCount") // Each malformed field exits early.
        public fun fromPersistenceTokens(tokens: List<String>): NexusAppState? {
            if (tokens.size < HEADER_SIZE || tokens.first() != PERSISTENCE_VERSION) {
                return null
            }
            val themeMode = ThemeMode.fromStorage(tokens[TOKEN_THEME])
            val displayName = tokens[TOKEN_DISPLAY_NAME].trim().takeIf { it.isNotEmpty() }
            val routeCount = tokens[TOKEN_ROUTE_COUNT].toIntOrNull()?.takeIf { it > 0 } ?: return null
            val routes = tokens.drop(HEADER_SIZE)
            if (routes.size != routeCount) {
                return null
            }
            val navigation = NavigationState.fromRouteTokens(routes) ?: return null
            return NexusAppState(
                navigation = navigation,
                themeMode = themeMode,
                displayName = displayName,
            )
        }
    }
}
