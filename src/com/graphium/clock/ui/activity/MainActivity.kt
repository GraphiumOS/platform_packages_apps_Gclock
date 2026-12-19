package com.graphium.clock.ui.activity

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.graphium.clock.data.SettingsManager
import com.graphium.clock.ui.components.ClockDestination
import com.graphium.clock.ui.components.ClockGradientBackground
import com.graphium.clock.ui.components.FloatingPixelNavBar
import com.graphium.clock.ui.screens.AlarmTab
import com.graphium.clock.ui.screens.ClockTab
import com.graphium.clock.ui.screens.StopwatchTab
import com.graphium.clock.ui.screens.TimerTab
import com.graphium.clock.ui.theme.GraphiumClockTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val requestedTabState = mutableIntStateOf(TAB_ALARM)
    private val themeModeState = mutableStateOf(SettingsManager.ClockThemeMode.SYSTEM)
    private val dynamicColorState = mutableStateOf(true)


    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SettingsManager.init(this)
        syncThemePrefs()
        applyRequestedTab(intent)
        enableEdgeToEdge()
        checkPermissions()

        setContent {
            val themeMode by themeModeState
            val dynamicColor by dynamicColorState
            val requestedTab by requestedTabState

            GraphiumClockTheme(
                themeMode = themeMode,
                dynamicColor = dynamicColor,
            ) {
                val pagerState = rememberPagerState(
                    initialPage = requestedTab.coerceIn(0, 3),
                    pageCount = { ClockDestination.entries.size },
                )
                val scope = rememberCoroutineScope()
                var alarmSelecting by remember { mutableStateOf(false) }

                LaunchedEffect(requestedTab) {
                    val target = requestedTab.coerceIn(0, 3)
                    if (pagerState.currentPage != target) {
                        pagerState.scrollToPage(target)
                    }
                }

                ClockGradientBackground {
                    Box(modifier = Modifier.fillMaxSize()) {
                        HorizontalPager(
                            state = pagerState,
                            userScrollEnabled = !alarmSelecting,
                            beyondViewportPageCount = 1,
                            modifier = Modifier.fillMaxSize(),
                        ) { page ->
                            when (page) {
                                TAB_ALARM -> AlarmTab(
                                    onOpenSettings = { openSettings() },
                                    onSelectionModeChanged = { selecting ->
                                        alarmSelecting = selecting
                                    },
                                )

                                TAB_CLOCK -> ClockTab(
                                    onOpenSettings = { openSettings() },
                                )

                                TAB_TIMER -> TimerTab(
                                    onOpenSettings = { openSettings() },
                                )

                                TAB_STOPWATCH -> StopwatchTab(
                                    onOpenSettings = { openSettings() },
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = !alarmSelecting,
                            enter = fadeIn() + slideInVertically { it / 2 },
                            exit = fadeOut() + slideOutVertically { it / 2 },
                            modifier = Modifier.align(Alignment.BottomCenter),
                        ) {
                            val activeDest = ClockDestination.entries.getOrElse(pagerState.currentPage) {
                                ClockDestination.ALARM
                            }
                            FloatingPixelNavBar(
                                current = activeDest,
                                onSelect = { dest ->
                                    scope.launch {
                                        pagerState.animateScrollToPage(dest.index)
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        syncThemePrefs()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyRequestedTab(intent)
    }

    private fun syncThemePrefs() {
        themeModeState.value = SettingsManager.themeMode
        dynamicColorState.value = SettingsManager.dynamicColorEnabled
    }

    private fun applyRequestedTab(intent: Intent?) {
        val tab = intent?.getIntExtra(EXTRA_TAB, -1) ?: -1
        if (tab in 0..3) {
            requestedTabState.intValue = tab
        }
    }

    private fun openSettings() {
        startActivity(Intent(this, SettingsActivity::class.java))
    }

    private fun checkPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    companion object {
        const val EXTRA_TAB = "com.graphium.clock.extra.TAB"
        const val TAB_ALARM = 0
        const val TAB_CLOCK = 1
        const val TAB_TIMER = 2
        const val TAB_STOPWATCH = 3
    }
}
