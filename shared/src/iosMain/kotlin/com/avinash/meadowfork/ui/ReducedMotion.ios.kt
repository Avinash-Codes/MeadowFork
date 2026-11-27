package com.avinash.meadowfork.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled

@Composable
actual fun prefersReducedMotion(): Boolean {
    var reducedMotion by remember { mutableStateOf(UIAccessibilityIsReduceMotionEnabled()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { reducedMotion = UIAccessibilityIsReduceMotionEnabled() }
    return reducedMotion
}
