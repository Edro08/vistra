package com.edro08.vistra.ui.viewer

import com.edro08.vistra.domain.model.MediaItem

/**
 * Represents one page slot in Double-Page mode.
 * Videos always occupy a solo full-width page ([SoloVideo]), while surrounding
 * images pair 2-by-2 ([ImagePair]).
 */
sealed interface DoublePageSpread {
    val firstIndex: Int
    val lastIndex: Int

    data class ImagePair(
        override val firstIndex: Int,
        val first: MediaItem,
        val secondIndex: Int?,
        val second: MediaItem?,
    ) : DoublePageSpread {
        override val lastIndex: Int get() = secondIndex ?: firstIndex
    }

    data class SoloVideo(
        override val firstIndex: Int,
        val video: MediaItem.VideoFile,
    ) : DoublePageSpread {
        override val lastIndex: Int get() = firstIndex
    }
}

fun buildDoublePageSpreads(items: List<MediaItem>): List<DoublePageSpread> {
    if (items.isEmpty()) return emptyList()
    val result = mutableListOf<DoublePageSpread>()
    var i = 0
    while (i < items.size) {
        val current = items[i]
        if (current is MediaItem.VideoFile) {
            result.add(DoublePageSpread.SoloVideo(firstIndex = i, video = current))
            i += 1
        } else {
            val next = items.getOrNull(i + 1)
            if (next != null && next !is MediaItem.VideoFile) {
                result.add(
                    DoublePageSpread.ImagePair(
                        firstIndex = i,
                        first = current,
                        secondIndex = i + 1,
                        second = next,
                    ),
                )
                i += 2
            } else {
                result.add(
                    DoublePageSpread.ImagePair(
                        firstIndex = i,
                        first = current,
                        secondIndex = null,
                        second = null,
                    ),
                )
                i += 1
            }
        }
    }
    return result
}

fun findSpreadIndexForItem(spreads: List<DoublePageSpread>, itemIndex: Int): Int {
    if (spreads.isEmpty()) return 0
    val idx = spreads.indexOfFirst { itemIndex in it.firstIndex..it.lastIndex }
    return if (idx >= 0) idx else 0
}
