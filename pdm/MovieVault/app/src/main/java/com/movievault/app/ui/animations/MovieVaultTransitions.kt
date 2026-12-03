package com.movievault.app.ui.animations

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween

/** Reusable, restrained transitions that fit MovieVault's cinematic screen changes. */
fun movieVaultEnterTransition(): EnterTransition =
    fadeIn(animationSpec = tween(260)) +
        slideInVertically(initialOffsetY = { it / 18 }, animationSpec = tween(260))

fun movieVaultExitTransition(): ExitTransition =
    fadeOut(animationSpec = tween(180)) +
        slideOutVertically(targetOffsetY = { it / 24 }, animationSpec = tween(180))
