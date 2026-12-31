package com.hokwaicheng.teacherpodcast.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Hand-drawn icons (Material path data, 24dp viewport) so the app does not
 * need the multi-megabyte material-icons-extended artifact (ponytail).
 */
private fun icon(name: String, pathData: String): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        pathData = PathParser().parsePathString(pathData).toNodes(),
        fill = SolidColor(Color.Black),
    ).build()

object AppIcons {
    val Home = icon("Home", "M12 3 L22 12 H19 V21 H14 V15 H10 V21 H5 V12 H2 Z")
    val List = icon("List", "M4 6 h16 v2 H4 z M4 11 h16 v2 H4 z M4 16 h10 v2 H4 z")
    val Person = icon(
        "Person",
        "M12 12 a5 5 0 1 0 0 -10 a5 5 0 0 0 0 10 z M12 14 c-4.4 0 -8 2.2 -8 5 v2 h16 v-2 c0 -2.8 -3.6 -5 -8 -5 z",
    )
    val Play = icon("Play", "M8 5 v14 l11 -7 z")
    val Pause = icon("Pause", "M7 5 h4 v14 H7 z M13 5 h4 v14 h-4 z")
    val Replay = icon("Replay", "M12 5 V1 L7 6 l5 5 V7 a6 6 0 1 1 -6 6 H4 a8 8 0 1 0 8 -8 z")
    val Forward = icon("Forward", "M12 5 V1 l5 5 -5 5 V7 a6 6 0 1 0 6 6 h2 a8 8 0 1 1 -8 -8 z")
    val Search = icon(
        "Search",
        "M15.5 14 h-0.79 l-0.28 -0.27 a6.5 6.5 0 1 0 -0.7 0.7 l0.27 0.28 v0.79 l5 4.99 L20.49 19 l-4.99 -5 z " +
            "M9.5 14 A4.5 4.5 0 1 1 14 9.5 A4.5 4.5 0 0 1 9.5 14 z",
    )
    val Add = icon("Add", "M19 13 h-6 v6 h-2 v-6 H5 v-2 h6 V5 h2 v6 h6 z")
    val Back = icon("Back", "M20 11 H7.83 l5.59 -5.59 L12 4 l-8 8 8 8 1.41 -1.41 L7.83 13 H20 z")
    val Star = icon(
        "Star",
        "M12 17.27 L18.18 21 l-1.64 -7.03 L22 9.24 l-7.19 -0.61 L12 2 L9.19 8.63 L2 9.24 l5.46 4.73 L5.82 21 z",
    )
    val Check = icon("Check", "M9 16.17 L4.83 12 l-1.42 1.41 L9 19 L21 7 l-1.41 -1.41 z")
    val Close = icon(
        "Close",
        "M19 6.41 L17.59 5 L12 10.59 L6.41 5 L5 6.41 L10.59 12 L5 17.59 L6.41 19 L12 13.41 L17.59 19 L19 17.59 L13.41 12 z",
    )
    val Refresh = icon(
        "Refresh",
        "M17.65 6.35 A8 8 0 1 0 19.73 14 h-2.08 a6 6 0 1 1 -1.41 -6.24 L13 11 h7 V4 z",
    )
    val Download = icon("Download", "M19 9 h-4 V3 H9 v6 H5 l7 7 z M5 18 v2 h14 v-2 z")
    val Delete = icon(
        "Delete",
        "M6 19 a2 2 0 0 0 2 2 h8 a2 2 0 0 0 2 -2 V7 H6 z M19 4 h-3.5 l-1 -1 h-5 l-1 1 H5 v2 h14 z",
    )
    val Next = icon("Next", "M6 18 l8.5 -6 L6 6 z M16 6 h2 v12 h-2 z")
    val More = icon(
        "More",
        "M12 8 a2 2 0 1 0 0 -4 a2 2 0 0 0 0 4 z M12 14 a2 2 0 1 0 0 -4 " +
            "a2 2 0 0 0 0 4 z M12 20 a2 2 0 1 0 0 -4 a2 2 0 0 0 0 4 z",
    )
    val Up = icon("Up", "M12 8 l6 6 -1.4 1.4 L12 10.8 l-4.6 4.6 L6 14 z")
    val Down = icon("Down", "M12 16 l-6 -6 1.4 -1.4 L12 13.2 l4.6 -4.6 L18 10 z")
    val Timer = icon(
        "Timer",
        "M15 1 H9 v2 h6 z M12 22 a7 7 0 1 1 0 -14 a7 7 0 0 1 0 14 z " +
            "M12 6 a9 9 0 1 0 0 18 a9 9 0 0 0 0 -18 z M13 11 h-2 v6 l5.25 3.15 1 -1.66 -4.25 -2.55 z",
    )
}
