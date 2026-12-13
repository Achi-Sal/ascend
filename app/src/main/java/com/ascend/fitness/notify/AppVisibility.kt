package com.ascend.fitness.notify

import android.app.Activity
import android.app.Application
import android.os.Bundle
import java.util.concurrent.atomic.AtomicInteger

/** Tracks whether any activity is started, so reminders and guild news don't pop up over the open app. */
class AppVisibility : Application.ActivityLifecycleCallbacks {
    private val started = AtomicInteger(0)
    val foreground: Boolean get() = started.get() > 0

    override fun onActivityStarted(activity: Activity) { started.incrementAndGet() }
    override fun onActivityStopped(activity: Activity) { started.updateAndGet { maxOf(0, it - 1) } }
    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityResumed(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit
}
