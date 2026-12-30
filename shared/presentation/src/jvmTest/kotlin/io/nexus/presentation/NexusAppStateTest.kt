package io.nexus.presentation

import io.nexus.presentation.navigation.AppDestination
import io.nexus.presentation.navigation.NavigationState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NexusAppStateTest {
    @Test
    fun initialFirstLaunchStateStartsAtWelcome() {
        val state = NexusAppState.initial(themeMode = ThemeMode.DARK)

        assertEquals(AppDestination.Welcome, state.destination)
        assertEquals(ThemeMode.DARK, state.themeMode)
        assertFalse(state.canGoBack)
        assertNull(state.displayName)
    }

    @Test
    fun nonFirstLaunchStateStartsAtExploreWithoutIdentityName() {
        val state = NexusAppState.initial(firstLaunch = false)

        assertEquals(AppDestination.Explore, state.destination)
        assertNull(state.displayName)
    }

    @Test
    fun completingIdentityOnboardingResetsToExplore() {
        val state =
            NexusAppState
                .initial()
                .navigateTo(AppDestination.IdentitySetup)
                .completeIdentityOnboarding("  Sam Rivera  ")

        assertEquals(AppDestination.Explore, state.destination)
        assertEquals(listOf(AppDestination.Explore), state.navigation.backStack)
        assertEquals("Sam Rivera", state.displayName)
    }

    @Test
    fun blankIdentityNameIsNotStored() {
        val state = NexusAppState.initial().completeIdentityOnboarding("   ")

        assertNull(state.displayName)
    }

    @Test
    fun sectionSelectionResetsToTheSectionRoot() {
        val explore =
            NexusAppState
                .initial(firstLaunch = false)
                .navigateTo(AppDestination.FileDetails("publication-1"))
        val downloads = explore.selectSection(AppDestination.Downloads)

        assertEquals(AppDestination.Downloads, downloads.destination)
        assertEquals(downloads, downloads.back())
    }

    @Test
    fun rootBackIsANoOp() {
        val state = NexusAppState.initial(firstLaunch = false)

        assertEquals(state, state.back())
    }

    @Test
    fun themeChangesAreRetained() {
        val state =
            NexusAppState
                .initial()
                .setThemeMode(ThemeMode.LIGHT)

        assertEquals(ThemeMode.LIGHT, state.themeMode)
    }

    @Test
    fun persistenceTokensRoundTripAllAppState() {
        val original =
            NexusAppState
                .initial(themeMode = ThemeMode.DARK)
                .completeIdentityOnboarding("Ada Lovelace")
                .navigateTo(AppDestination.Profile)
                .navigateTo(AppDestination.FileDetails("publication-1"))

        val restored = NexusAppState.fromPersistenceTokens(original.toPersistenceTokens())

        assertEquals(original, restored)
    }

    @Test
    fun malformedPersistenceTokensAreRejected() {
        val valid = NexusAppState.initial().toPersistenceTokens()

        assertNull(NexusAppState.fromPersistenceTokens(emptyList()))
        assertNull(NexusAppState.fromPersistenceTokens(listOf("wrong-version") + valid.drop(1)))
        assertNull(NexusAppState.fromPersistenceTokens(valid.dropLast(1)))
        assertNull(NexusAppState.fromPersistenceTokens(valid + "extra"))
        assertNull(
            NexusAppState.fromPersistenceTokens(
                valid.toMutableList().also { it[3] = "NOT_A_COUNT" },
            ),
        )
        assertNull(
            NexusAppState.fromPersistenceTokens(
                valid.toMutableList().also { it[4] = "unknown-route" },
            ),
        )
        assertNull(
            NexusAppState.fromPersistenceTokens(
                listOf("nexus-app-state-v1", "SYSTEM", "READY", "ONLINE", "false", "", "1", "explore"),
            ),
        )
    }

    @Test
    fun themeStorageFallsBackSafely() {
        assertEquals(ThemeMode.DARK, ThemeMode.fromStorage("DARK"))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromStorage("LIGHT"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorage("SYSTEM"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorage("not-a-mode"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorage(null))
    }

    @Test
    fun restoredNavigationKeepsDetailScreenAndBackPath() {
        val state =
            NexusAppState
                .initial(firstLaunch = false)
                .selectSection(AppDestination.Search)
                .navigateTo(AppDestination.FileDetails("publication-1"))

        val restored =
            NexusAppState.fromPersistenceTokens(state.toPersistenceTokens())
                ?: error("state should restore")

        assertEquals(AppDestination.FileDetails("publication-1"), restored.destination)
        assertEquals(
            NavigationState
                .of(AppDestination.Search)
                .push(AppDestination.FileDetails("publication-1")),
            restored.navigation,
        )
        assertTrue(restored.canGoBack)
    }
}
