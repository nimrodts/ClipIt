package com.nimroddayan.clipit.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nimroddayan.clipit.ui.motion.Motion
import com.nimroddayan.clipit.ui.theme.extendedColors

/**
 * The frame of every screen behind a tab: a title with a way back, over one scrolling column of groups.
 *
 * @param ready false while the content is still loading. Content that was ready when the screen opened
 *   slides in with it; content that comes later fades in, so it never pops into place.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubScreen(
        title: String,
        onBack: () -> Unit,
        actions: @Composable RowScope.() -> Unit = {},
        snackbar: SnackbarHostState = remember { SnackbarHostState() },
        ready: Boolean = true,
        content: LazyListScope.() -> Unit,
) {
    val readyAtOpen = remember { ready }
    val contentAlpha by
            animateFloatAsState(if (ready) 1f else 0f, if (readyAtOpen) snap() else Motion.quick(), label = "subScreenContent")
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState())
    Scaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbar) { AppSnackbar(it) } },
            topBar = {
                TopAppBar(
                        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        navigationIcon = {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        },
                        actions = actions,
                        colors =
                                TopAppBarDefaults.topAppBarColors(
                                        containerColor = MaterialTheme.colorScheme.background,
                                        scrolledContainerColor = MaterialTheme.extendedColors.bar,
                                ),
                        scrollBehavior = scrollBehavior
                )
            }
    ) { padding ->
        LazyColumn(
                modifier = Modifier.fillMaxSize().imePadding().graphicsLayer { alpha = contentAlpha },
                contentPadding =
                        PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = padding.calculateTopPadding() + 8.dp,
                                bottom = padding.calculateBottomPadding() + 24.dp
                        ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content
        )
    }
}

@Composable
fun AppSnackbar(data: SnackbarData) {
    Snackbar(
            snackbarData = data,
            shape = RoundedCornerShape(14.dp),
            containerColor = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            actionColor = MaterialTheme.colorScheme.inversePrimary,
    )
}
