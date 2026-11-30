package com.iaphatyon.vozpadres

import android.app.Activity
import android.content.Intent
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.ImageView

class FloatingAvatar(private val activity: Activity) {

    private var view: ImageView? = null

    fun hasPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(activity)

    fun requestPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${activity.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { activity.startActivity(intent) }
        }
    }

    fun show(drawableRes: Int) {
        if (!hasPermission()) return
        val wm = activity.getSystemService(Activity.WINDOW_SERVICE) as? WindowManager ?: return
        val existing = view
        if (existing != null) {
            existing.setImageResource(drawableRes)
            return
        }
        val density = activity.resources.displayMetrics.density
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else
            @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        val params = WindowManager.LayoutParams(
            (110 * density).toInt(),
            (140 * density).toInt(),
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = (12 * density).toInt()
            y = (24 * density).toInt()
        }
        val imageView = ImageView(activity)
        imageView.setImageResource(drawableRes)
        runCatching {
            wm.addView(imageView, params)
            view = imageView
        }
    }

    fun hide() {
        val existing = view ?: return
        val wm = activity.getSystemService(Activity.WINDOW_SERVICE) as? WindowManager ?: return
        runCatching { wm.removeView(existing) }
        view = null
    }
}
