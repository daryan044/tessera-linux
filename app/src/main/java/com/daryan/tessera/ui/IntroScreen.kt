// Copyright (C) 2026 Daryan Kamaran Karim
// SPDX-License-Identifier: GPL-3.0-or-later

package com.daryan.tessera.ui

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.daryan.tessera.R
import kotlinx.coroutines.launch

/** One page of the intro. */
private data class Slide(
    val icon: ImageVector,
    @StringRes val title: Int,
    @StringRes val body: Int,
    val points: List<Int> = emptyList(),
)

private val SLIDES = listOf(
    Slide(
        LauncherIcons.Apps,
        R.string.intro_s1_title,
        R.string.intro_s1_body,
    ),
    Slide(
        LauncherIcons.Terminal,
        R.string.intro_s2_title,
        R.string.intro_s2_body,
        listOf(R.string.intro_s2_p1, R.string.intro_s2_p2),
    ),
    Slide(
        LauncherIcons.Store,
        R.string.intro_s3_title,
        R.string.intro_s3_body,
        listOf(R.string.intro_s3_p1, R.string.intro_s3_p2),
    ),
    Slide(
        LauncherIcons.Keyboard,
        R.string.intro_s4_title,
        R.string.intro_s4_body,
        listOf(R.string.intro_s4_p1, R.string.intro_s4_p2, R.string.intro_s4_p3, R.string.intro_s4_p4),
    ),
    Slide(
        LauncherIcons.Palette,
        R.string.intro_s5_title,
        R.string.intro_s5_body,
        listOf(R.string.intro_s5_p1, R.string.intro_s5_p2, R.string.intro_s5_p3),
    ),
    Slide(
        LauncherIcons.Monitor,
        R.string.intro_s6_title,
        R.string.intro_s6_body,
        listOf(R.string.intro_s6_p1, R.string.intro_s6_p2),
    ),
    Slide(
        Icons.Rounded.Lock,
        R.string.intro_s7_title,
        R.string.intro_s7_body,
        listOf(R.string.intro_s7_p1),
    ),
    Slide(
        LauncherIcons.Folder,
        R.string.intro_s8_title,
        R.string.intro_s8_body,
        listOf(R.string.intro_s8_p1, R.string.intro_s8_p2, R.string.intro_s8_p3),
    ),
    Slide(
        LauncherIcons.Spark,
        R.string.intro_s9_title,
        R.string.intro_s9_body,
        listOf(R.string.intro_s9_p1, R.string.intro_s9_p2, R.string.intro_s9_p3, R.string.intro_s9_p4),
    ),
)

/**
 * The first-run introduction: what Tessera is, what it can do, and where to turn when an app
 * misbehaves. Shown once, and openable again from Setup.
 */
@Composable
fun IntroScreen(onDone: () -> Unit) {
    val pager = rememberPagerState { SLIDES.size }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == SLIDES.lastIndex

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            HorizontalPager(pager, Modifier.weight(1f)) { page ->
                SlidePage(SLIDES[page])
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Keeps the dots centred once Skip is gone on the last page.
                if (last) Spacer(Modifier.width(1.dp)) else TextButton(onClick = onDone) { Text(stringResource(R.string.intro_skip)) }
                Spacer(Modifier.weight(1f))
                Dots(pager.currentPage, SLIDES.size)
                Spacer(Modifier.weight(1f))
                Button(onClick = {
                    if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                }) { Text(stringResource(if (last) R.string.intro_get_started else R.string.intro_next)) }
            }
        }
    }
}

@Composable
private fun SlidePage(slide: Slide) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 24.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(96.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
        ) {
            Icon(slide.icon, null, Modifier.size(44.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Spacer(Modifier.height(28.dp))
        Text(
            stringResource(slide.title),
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(slide.body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (slide.points.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                slide.points.forEach { point ->
                    Row(Modifier.fillMaxWidth()) {
                        Text(
                            "•",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            stringResource(point),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/** Which page of how many, as the usual row of dots. */
@Composable
private fun Dots(current: Int, count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(count) { i ->
            val here = i == current
            val width by animateDpAsState(if (here) 20.dp else 6.dp, label = "dot")
            val color by animateColorAsState(
                if (here) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                label = "dotColor",
            )
            Box(Modifier.height(6.dp).width(width).background(color, CircleShape))
        }
    }
}
