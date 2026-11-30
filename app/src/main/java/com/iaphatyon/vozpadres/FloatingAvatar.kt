package com.iaphatyon.vozpadres

import android.app.Activity
import android.content.Intent
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView

class FloatingAvatar(private val activity: Activity) {

    private var container: FrameLayout? = null
    private var avatar: ImageView? = null
    private var avatarHeight = 0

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

    private fun ensureViews(): ImageView? {
        avatar?.let { return it }
        val wm = activity.getSystemService(Activity.WINDOW_SERVICE) as? WindowManager ?: return null
        val density = activity.resources.displayMetrics.density
        val screenH = activity.resources.displayMetrics.heightPixels
        val w = (150 * density).toInt()
        val h = (260 * density).toInt()
        avatarHeight = h

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else
            @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        val params = WindowManager.LayoutParams(
            w, screenH, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = (8 * density).toInt()
        }

        val frame = FrameLayout(activity)
        val iv = ImageView(activity).apply {
            layoutParams = FrameLayout.LayoutParams(w, h)
            scaleType = ImageView.ScaleType.FIT_CENTER
            translationY = -h.toFloat()
        }
        frame.addView(iv)
        return try {
            wm.addView(frame, params)
            container = frame
            avatar = iv
            iv
        } catch (e: Exception) {
            null
        }
    }

    fun peek(res: Int) {
        val iv = ensureViews() ?: return
        iv.setImageResource(res)
        iv.animate().translationY(-avatarHeight * 0.6f)
            .setDuration(450)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    fun descend(res: Int) {
        val iv = ensureViews() ?: return
        iv.setImageResource(res)
        val density = activity.resources.displayMetrics.density
        val target = activity.resources.displayMetrics.heightPixels -
            avatarHeight - (18 * density)
        iv.animate()
            .translationY(target)
            .setDuration(750)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                iv.pivotX = iv.width / 2f
                iv.pivotY = iv.height.toFloat()
                iv.animate().scaleY(0.9f).setDuration(90).withEndAction {
                    iv.animate().scaleY(1.04f).setDuration(110).withEndAction {
                        iv.animate().scaleY(1f).setDuration(90).start()
                    }.start()
                }.start()
            }.start()
    }

    fun update(res: Int) {
        avatar?.setImageResource(res)
    }

    fun hide() {
        val frame = container ?: return
        val iv = avatar ?: return
        iv.animate().alpha(0f).setDuration(200).withEndAction {
            val wm = activity.getSystemService(Activity.WINDOW_SERVICE) as? WindowManager
            runCatching { wm?.removeView(frame) }
            container = null
            avatar = null
        }.start()
    }
}
