package me.wood.mojav.mobileglues.ui.material
import git.artdeell.mojo.R

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.wood.mojav.mobileglues.ui.AppController
import me.wood.mojav.mobileglues.ui.AppTab

@Composable
fun MaterialApp(controller: AppController) {
    MgMaterialTheme {
        val tab by controller.tab.collectAsStateWithLifecycle()
        val snackbarHostState = remember { SnackbarHostState() }

        LaunchedEffect(controller) {
            controller.snackbar.collect { snackbarHostState.showSnackbar(it.toString()) }
        }

        // 换了 GLES 驱动，手上那份排序是在旧驱动上量的。用 snackbar 而不是对话框：
        // 这只是句提醒，用户正忙着调设置，不该被拦下来。
        val outdatedMessage = stringResource(R.string.md_bench_outdated)
        val outdatedAction = stringResource(R.string.md_bench_outdated_action)
        LaunchedEffect(controller) {
            controller.benchOutdated.collect {
                val result = snackbarHostState.showSnackbar(
                    message = outdatedMessage,
                    actionLabel = outdatedAction,
                    duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) {
                    controller.runMultidrawBench(AppController.BenchTarget.AllEntries)
                }
            }
        }

        BackHandler(enabled = tab == AppTab.Settings) {
            controller.navigateTab(AppTab.Home)
        }

        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
            ) { innerPadding ->
                val pageState = rememberSaveableStateHolder()
                AnimatedContent(
                    targetState = tab,
                    transitionSpec = { pageTransition(initialState, targetState) },
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    label = "page",
                ) { destination ->
                    pageState.SaveableStateProvider(destination) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            when (destination) {
                                AppTab.Home -> MaterialHomePage(controller)
                                AppTab.Settings -> MaterialSettingsPage(controller)
                            }
                        }
                    }
                }
            }
        }

        MaterialDialogHost(controller)
        // 跑分可以从主页的提示、设置页的按钮、切驱动后的 snackbar 三处发起，
        // 对话框因此挂在这一层，而不是某一页里。
        MultidrawBenchDialogs(controller)
    }
}

private fun pageTransition(from: AppTab, to: AppTab): ContentTransform {
    val fadeInSpec = tween<Float>(durationMillis = 260, easing = FastOutSlowInEasing)
    val fadeOutSpec = tween<Float>(durationMillis = 180, easing = FastOutSlowInEasing)
    val slide = tween<IntOffset>(durationMillis = 320, easing = FastOutSlowInEasing)

    val (enterFraction, exitFraction) = if (to.ordinal > from.ordinal) 6 to -6 else -6 to 6

    return ContentTransform(
        targetContentEnter = slideInHorizontally(slide) { it / enterFraction } + fadeIn(fadeInSpec),
        initialContentExit = slideOutHorizontally(slide) { it / exitFraction } + fadeOut(fadeOutSpec),
        // 两页高度不同时不要裁剪，否则退场那一页会被切掉一块。
        sizeTransform = SizeTransform(clip = false),
    )
}
