package com.ceexplorer.browser.web

import android.annotation.SuppressLint
import android.content.Context
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.webkit.WebView
import androidx.core.view.NestedScrollingChildHelper
import androidx.core.view.ViewCompat
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * A WebView that tells its parent when the user drags a page down past its top, which is what pull-to-refresh
 * listens for. A plain WebView never reports it.
 *
 * The signal is Chromium's own overscroll: it arrives only when nothing on the page could scroll any further, so
 * scrolling a panel inside a page, or a map that handles its own touches, doesn't start a refresh.
 */
class PullableWebView(context: Context) : WebView(context) {
    private val nested = NestedScrollingChildHelper(this).apply { isNestedScrollingEnabled = true }
    private val slop = ViewConfiguration.get(context).scaledTouchSlop

    private var downX = 0
    private var downY = 0
    private var lastY = 0
    private var startedAtTop = false
    /** Null until the finger has moved far enough to tell. */
    private var draggingDown: Boolean? = null
    private var pageAtTop = false
    private var pulling = false
    /** The page has been told the gesture is over, so the rest of it mustn't reach the page. */
    private var taken = false
    /** The page has turned pull-to-refresh off for itself, usually because it has its own. */
    private var optedOut = false
    private var gesture = 0

    override fun onOverScrolled(scrollX: Int, scrollY: Int, clampedX: Boolean, clampedY: Boolean) {
        super.onOverScrolled(scrollX, scrollY, clampedX, clampedY)
        if (clampedY && scrollY <= 0) pageAtTop = true
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        // Screen coordinates: the view itself can move while the toolbar shows or hides.
        val x = event.rawX.roundToInt()
        val y = event.rawY.roundToInt()
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                endPull(release = false)
                taken = false
                pageAtTop = false
                draggingDown = null
                startedAtTop = scrollY <= 0
                optedOut = false
                if (startedAtTop) askPage(++gesture)
                downX = x
                downY = y
                lastY = y
            }
            MotionEvent.ACTION_MOVE -> {
                val finger = y - lastY
                lastY = y
                if (draggingDown == null && (abs(x - downX) > slop || abs(y - downY) > slop)) {
                    draggingDown = y - downY > abs(x - downX)
                }
                if (!taken && !optedOut && startedAtTop && draggingDown == true && pageAtTop && finger > 0 && scrollY <= 0 &&
                    event.pointerCount == 1 && nested.startNestedScroll(ViewCompat.SCROLL_AXIS_VERTICAL, ViewCompat.TYPE_TOUCH)
                ) {
                    pulling = true
                    taken = true
                    val cancel = MotionEvent.obtain(event).apply { action = MotionEvent.ACTION_CANCEL }
                    super.onTouchEvent(cancel)
                    cancel.recycle()
                }
                if (pulling) report(finger)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                draggingDown = false
                endPull(release = false)
            }
            MotionEvent.ACTION_UP -> endPull(release = true)
            MotionEvent.ACTION_CANCEL -> endPull(release = false)
        }
        return if (taken) true else super.onTouchEvent(event)
    }

    /** The answer comes back during the drag; a pull already under way is wound back. */
    private fun askPage(asked: Int) {
        evaluateJavascript("getComputedStyle(document.documentElement).overscrollBehaviorY") { answer ->
            if (asked == gesture && (answer == "\"none\"" || answer == "\"contain\"")) {
                optedOut = true
                endPull(release = false)
            }
        }
    }

    /** Nested scrolling counts upwards as positive, the opposite of the finger. */
    private fun report(finger: Int) {
        val consumed = IntArray(2)
        if (finger > 0) {
            nested.dispatchNestedScroll(0, 0, 0, -finger, null, ViewCompat.TYPE_TOUCH, consumed)
        } else if (finger < 0) {
            nested.dispatchNestedPreScroll(0, -finger, consumed, null, ViewCompat.TYPE_TOUCH)
        }
    }

    /** [release] lets a long enough pull refresh; otherwise the indicator is wound back first. */
    private fun endPull(release: Boolean) {
        if (!pulling) return
        pulling = false
        if (!release) report(-100_000)
        nested.dispatchNestedPreFling(0f, 0f)
        nested.stopNestedScroll(ViewCompat.TYPE_TOUCH)
    }
}
