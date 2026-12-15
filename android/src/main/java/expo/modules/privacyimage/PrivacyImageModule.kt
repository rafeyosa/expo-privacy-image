package expo.modules.privacyimage

import android.app.Activity
import android.app.Application
import android.content.ComponentCallbacks2
import android.content.res.Configuration
import android.os.Bundle
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import expo.modules.kotlin.exception.Exceptions
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition

class PrivacyImageModule : Module() {

  private val safeCurrentActivity
    get() = appContext.currentActivity
  private val currentActivity
    get() = safeCurrentActivity ?: throw Exceptions.MissingActivity()

  private var overlayView: ImageView? = null
  private var overlayContainer: FrameLayout? = null
  private var lifecycleCallbacks: Application.ActivityLifecycleCallbacks? = null
  private var componentCallbacks: ComponentCallbacks2? = null
  private var isAppInBackground = false

  private fun setupOverlay() {
    currentActivity.runOnUiThread {
      if (overlayView != null) return@runOnUiThread

      val drawableId = currentActivity.resources.getIdentifier(
        "privacy_image",
        "drawable",
        currentActivity.packageName
      )

      val overlay = ImageView(currentActivity).apply {
        setImageResource(drawableId)
        scaleType = ImageView.ScaleType.CENTER_CROP
        layoutParams = ViewGroup.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT,
          ViewGroup.LayoutParams.MATCH_PARENT
        )
        alpha = 0f
      }
      overlayView = overlay

      val container = FrameLayout(currentActivity).apply {
        layoutParams = ViewGroup.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT,
          ViewGroup.LayoutParams.MATCH_PARENT
        )
        addView(overlay)
      }
      overlayContainer = container

      val rootView = currentActivity.window.decorView as ViewGroup
      rootView.addView(container)

      componentCallbacks = object : ComponentCallbacks2 {
        override fun onTrimMemory(level: Int) {
          if (level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            showOverlay()
          }
        }

        override fun onConfigurationChanged(newConfig: Configuration) {}

        override fun onLowMemory() {}
      }
      currentActivity.application.registerComponentCallbacks(componentCallbacks)

      lifecycleCallbacks = object : Application.ActivityLifecycleCallbacks {
        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
        override fun onActivityStarted(activity: Activity) {}
        override fun onActivityResumed(activity: Activity) {
          if (activity == currentActivity) {
            hideOverlay()
          }
        }
        override fun onActivityPaused(activity: Activity) {
          if (activity == currentActivity) {
            showOverlay()
          }
        }
        override fun onActivityStopped(activity: Activity) {}
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
        override fun onActivityDestroyed(activity: Activity) {}
      }
      currentActivity.application.registerActivityLifecycleCallbacks(lifecycleCallbacks)
    }
  }

  private fun showOverlay() {
    currentActivity.runOnUiThread {
      if (!isAppInBackground) {
        isAppInBackground = true
        overlayView?.alpha = 1f
      }
    }
  }

  private fun hideOverlay() {
    currentActivity.runOnUiThread {
      if (isAppInBackground) {
        isAppInBackground = false
        overlayView?.alpha = 0f
      }
    }
  }

  private fun teardownOverlay() {
    currentActivity.runOnUiThread {
      componentCallbacks?.let {
        currentActivity.application.unregisterComponentCallbacks(it)
        componentCallbacks = null
      }
      lifecycleCallbacks?.let {
        currentActivity.application.unregisterActivityLifecycleCallbacks(it)
        lifecycleCallbacks = null
      }
      val rootView = currentActivity.window?.decorView as? ViewGroup ?: return@runOnUiThread
      overlayContainer?.let {
        rootView.removeView(it)
        overlayContainer = null
      }
      overlayView = null
      isAppInBackground = false
    }
  }

  override fun definition() = ModuleDefinition {
    Name("PrivacyImage")

    Function("usePrivacyImage") {
      setupOverlay()
    }

    OnDestroy {
      teardownOverlay()
    }
  }
}
