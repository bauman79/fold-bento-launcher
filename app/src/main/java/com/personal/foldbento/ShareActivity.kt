package com.personal.foldbento

import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.core.content.IntentCompat

/** Stands in other apps' share lists under the avatars' names, and hands what it gets to the home screen. */
class ShareActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = if (intent.action == Intent.ACTION_SEND_MULTIPLE) {
            IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.firstOrNull()
        } else IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setClass(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(EXTRA_SHARED, true)
            .putExtra(EXTRA_DOYUN, componentName.className.endsWith("ShareToDoyun"))
            .putExtra(Intent.EXTRA_TEXT, intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString())
            .putExtra(Intent.EXTRA_SUBJECT, intent.getStringExtra(Intent.EXTRA_SUBJECT))
        // Only what another app lends, never a path into this app's own files.
        if (uri != null && uri.scheme == "content" && uri.authority?.startsWith(packageName) != true) {
            home.putExtra(Intent.EXTRA_STREAM, uri).putExtra(EXTRA_MIME, contentResolver.getType(uri) ?: intent.type)
            home.clipData = ClipData.newRawUri(null, uri)
            home.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { startActivity(home) }
        finish()
    }

    companion object {
        const val EXTRA_SHARED = "foldbento.shared"
        const val EXTRA_DOYUN = "foldbento.doyun"
        const val EXTRA_MIME = "foldbento.mime"
    }
}
