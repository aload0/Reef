package dev.pranav.reef.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MindfulLaunchTargetEvaluatorTest {
    @Test
    fun googleAppOnlyMapsWhenGeminiAssistantActivityIsPresent() {
        assertEquals(
            "com.google.android.apps.bard",
            MindfulLaunchTargetEvaluator.getTargetPackage(
                packageName = "com.google.android.googlequicksearchbox",
                className = "com.google.android.apps.search.assistant.surfaces.voice.robin.main.MainActivity"
            )
        )

        assertEquals(
            "com.google.android.apps.bard",
            MindfulLaunchTargetEvaluator.getTargetPackage(
                packageName = "com.google.android.googlequicksearchbox",
                className = "com.google.android.apps.search.assistant.surfaces.voice.robin.ui.floaty.activity.FloatyActivity"
            )
        )

        assertEquals(
            "com.google.android.apps.bard",
            MindfulLaunchTargetEvaluator.getTargetPackage(
                packageName = "com.google.android.googlequicksearchbox",
                className = "com.google.android.apps.bard.shellapp.BardEntryPointActivity"
            )
        )

        assertEquals(
            "com.google.android.googlequicksearchbox",
            MindfulLaunchTargetEvaluator.getTargetPackage(
                packageName = "com.google.android.googlequicksearchbox",
                className = "com.google.android.apps.search.launcher.SearchActivity"
            )
        )
    }

    @Test
    fun bardPackageIsPreserved() {
        assertEquals(
            "com.google.android.apps.bard",
            MindfulLaunchTargetEvaluator.getTargetPackage(
                packageName = "com.google.android.apps.bard",
                className = "com.google.android.apps.bard.MainActivity"
            )
        )
    }

    @Test
    fun foregroundClassNamePreservesGeminiActivityAcrossDialogsAndResetsOnNavigation() {
        val robinActivity =
            "com.google.android.apps.search.assistant.surfaces.voice.robin.main.MainActivity"
        val googlePkg = MindfulLaunchTargetEvaluator.GOOGLE_APP_PACKAGE

        // A generic dialog or view in the same package must not overwrite the Robin activity.
        assertEquals(
            robinActivity,
            MindfulLaunchTargetEvaluator.resolveForegroundClassName(
                currentPackage = googlePkg,
                newPackage = googlePkg,
                currentClassName = robinActivity,
                newClassName = "android.widget.FrameLayout"
            )
        )

        // Navigating to a Google Search activity inside the same package updates the class name.
        assertEquals(
            "com.google.android.apps.search.launcher.SearchActivity",
            MindfulLaunchTargetEvaluator.resolveForegroundClassName(
                currentPackage = googlePkg,
                newPackage = googlePkg,
                currentClassName = robinActivity,
                newClassName = "com.google.android.apps.search.launcher.SearchActivity"
            )
        )

        // Switching to a different app resets the tracked class name.
        assertEquals(
            "com.example.MainActivity",
            MindfulLaunchTargetEvaluator.resolveForegroundClassName(
                currentPackage = googlePkg,
                newPackage = "com.example.app",
                currentClassName = robinActivity,
                newClassName = "com.example.MainActivity"
            )
        )
    }

    @Test
    fun contentEventDoesNotDebounceWindowStateOrDifferentTargetPackage() {
        // A content event for Google Search must not debounce a Gemini window event 50ms later.
        assertFalse(
            MindfulLaunchTargetEvaluator.shouldDebounceAppCheck(
                lastCheckedTargetPackage = MindfulLaunchTargetEvaluator.GOOGLE_APP_PACKAGE,
                lastCheckedAtMs = 1000L,
                lastCheckedWasWindowState = false,
                targetPackage = MindfulLaunchTargetEvaluator.BARD_PACKAGE,
                nowMs = 1050L,
                isWindowStateChanged = true,
                debounceMs = 500L
            )
        )

        // A content event must not debounce a window-state event even for the same target package.
        assertFalse(
            MindfulLaunchTargetEvaluator.shouldDebounceAppCheck(
                lastCheckedTargetPackage = MindfulLaunchTargetEvaluator.BARD_PACKAGE,
                lastCheckedAtMs = 1000L,
                lastCheckedWasWindowState = false,
                targetPackage = MindfulLaunchTargetEvaluator.BARD_PACKAGE,
                nowMs = 1050L,
                isWindowStateChanged = true,
                debounceMs = 500L
            )
        )

        // A content event following a window-state event for the same target within 500ms - is debounced.
        assertTrue(
            MindfulLaunchTargetEvaluator.shouldDebounceAppCheck(
                lastCheckedTargetPackage = MindfulLaunchTargetEvaluator.BARD_PACKAGE,
                lastCheckedAtMs = 1000L,
                lastCheckedWasWindowState = true,
                targetPackage = MindfulLaunchTargetEvaluator.BARD_PACKAGE,
                nowMs = 1050L,
                isWindowStateChanged = false,
                debounceMs = 500L
            )
        )
    }

    private fun resolvePostUnlockAction(
        isMindfulLaunchEnabled: Boolean = true,
        isPhoneUnlockEnabled: Boolean = true,
        isPromptAlreadyActive: Boolean = false,
        foregroundPackage: String? = "com.google.android.apps.nexuslauncher",
        foregroundClassName: String? = null,
        activeWindowPackage: String? = foregroundPackage,
        ownPackageName: String = "dev.pranav.reef",
        isMindfulApp: (String) -> Boolean = { false },
        isAppUnlocked: (String) -> Boolean = { false },
        isPhoneUnlockCooldownActive: Boolean = false
    ) = MindfulLaunchTargetEvaluator.resolvePostUnlockAction(
        isMindfulLaunchEnabled = isMindfulLaunchEnabled,
        isPhoneUnlockEnabled = isPhoneUnlockEnabled,
        isPromptAlreadyActive = isPromptAlreadyActive,
        foregroundPackage = foregroundPackage,
        foregroundClassName = foregroundClassName,
        activeWindowPackage = activeWindowPackage,
        ownPackageName = ownPackageName,
        isMindfulApp = isMindfulApp,
        isAppUnlocked = isAppUnlocked,
        isPhoneUnlockCooldownActive = isPhoneUnlockCooldownActive
    )

    @Test
    fun postUnlockActionHandlesHomeScreenCooldownAndDisabledStates() {
        // Disabled feature or active prompt does nothing.
        assertEquals(
            MindfulLaunchTargetEvaluator.PostUnlockAction.None,
            resolvePostUnlockAction(isMindfulLaunchEnabled = false)
        )
        assertEquals(
            MindfulLaunchTargetEvaluator.PostUnlockAction.None,
            resolvePostUnlockAction(isPromptAlreadyActive = true)
        )

        // Home screen prompts only when Phone Unlock cooldown has expired.
        assertEquals(
            MindfulLaunchTargetEvaluator.PostUnlockAction.PhoneUnlockPrompt,
            resolvePostUnlockAction(isPhoneUnlockCooldownActive = false)
        )
        assertEquals(
            MindfulLaunchTargetEvaluator.PostUnlockAction.None,
            resolvePostUnlockAction(isPhoneUnlockCooldownActive = true)
        )
    }

    @Test
    fun postUnlockActionPrioritizesExpiredMindfulAppAndFallsBackFromSystemUi() {
        val instagram = "com.instagram.android"
        val robinActivity =
            "com.google.android.apps.search.assistant.surfaces.voice.robin.main.MainActivity"

        // Expired Mindful app takes priority over Phone Unlock prompt.
        assertEquals(
            MindfulLaunchTargetEvaluator.PostUnlockAction.ForegroundAppCheck(
                packageName = instagram,
                className = "com.instagram.mainactivity.MainActivity",
                targetPackage = instagram
            ),
            resolvePostUnlockAction(
                foregroundPackage = instagram,
                foregroundClassName = "com.instagram.mainactivity.MainActivity",
                isMindfulApp = { it == instagram }
            )
        )

        // Expired Gemini inside Google app resolves to BARD_PACKAGE even during Phone Unlock cooldown.
        assertEquals(
            MindfulLaunchTargetEvaluator.PostUnlockAction.ForegroundAppCheck(
                packageName = MindfulLaunchTargetEvaluator.GOOGLE_APP_PACKAGE,
                className = robinActivity,
                targetPackage = MindfulLaunchTargetEvaluator.BARD_PACKAGE
            ),
            resolvePostUnlockAction(
                foregroundPackage = MindfulLaunchTargetEvaluator.GOOGLE_APP_PACKAGE,
                foregroundClassName = robinActivity,
                isMindfulApp = { it == MindfulLaunchTargetEvaluator.BARD_PACKAGE },
                isPhoneUnlockCooldownActive = true
            )
        )

        // Unlocked Mindful app skips the app prompt and falls back to Phone Unlock.
        assertEquals(
            MindfulLaunchTargetEvaluator.PostUnlockAction.PhoneUnlockPrompt,
            resolvePostUnlockAction(
                foregroundPackage = instagram,
                isMindfulApp = { it == instagram },
                isAppUnlocked = { true }
            )
        )

        // System UI foreground falls back to activeWindowPackage and clears stale className.
        assertEquals(
            MindfulLaunchTargetEvaluator.PostUnlockAction.ForegroundAppCheck(
                packageName = instagram,
                className = null,
                targetPackage = instagram
            ),
            resolvePostUnlockAction(
                foregroundPackage = MindfulLaunchTargetEvaluator.SYSTEM_UI_PACKAGE,
                foregroundClassName = "com.android.systemui.shade.NotificationShadeWindowView",
                activeWindowPackage = instagram,
                isMindfulApp = { it == instagram }
            )
        )
    }
}
