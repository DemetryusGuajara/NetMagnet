package com.example.ui.icons

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R

data class CatalogIcon(
    val name: String,
    val vector: ImageVector
)

object IconCatalog {
    val icons: List<CatalogIcon> = listOf(
        CatalogIcon("Public", Icons.Filled.Public),
        CatalogIcon("Home", Icons.Filled.Home),
        CatalogIcon("Star", Icons.Filled.Star),
        CatalogIcon("Bookmark", Icons.Filled.Bookmark),
        CatalogIcon("Favorite", Icons.Filled.Favorite),
        CatalogIcon("Search", Icons.Filled.Search),
        CatalogIcon("Code", Icons.Filled.Code),
        CatalogIcon("Terminal", Icons.Filled.Terminal),
        CatalogIcon("Cloud", Icons.Filled.Cloud),
        CatalogIcon("Folder", Icons.Filled.Folder),
        CatalogIcon("Email", Icons.Filled.Email),
        CatalogIcon("Chat", Icons.Filled.Chat),
        CatalogIcon("Forum", Icons.Filled.Forum),
        CatalogIcon("Send", Icons.Filled.Send),
        CatalogIcon("Call", Icons.Filled.Call),
        CatalogIcon("Camera", Icons.Filled.CameraAlt),
        CatalogIcon("Video", Icons.Filled.Videocam),
        CatalogIcon("Headphones", Icons.Filled.Headphones),
        CatalogIcon("Music", Icons.Filled.MusicNote),
        CatalogIcon("Movie", Icons.Filled.Movie),
        CatalogIcon("TV", Icons.Filled.Tv),
        CatalogIcon("Radio", Icons.Filled.Radio),
        CatalogIcon("Games", Icons.Filled.SportsEsports),
        CatalogIcon("Article", Icons.Filled.Article),
        CatalogIcon("Book", Icons.Filled.Book),
        CatalogIcon("Newspaper", Icons.Filled.Newspaper),
        CatalogIcon("School", Icons.Filled.School),
        CatalogIcon("Work", Icons.Filled.Work),
        CatalogIcon("Business", Icons.Filled.Business),
        CatalogIcon("Bank", Icons.Filled.AccountBalance),
        CatalogIcon("Cart", Icons.Filled.ShoppingCart),
        CatalogIcon("Bag", Icons.Filled.ShoppingBag),
        CatalogIcon("Store", Icons.Filled.Store),
        CatalogIcon("Money", Icons.Filled.AttachMoney),
        CatalogIcon("Trending", Icons.Filled.TrendingUp),
        CatalogIcon("Analytics", Icons.Filled.Analytics),
        CatalogIcon("Dashboard", Icons.Filled.Dashboard),
        CatalogIcon("Settings", Icons.Filled.Settings),
        CatalogIcon("Build", Icons.Filled.Build),
        CatalogIcon("Palette", Icons.Filled.Palette),
        CatalogIcon("Brush", Icons.Filled.Brush),
        CatalogIcon("Notifications", Icons.Filled.Notifications),
        CatalogIcon("Schedule", Icons.Filled.Schedule),
        CatalogIcon("Event", Icons.Filled.Event),
        CatalogIcon("Location", Icons.Filled.LocationOn),
        CatalogIcon("Map", Icons.Filled.Map),
        CatalogIcon("Explore", Icons.Filled.Explore),
        CatalogIcon("Car", Icons.Filled.DirectionsCar),
        CatalogIcon("Flight", Icons.Filled.Flight),
        CatalogIcon("Restaurant", Icons.Filled.Restaurant),
        CatalogIcon("Cafe", Icons.Filled.LocalCafe),
        CatalogIcon("Fitness", Icons.Filled.FitnessCenter),
        CatalogIcon("Lock", Icons.Filled.Lock),
        CatalogIcon("Security", Icons.Filled.Security),
        CatalogIcon("Shield", Icons.Filled.Shield),
        CatalogIcon("Key", Icons.Filled.Key),
        CatalogIcon("Pets", Icons.Filled.Pets),
        CatalogIcon("Person", Icons.Filled.Person),
        CatalogIcon("Group", Icons.Filled.Group),
        CatalogIcon("Download", Icons.Filled.Download),
    )

    fun getVector(name: String): ImageVector {
        return icons.firstOrNull { it.name.equals(name, ignoreCase = true) }?.vector
            ?: Icons.Filled.Public
    }

    /**
     * Drawable id of the same glyph, from the VectorDrawables bundled in the
     * app (used to rasterise the launcher icon of generated APKs, so the APK
     * icon matches the preview in the picker exactly).
     */
    fun getDrawableRes(name: String?): Int {
        if (name == null) return R.drawable.nm_public
        val key = name.lowercase()
        return when (key) {
            "public" -> R.drawable.nm_public
            "home" -> R.drawable.nm_home
            "star" -> R.drawable.nm_star
            "bookmark" -> R.drawable.nm_bookmark
            "favorite" -> R.drawable.nm_favorite
            "search" -> R.drawable.nm_search
            "code", "terminal" -> R.drawable.nm_code
            "cloud" -> R.drawable.nm_cloud
            "folder" -> R.drawable.nm_folder
            "email" -> R.drawable.nm_email
            "chat" -> R.drawable.nm_chat
            "forum" -> R.drawable.nm_forum
            "send" -> R.drawable.nm_send
            "call" -> R.drawable.nm_call
            "camera" -> R.drawable.nm_camera
            "video" -> R.drawable.nm_video
            "headphones" -> R.drawable.nm_headphones
            "music" -> R.drawable.nm_music
            "movie" -> R.drawable.nm_movie
            "tv" -> R.drawable.nm_tv
            "radio" -> R.drawable.nm_radio
            "games" -> R.drawable.nm_games
            "article" -> R.drawable.nm_article
            "book" -> R.drawable.nm_book
            "newspaper" -> R.drawable.nm_newspaper
            "school" -> R.drawable.nm_school
            "work" -> R.drawable.nm_work
            "business" -> R.drawable.nm_business
            "bank" -> R.drawable.nm_bank
            "cart" -> R.drawable.nm_cart
            "bag" -> R.drawable.nm_bag
            "store" -> R.drawable.nm_store
            "money" -> R.drawable.nm_money
            "trending" -> R.drawable.nm_trending
            "analytics" -> R.drawable.nm_analytics
            "dashboard" -> R.drawable.nm_dashboard
            "settings" -> R.drawable.nm_settings
            "build" -> R.drawable.nm_build
            "palette" -> R.drawable.nm_palette
            "brush" -> R.drawable.nm_brush
            "notifications" -> R.drawable.nm_notifications
            "schedule" -> R.drawable.nm_schedule
            "event" -> R.drawable.nm_event
            "location" -> R.drawable.nm_location
            "map" -> R.drawable.nm_map
            "explore" -> R.drawable.nm_explore
            "car" -> R.drawable.nm_car
            "flight" -> R.drawable.nm_flight
            "restaurant" -> R.drawable.nm_restaurant
            "cafe" -> R.drawable.nm_cafe
            "fitness" -> R.drawable.nm_fitness
            "lock" -> R.drawable.nm_lock
            "security", "shield" -> R.drawable.nm_security
            "key" -> R.drawable.nm_key
            "pets" -> R.drawable.nm_pets
            "person" -> R.drawable.nm_person
            "group" -> R.drawable.nm_group
            "download" -> R.drawable.nm_download
            else -> R.drawable.nm_public
        }
    }

    // 12 curated soft pastel colors (no duplicates, no oversaturated tones)
    val pastelColors = listOf(
        Color(0xFF80D8FF), // Cyan Pastel
        Color(0xFF81D4FA), // Sky Pastel
        Color(0xFF90CAF9), // Soft Blue
        Color(0xFFA5D6A7), // Soft Mint Green
        Color(0xFFC5E1A5), // Light Lime
        Color(0xFFFFF59D), // Soft Butter Yellow
        Color(0xFFFFCC80), // Soft Peach
        Color(0xFFFFAB91), // Soft Coral
        Color(0xFFF48FB1), // Soft Pink
        Color(0xFFCE93D8), // Soft Lilac
        Color(0xFFB39DDB), // Soft Lavender
        Color(0xFFB0BEC5)  // Soft Slate Gray
    )

    fun colorToHex(color: Color): String {
        val argb = color.toArgb()
        return String.format("#%06X", 0xFFFFFF and argb)
    }

    fun hexToColor(hex: String, fallback: Color = pastelColors[0]): Color {
        return try {
            val cleanHex = if (hex.startsWith("#")) hex else "#$hex"
            Color(android.graphics.Color.parseColor(cleanHex))
        } catch (e: Exception) {
            fallback
        }
    }
}
