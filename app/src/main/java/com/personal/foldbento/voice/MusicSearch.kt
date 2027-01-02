package com.personal.foldbento.voice

import android.app.SearchManager
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore

/** Android's standard "play what I said" request, and the search page to fall back on. */
object MusicSearch {
    const val SPOTIFY = "com.spotify.music"

    fun playIntent(packageName: String, query: String, artistOnly: Boolean): Intent =
        Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).setPackage(packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(SearchManager.QUERY, query).apply {
                if (artistOnly) {
                    putExtra(MediaStore.EXTRA_MEDIA_FOCUS, MediaStore.Audio.Artists.ENTRY_CONTENT_TYPE)
                    putExtra(MediaStore.EXTRA_MEDIA_ARTIST, query)
                } else putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
            }

    fun searchIntent(packageName: String, query: String): Intent = when (packageName) {
        SPOTIFY -> Intent(Intent.ACTION_VIEW, Uri.parse("spotify:search:" + Uri.encode(query)))
        "com.google.android.apps.youtube.music" -> Intent(Intent.ACTION_VIEW, Uri.parse("https://music.youtube.com/search?q=" + Uri.encode(query)))
        else -> Intent(Intent.ACTION_SEARCH).putExtra(SearchManager.QUERY, query)
    }.setPackage(packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
