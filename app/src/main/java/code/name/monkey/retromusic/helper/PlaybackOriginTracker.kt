/*
 * Copyright (c) 2020 Hemanth Savarla.
 *
 * Licensed under the GNU General Public License v3
 *
 * This is free software: you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or (at your option) any later version.
 *
 * This software is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY;
 * without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 */
package code.name.monkey.retromusic.helper

import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.SimpleItemAnimator
import code.name.monkey.retromusic.EXTRA_ALBUM_ID
import code.name.monkey.retromusic.EXTRA_ARTIST_ID
import code.name.monkey.retromusic.EXTRA_ARTIST_NAME
import code.name.monkey.retromusic.EXTRA_GENRE
import code.name.monkey.retromusic.EXTRA_PLAYLIST_ID
import code.name.monkey.retromusic.EXTRA_PLAYLIST_TYPE
import code.name.monkey.retromusic.R
import code.name.monkey.retromusic.model.Genre
import code.name.monkey.retromusic.model.Song

interface ICurrentSongScrollable {
    fun scrollToCurrentSong()
}

data class PlaybackOrigin(
    val destinationId: Int,
    val arguments: Bundle? = null,
)

object PlaybackOriginTracker {

    private val TRACKED_DESTINATIONS = setOf(
        R.id.action_song,
        R.id.playlistDetailsFragment,
        R.id.albumDetailsFragment,
        R.id.artistDetailsFragment,
        R.id.albumArtistDetailsFragment,
        R.id.genreDetailsFragment,
        R.id.detailListFragment,
        R.id.action_folder,
        R.id.action_search,
    )

    @Volatile
    var currentOrigin: PlaybackOrigin? = null
        private set

    @Volatile
    var pendingScrollToCurrentSong: Boolean = false

    fun recordCurrentOrigin(activity: FragmentActivity) {
        val navHostFragment =
            activity.supportFragmentManager.findFragmentById(R.id.fragment_container) as? NavHostFragment
                ?: return
        val navController = navHostFragment.navController
        val backStackEntry = navController.currentBackStackEntry ?: return
        val destId = backStackEntry.destination.id
        if (destId !in TRACKED_DESTINATIONS) {
            return
        }
        val argsCopy = backStackEntry.arguments?.let { Bundle(it) }
        currentOrigin = PlaybackOrigin(destinationId = destId, arguments = argsCopy)
    }

    fun isCurrentDestinationSameAsOrigin(navController: NavController): Boolean {
        val origin = currentOrigin ?: return false
        val currentEntry = navController.currentBackStackEntry ?: return false
        if (currentEntry.destination.id != origin.destinationId) {
            return false
        }
        val curArgs = currentEntry.arguments
        val origArgs = origin.arguments
        return when (origin.destinationId) {
            R.id.playlistDetailsFragment ->
                curArgs?.getLong(EXTRA_PLAYLIST_ID, -1L) == origArgs?.getLong(EXTRA_PLAYLIST_ID, -2L)

            R.id.albumDetailsFragment ->
                curArgs?.getLong(EXTRA_ALBUM_ID, -1L) == origArgs?.getLong(EXTRA_ALBUM_ID, -2L)

            R.id.artistDetailsFragment ->
                curArgs?.getLong(EXTRA_ARTIST_ID, -1L) == origArgs?.getLong(EXTRA_ARTIST_ID, -2L)

            R.id.albumArtistDetailsFragment ->
                curArgs?.getString(EXTRA_ARTIST_NAME) == origArgs?.getString(EXTRA_ARTIST_NAME)

            R.id.detailListFragment ->
                curArgs?.getInt(EXTRA_PLAYLIST_TYPE, -1) == origArgs?.getInt(EXTRA_PLAYLIST_TYPE, -2)

            R.id.genreDetailsFragment -> {
                @Suppress("DEPRECATION")
                val curGenre = curArgs?.getParcelable<Genre>(EXTRA_GENRE)
                @Suppress("DEPRECATION")
                val origGenre = origArgs?.getParcelable<Genre>(EXTRA_GENRE)
                curGenre?.id == origGenre?.id
            }

            else -> true
        }
    }

    fun consumePendingScroll(): Boolean {
        if (pendingScrollToCurrentSong) {
            pendingScrollToCurrentSong = false
            return true
        }
        return false
    }

    /**
     * Updates the highlight cleanly without cross-fade/overlap stutter, and scrolls only when
     * the currently playing song isn't already visible in the viewport.
     */
    fun scrollToCurrentSong(
        recyclerView: RecyclerView,
        songs: List<Song>,
        adapter: RecyclerView.Adapter<*>? = null,
        positionOffset: Int = 0,
        previousPosition: Int = RecyclerView.NO_POSITION,
    ): Int {
        val currentSongId = MusicPlayerRemote.currentSong.id
        if (currentSongId == -1L || songs.isEmpty()) {
            return previousPosition
        }
        val songIndex = songs.indexOfFirst { it.id == currentSongId }
        if (songIndex == -1) {
            return previousPosition
        }
        val targetAdapterPosition = songIndex + positionOffset

        // Disable RecyclerView change animations so the highlight switches cleanly with no ghosting
        (recyclerView.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false

        // Skip redundant rebinds when the same song fires both onPlayingMetaChanged & onPlayStateChanged
        if (previousPosition != targetAdapterPosition) {
            if (previousPosition != RecyclerView.NO_POSITION) {
                adapter?.notifyItemChanged(previousPosition)
            }
            adapter?.notifyItemChanged(targetAdapterPosition)
        }

        // Scroll only if the current song is off-screen or near the very edge
        recyclerView.post {
            val lm = recyclerView.layoutManager
            if (lm is LinearLayoutManager) {
                val firstVisible = lm.findFirstCompletelyVisibleItemPosition()
                val lastVisible = lm.findLastCompletelyVisibleItemPosition()
                val needsScroll =
                    firstVisible == RecyclerView.NO_POSITION ||
                        targetAdapterPosition < firstVisible ||
                        targetAdapterPosition >= lastVisible
                if (needsScroll) {
                    val rvHeight = recyclerView.height
                    val offset = if (rvHeight > 0) (rvHeight * 0.35f).toInt() else 0
                    lm.scrollToPositionWithOffset(targetAdapterPosition, offset)
                }
            } else {
                recyclerView.scrollToPosition(targetAdapterPosition)
            }
        }
        return targetAdapterPosition
    }
}
