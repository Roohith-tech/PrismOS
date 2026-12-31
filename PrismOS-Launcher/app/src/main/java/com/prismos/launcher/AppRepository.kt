package com.prismos.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.provider.MediaStore
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

data class AppEntry(val label: String, val pkg: String, val cls: String) {
    val key get() = "$pkg/$cls"
}

data class AppList(val all: List<AppEntry> = emptyList(), val dock: List<AppEntry> = emptyList())

class AppRepository(private val context: Context) {
    private val pm = context.packageManager
    private val gate = Semaphore(2) // gentle on eMMC
    private val cache = object : LruCache<String, Bitmap>(15 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }

    private fun launcherIntent() = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

    suspend fun load(): AppList = withContext(Dispatchers.IO) {
        val all = pm.queryIntentActivities(launcherIntent(), 0)
            .filter { it.activityInfo.packageName != context.packageName }
            .map { AppEntry(it.loadLabel(pm).toString(), it.activityInfo.packageName, it.activityInfo.name) }
            .sortedBy { it.label.lowercase() }
        val preferred = listOf(
            Intent(Intent.ACTION_DIAL),
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")),
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        ).mapNotNull { i ->
            val p = pm.resolveActivity(i, 0)?.activityInfo?.packageName
            all.firstOrNull { it.pkg == p }
        }
        AppList(all, (preferred + all).distinct().take(4))
    }

    fun cached(app: AppEntry): Bitmap? = cache.get(app.key)

    suspend fun icon(app: AppEntry): Bitmap? = cached(app) ?: gate.withPermit {
        withContext(Dispatchers.IO) {
            runCatching {
                val drawable = pm.getActivityIcon(ComponentName(app.pkg, app.cls))
                Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888).also {
                    drawable.setBounds(0, 0, 128, 128)
                    drawable.draw(Canvas(it))
                    cache.put(app.key, it)
                }
            }.getOrNull()
        }
    }

    fun launch(app: AppEntry) {
        val intent = launcherIntent().setComponent(ComponentName(app.pkg, app.cls))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        runCatching { context.startActivity(intent) }
    }
}
