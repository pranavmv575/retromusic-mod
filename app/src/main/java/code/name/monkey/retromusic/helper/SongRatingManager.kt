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

import android.content.Context
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import code.name.monkey.retromusic.model.Song

object SongRatingManager {
    private const val PREFS_NAME = "song_ratings"

    private val _ratingChanges = MutableLiveData(0)
    val ratingChanges: LiveData<Int> = _ratingChanges

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getRating(context: Context, songId: Long): Int {
        if (songId == -1L) return 0
        return prefs(context).getInt(songId.toString(), 0).coerceIn(0, 5)
    }

    /**
     * Sets rating 1..5 for the song. Tapping the same rating clears it back to 0.
     * Returns the new saved rating.
     */
    fun toggleOrSetRating(context: Context, songId: Long, rating: Int): Int {
        if (songId == -1L) return 0
        val current = getRating(context, songId)
        val newRating = if (current == rating) 0 else rating.coerceIn(0, 5)
        prefs(context).edit().apply {
            if (newRating == 0) {
                remove(songId.toString())
            } else {
                putInt(songId.toString(), newRating)
            }
            apply()
        }
        _ratingChanges.postValue((_ratingChanges.value ?: 0) + 1)
        return newRating
    }

    fun getRatedSongsOrdered(context: Context, allSongs: List<Song>): List<Song> {
        val allRatings = prefs(context).all
        if (allRatings.isEmpty() || allSongs.isEmpty()) return emptyList()
        return allSongs
            .mapNotNull { song ->
                val rating = (allRatings[song.id.toString()] as? Int) ?: 0
                if (rating in 1..5) song to rating else null
            }
            .sortedWith(compareByDescending<Pair<Song, Int>> { it.second }.thenBy { it.first.title.lowercase() })
            .map { it.first }
    }

    fun formatStars(rating: Int): String {
        val clamped = rating.coerceIn(0, 5)
        if (clamped == 0) return ""
        return "★".repeat(clamped) + "☆".repeat(5 - clamped)
    }
}
