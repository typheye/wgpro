package com.typheye.remote.ui.session

import android.app.Activity
import android.app.AppOpsManager
import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.Build
import android.os.Process
import android.util.Rational
import androidx.annotation.RequiresApi

/** 系统画中画能力与参数；不持有会话或另建渲染窗口。 */
object SessionPictureInPicture {
    fun available(activity: Activity): Boolean {
        if (Build.VERSION.SDK_INT < 26 ||
            !activity.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return false
        val ops = activity.getSystemService(AppOpsManager::class.java) ?: return false
        return runCatching {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(AppOpsManager.OPSTR_PICTURE_IN_PICTURE, Process.myUid(),
                activity.packageName) == AppOpsManager.MODE_ALLOWED
        }.getOrDefault(false)
    }

    /** Android 普通画中画要求宽高比在约 1:2.39 与 2.39:1 内，超宽桌面保留黑边。 */
    fun aspectRatio(width: Int, height: Int): Rational {
        val ratio = if (width > 0 && height > 0) width.toDouble() / height else 16.0 / 9.0
        return Rational((ratio.coerceIn(1.0 / 2.38, 2.38) * 10_000).toInt(), 10_000)
    }

    @RequiresApi(26)
    fun parameters(activity: Activity, width: Int, height: Int, autoEnter: Boolean,
                   includeSourceRect: Boolean = true): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder().setAspectRatio(aspectRatio(width, height))
        val bounds = Rect()
        if (includeSourceRect && activity.window.decorView.getGlobalVisibleRect(bounds)) {
            // 转场从实际桌面区域缩小，避免把竖屏上下的大块黑边一起压进小窗。
            if (width > 0 && height > 0) {
                val scale = minOf(bounds.width().toFloat() / width, bounds.height().toFloat() / height)
                val horizontal = (bounds.width() - (width * scale).toInt()) / 2
                val vertical = (bounds.height() - (height * scale).toInt()) / 2
                bounds.inset(horizontal, vertical)
            }
            builder.setSourceRectHint(bounds)
        }
        if (Build.VERSION.SDK_INT >= 31) {
            builder.setAutoEnterEnabled(autoEnter)
            builder.setSeamlessResizeEnabled(false)
        }
        return builder.build()
    }
}
