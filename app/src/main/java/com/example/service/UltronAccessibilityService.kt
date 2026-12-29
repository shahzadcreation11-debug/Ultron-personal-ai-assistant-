package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentLinkedQueue

sealed class AutomationAction(val label: String, val delayMs: Long) {
    data object TapFirstVideo : AutomationAction("Tap latest/top video", 2600L)
    data object SkipAd : AutomationAction("Skip ad if shown", 1800L)
    data object TapSubscribe : AutomationAction("Tap Subscribe button", 2200L)
    data object TapLike : AutomationAction("Tap Like button", 1500L)
    data object PlayPause : AutomationAction("Play / Pause media", 900L)
    data object TapSend : AutomationAction("Tap Send button", 2200L)
    data object TapAnswerCall : AutomationAction("Tap Answer call button", 400L)
    data object TapEndCall : AutomationAction("Tap End / Decline call button", 400L)
    data object ScrollDown : AutomationAction("Scroll down", 800L)
    data object ScrollUp : AutomationAction("Scroll up", 800L)
    data object SwipeLeft : AutomationAction("Swipe left", 800L)
    data object SwipeRight : AutomationAction("Swipe right", 800L)
    data object PressBack : AutomationAction("Go back", 500L)
    data object PressHome : AutomationAction("Go home", 500L)
    data object OpenNotifications : AutomationAction("Open notifications", 500L)
    data object OpenRecents : AutomationAction("Open recent apps", 500L)
    data object TakeScreenshot : AutomationAction("Take screenshot", 500L)
    data class TapByText(val targetText: String, val delay: Long = 1000L) :
        AutomationAction("Tap \"$targetText\"", delay)
    data class TypeText(val text: String, val delay: Long = 900L) :
        AutomationAction("Type \"$text\"", delay)
}

/**
 * Real Android AccessibilityService enabling universal hands-free multi-step automation
 * across YouTube, WhatsApp, Gmail, Phone calls, and any other installed app once enabled
 * by the user in Android Accessibility Settings.
 */
class UltronAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var runningQueue = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        _isConnected.value = true
        instance = this
        Log.d(TAG, "UltronAccessibilityService connected")
        drainQueue()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (pendingActions.isNotEmpty() && !runningQueue) {
            drainQueue()
        }
    }

    override fun onInterrupt() {
        Log.d(TAG, "UltronAccessibilityService interrupted")
    }

    override fun onDestroy() {
        _isConnected.value = false
        if (instance === this) instance = null
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun drainQueue() {
        val next = pendingActions.poll() ?: run {
            runningQueue = false
            return
        }
        runningQueue = true
        _lastActionStatus.value = "Running: ${next.action.label}..."
        handler.postDelayed({
            val ok = executeAction(next.action)
            if (!ok && next.retriesLeft > 0) {
                // Retry once after app screen finishes rendering
                _lastActionStatus.value = "Retrying: ${next.action.label}..."
                handler.postDelayed({
                    val retryOk = executeAction(next.action)
                    _lastActionStatus.value = if (retryOk) "Done: ${next.action.label}" else "Target not found: ${next.action.label}"
                    runningQueue = false
                    if (pendingActions.isNotEmpty()) drainQueue()
                }, 1100L)
            } else {
                _lastActionStatus.value = if (ok) "Done: ${next.action.label}" else "Target not found: ${next.action.label}"
                runningQueue = false
                if (pendingActions.isNotEmpty()) drainQueue()
            }
        }, next.action.delayMs)
    }

    private fun executeAction(action: AutomationAction): Boolean {
        return when (action) {
            AutomationAction.PressBack -> performGlobalAction(GLOBAL_ACTION_BACK)
            AutomationAction.PressHome -> performGlobalAction(GLOBAL_ACTION_HOME)
            AutomationAction.OpenNotifications -> performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
            AutomationAction.OpenRecents -> performGlobalAction(GLOBAL_ACTION_RECENTS)
            AutomationAction.TakeScreenshot -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
                } else false
            }
            AutomationAction.ScrollDown -> performSwipe(0.5f, 0.74f, 0.5f, 0.26f)
            AutomationAction.ScrollUp -> performSwipe(0.5f, 0.28f, 0.5f, 0.74f)
            AutomationAction.SwipeLeft -> performSwipe(0.84f, 0.5f, 0.16f, 0.5f)
            AutomationAction.SwipeRight -> performSwipe(0.16f, 0.5f, 0.84f, 0.5f)
            AutomationAction.SkipAd -> clickByKeywords(listOf("skip ad", "skip", "विज्ञापन छोड़ें"))
            AutomationAction.TapSubscribe -> clickByKeywords(listOf("subscribe", "सदस्यता लें"))
            AutomationAction.TapLike -> clickByKeywords(listOf("like this video", "like", "पसंद करें"))
            AutomationAction.PlayPause -> clickByKeywords(listOf("pause video", "play video", "pause", "play"))
            AutomationAction.TapSend -> clickSendButton()
            AutomationAction.TapAnswerCall -> clickByKeywords(
                listOf("answer", "accept", "pick up", "accept call", "उत्तर दें", "कॉल उठाएं")
            )
            AutomationAction.TapEndCall -> clickByKeywords(
                listOf("end call", "hang up", "decline", "reject", "cut", "डिस्क्लाइन", "कॉल काटें", "अस्वीकार")
            )
            AutomationAction.TapFirstVideo -> tapFirstYouTubeVideo()
            is AutomationAction.TapByText -> clickByKeywords(listOf(action.targetText.lowercase()))
            is AutomationAction.TypeText -> typeIntoFocusedOrFirstInput(action.text)
        }
    }

    private fun clickSendButton(): Boolean {
        val root = rootInActiveWindow ?: return false
        val byDesc = collectNodes(root) { node ->
            val label = nodeLabel(node)
            val viewId = node.viewIdResourceName.orEmpty().lowercase()
            label == "send" || label.startsWith("send ") || label.contains("भेजें") ||
                viewId.endsWith(":id/send") || viewId.endsWith(":id/send_button") ||
                viewId.contains("compose_send")
        }
        val best = byDesc.firstOrNull { it.isVisibleToUser && it.className != "android.widget.EditText" }
        return if (best != null) clickSelfOrParent(best) else false
    }

    private fun typeIntoFocusedOrFirstInput(text: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: collectNodes(root) { node ->
                node.isEditable || node.className?.toString() == "android.widget.EditText"
            }.firstOrNull { it.isVisibleToUser }
            ?: return false

        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun clickByKeywords(keywords: List<String>): Boolean {
        val root = rootInActiveWindow ?: return false
        val matches = collectNodes(root) { node ->
            val label = nodeLabel(node)
            keywords.any { kw -> kw.isNotBlank() && label.contains(kw) }
        }

        val target = matches.firstOrNull { node ->
            val label = nodeLabel(node)
            if (keywords.any { it == "subscribe" }) {
                !label.contains("subscribed") && !label.contains("unsubscribe")
            } else {
                node.isVisibleToUser
            }
        } ?: matches.firstOrNull() ?: return false

        return clickSelfOrParent(target)
    }

    private fun tapFirstYouTubeVideo(): Boolean {
        val root = rootInActiveWindow ?: return false
        val candidates = collectNodes(root) { node ->
            val desc = node.contentDescription?.toString().orEmpty().lowercase()
            val cls = node.className?.toString().orEmpty()
            (desc.contains("minutes") || desc.contains("seconds") || desc.contains("views") || desc.contains("ago")) &&
                node.isVisibleToUser && cls != "android.widget.EditText"
        }
        val best = candidates.firstOrNull()
        if (best != null && clickSelfOrParent(best)) return true

        val dm = resources.displayMetrics
        return tapAt(dm.widthPixels * 0.5f, dm.heightPixels * 0.36f)
    }

    private fun nodeLabel(node: AccessibilityNodeInfo): String = buildString {
        append(node.text?.toString().orEmpty())
        append(' ')
        append(node.contentDescription?.toString().orEmpty())
    }.lowercase().trim()

    private fun collectNodes(
        node: AccessibilityNodeInfo?,
        predicate: (AccessibilityNodeInfo) -> Boolean,
    ): List<AccessibilityNodeInfo> {
        if (node == null) return emptyList()
        val result = mutableListOf<AccessibilityNodeInfo>()
        if (predicate(node)) result.add(node)
        for (i in 0 until node.childCount) {
            result.addAll(collectNodes(node.getChild(i), predicate))
        }
        return result
    }

    private fun clickSelfOrParent(node: AccessibilityNodeInfo): Boolean {
        var cur: AccessibilityNodeInfo? = node
        var depth = 0
        while (cur != null && depth < 6) {
            if (cur.isClickable) {
                return cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            cur = cur.parent
            depth++
        }
        return false
    }

    private fun tapAt(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 80))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    private fun performSwipe(startXFrac: Float, startYFrac: Float, endXFrac: Float, endYFrac: Float): Boolean {
        val dm = resources.displayMetrics
        val path = Path().apply {
            moveTo(dm.widthPixels * startXFrac, dm.heightPixels * startYFrac)
            lineTo(dm.widthPixels * endXFrac, dm.heightPixels * endYFrac)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 320))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    private data class QueuedAction(val action: AutomationAction, val retriesLeft: Int = 1)

    companion object {
        private const val TAG = "UltronA11y"
        private val pendingActions = ConcurrentLinkedQueue<QueuedAction>()

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _lastActionStatus = MutableStateFlow("")
        val lastActionStatus: StateFlow<String> = _lastActionStatus.asStateFlow()

        @Volatile
        private var instance: UltronAccessibilityService? = null

        fun enqueueActions(actions: List<AutomationAction>) {
            actions.forEach { pendingActions.add(QueuedAction(it)) }
            instance?.drainQueue()
        }

        fun clearQueue() {
            pendingActions.clear()
            _lastActionStatus.value = ""
        }
    }
}
