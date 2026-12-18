package com.speclab.app.kt

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator
import com.speclab.app.UiKit

/**
 * SpecLab 2.1 MotionKit — 60/120fps physics-based animation choreography across the entire app.
 * Honors the user's "smooth_animations" preference (on by default).
 */
object MotionKitKt {

    private val EASE_OUT_EXPO by lazy {
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            PathInterpolator(0.16f, 1f, 0.3f, 1f)
        } else {
            DecelerateInterpolator(2.2f)
        }
    }

    private val SPRING_OVERSHOOT = OvershootInterpolator(1.9f)

    @JvmStatic
    fun isEnabled(ctx: Context): Boolean =
        UiKit.prefs(ctx).getBoolean("smooth_animations", true)

    /**
     * Staggered card entrance choreography when switching tabs, sub-tabs, or opening a tool.
     */
    @JvmStatic
    fun animateCardCascade(container: ViewGroup?) {
        if (container == null) return
        val ctx = container.context ?: return
        if (!isEnabled(ctx)) return

        val count = container.childCount
        val maxAnimated = minOf(count, 8)
        val slidePx = UiKit.dp(ctx, 18).toFloat()

        for (i in 0 until maxAnimated) {
            val child = container.getChildAt(i) ?: continue
            child.animate().cancel()
            child.alpha = 0f
            child.translationY = slidePx
            child.scaleX = 0.975f
            child.scaleY = 0.975f
            child.animate()
                .alpha(1f)
                .translationY(0f)
                .scaleX(1f)
                .scaleY(1f)
                .setStartDelay((i * 34L).coerceAtMost(220L))
                .setDuration(320L)
                .setInterpolator(EASE_OUT_EXPO)
                .withLayer()
                .start()
        }
    }

    /**
     * Directional shared-axis slide + cascade for bottom nav & sub-tab transitions.
     */
    @JvmStatic
    fun animateTabChoreography(container: ViewGroup?, direction: Int) {
        if (container == null) return
        val ctx = container.context ?: return
        if (!isEnabled(ctx)) return

        val dx = if (direction == 0) 0f else (if (direction > 0) 1f else -1f) * UiKit.dp(ctx, 22)
        container.animate().cancel()
        container.alpha = 0.25f
        container.translationX = dx
        container.animate()
            .alpha(1f)
            .translationX(0f)
            .setDuration(260L)
            .setInterpolator(EASE_OUT_EXPO)
            .withLayer()
            .start()

        animateCardCascade(container)
    }

    /**
     * Tactile spring press-down and overshoot bounce-back for interactive cards, tiles, and chips.
     */
    @JvmStatic
    fun attachSpringPress(view: View, pressedScale: Float = 0.955f) {
        view.setOnTouchListener { v, ev ->
            if (!isEnabled(v.context)) return@setOnTouchListener false
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate().cancel()
                    v.animate()
                        .scaleX(pressedScale)
                        .scaleY(pressedScale)
                        .setDuration(75L)
                        .setInterpolator(DecelerateInterpolator(1.6f))
                        .withLayer()
                        .start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().cancel()
                    v.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(220L)
                        .setInterpolator(SPRING_OVERSHOOT)
                        .withLayer()
                        .start()
                }
            }
            false
        }
    }

    /**
     * Subtle continuous breathing pulse on the top-bar LIVE telemetry badge.
     */
    @JvmStatic
    fun startLivePulse(view: View?) {
        if (view == null) return
        val existing = view.getTag(0x534C5055) as? ObjectAnimator
        existing?.cancel()
        if (!isEnabled(view.context)) {
            view.alpha = 1f
            view.scaleX = 1f
            view.scaleY = 1f
            return
        }
        val anim = ObjectAnimator.ofFloat(view, View.ALPHA, 1f, 0.78f, 1f).apply {
            duration = 2200L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.RESTART
            interpolator = DecelerateInterpolator(1.2f)
        }
        view.setTag(0x534C5055, anim)
        anim.start()
    }

    /**
     * Crisp spring pop when selecting a pill, tab, or toggle.
     */
    @JvmStatic
    fun popView(view: View?) {
        if (view == null || !isEnabled(view.context)) return
        view.animate().cancel()
        view.scaleX = 0.88f
        view.scaleY = 0.88f
        view.animate()
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(260L)
            .setInterpolator(SPRING_OVERSHOOT)
            .withLayer()
            .start()
    }

    /**
     * Smooth reveal animation for dialogs/banners/drawers.
     */
    @JvmStatic
    fun revealBanner(view: View?) {
        if (view == null) return
        view.visibility = View.VISIBLE
        if (!isEnabled(view.context)) return
        view.alpha = 0f
        view.translationY = -UiKit.dp(view.context, 12).toFloat()
        view.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(280L)
            .setInterpolator(EASE_OUT_EXPO)
            .setListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    view.alpha = 1f
                    view.translationY = 0f
                }
            })
            .start()
    }
}
