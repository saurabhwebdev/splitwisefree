package com.tabby.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** The thin line icons from the design (24 grid, 1.9 stroke). Tint them with Icon(tint = …). */
object Ico {
    private fun c(cx: Float, cy: Float, r: Float) = "M${cx - r},${cy}a$r,$r 0 1,0 ${2 * r},0a$r,$r 0 1,0 ${-2 * r},0"
    private fun r(x: Float, y: Float, w: Float, h: Float, rx: Float) =
        "M${x + rx},${y}h${w - 2 * rx}a$rx,$rx 0 0 1 $rx,$rx v${h - 2 * rx}a$rx,$rx 0 0 1 ${-rx},$rx h${-(w - 2 * rx)}a$rx,$rx 0 0 1 ${-rx},${-rx}v${-(h - 2 * rx)}a$rx,$rx 0 0 1 $rx,${-rx}z"

    private fun icon(name: String, vararg d: String, size: Float = 24f, w: Float = 1.9f): ImageVector =
        ImageVector.Builder(name, 24.dp * (size / 24f), 24.dp * (size / 24f), size, size).apply {
            d.forEach { addPath(PathParser().parsePathString(it).toNodes(), stroke = SolidColor(Color.Black), strokeLineWidth = w,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) }
        }.build()

    val Back = icon("back", "M15 5l-7 7 7 7")
    val Chevron = icon("chev", "M9 5l7 7-7 7")
    val Plus = icon("plus", "M12 5v14M5 12h14")
    val Close = icon("close", "M6 6l12 12M18 6 6 18")
    val Check = icon("check", "M5 12.5l4.5 4.5L19 7.5")
    val Home = icon("home", "M4 10.5 12 4l8 6.5V19a1 1 0 0 1-1 1h-4v-6H9v6H5a1 1 0 0 1-1-1z")
    val Groups = icon("groups", c(9f, 9f, 3.2f), c(17f, 10f, 2.4f), "M3.5 19c.6-3 2.8-4.6 5.5-4.6s4.9 1.6 5.5 4.6M15 15.2c2.6-.4 4.6.9 5.3 3.8")
    val Activity = icon("activity", "M4 12h4l2-6 4 12 2-6h4")
    val Person = icon("person", c(12f, 8.5f, 3.5f), "M5 20c1-3.6 3.6-5.4 7-5.4s6 1.8 7 5.4")
    val PersonAdd = icon("personAdd", c(10f, 9f, 3.4f), "M3.5 19.5c.8-3.4 3.3-5.2 6.5-5.2 1.4 0 2.6.3 3.6 1M18 13v6M15 16h6")
    val Trip = icon("trip", "M3 18c3-1 6-1 9 0s6 1 9 0M6 14l6-9 6 9")
    val House = icon("house", "M4 11 12 4l8 7v9H4z", "M10 20v-5h4v5")
    val Food = icon("food", "M7 3v8a2 2 0 0 0 2 2v8M7 3v5M10 3v5M17 3c-2 2-2.5 5-2 9h2.5v9")
    val Scooter = icon("scooter", c(6f, 17f, 3f), c(18f, 17f, 3f), "M6 17l4-8h5l3 8M13 6h3")
    val Bag = icon("bag", "M5 11h14l-1.5 8h-11z", "M8 11c0-3 1.8-5 4-5s4 2 4 5")
    val Ball = icon("ball", c(12f, 12f, 7f), "M8 7.5c2 3 2 6 0 9M16 7.5c-2 3-2 6 0 9")
    val Basket = icon("basket", "M3 11h18l-2 9H5zM12 11V4M12 4l5 4")
    val Phone = icon("phone", r(6f, 2.5f, 12f, 19f, 3f), "M10.5 18h3")
    val Calendar = icon("calendar", r(4f, 5f, 16f, 15f, 2.5f), "M4 10h16M8 3v4M16 3v4")
    val More = icon("more", "M5 12h.01M12 12h.01M19 12h.01", w = 3.2f)
    val Repeat = icon("repeat", "M17 2l3 3-3 3", "M4 11V9a4 4 0 0 1 4-4h12", "M7 22l-3-3 3-3", "M20 13v2a4 4 0 0 1-4 4H4")
    val Search = icon("search", c(11f, 11f, 6.5f), "M16 16l4.5 4.5")
    val Chart = icon("chart", "M4 20h16M7 16v-5M12 16V7M17 16v-8")
    val Lock = icon("lock", r(5f, 10.5f, 14f, 10f, 2.5f), "M8 10.5V8a4 4 0 0 1 8 0v2.5")
    val Qr = icon("qr", r(4f, 4f, 6f, 6f, 1f), r(14f, 4f, 6f, 6f, 1f), r(4f, 14f, 6f, 6f, 1f), "M14 14h2v2h-2zM18 18h2v2h-2zM14 19h2")
    val Cash = icon("cash", r(3f, 6.5f, 18f, 11f, 2f), c(12f, 12f, 2.4f))
    val Backspace = icon("del", "M9 6h11v12H9l-6-6zM12 10l4 4M16 10l-4 4")
    val Leave = icon("leave", "M14 4h4a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-4M10 16l-4-4 4-4M6 12h10")
    val Trash = icon("trash", "M5 7h14M10 7V4h4v3M7 7l1 13h8l1-13")
    val Share = icon("share", "M12 4v11M7 9l5-5 5 5M5 14v5h14v-5")
    val Mail = icon("mail", r(3f, 5.5f, 18f, 13f, 2.5f), "M4 7l8 6 8-6")
    val Link = icon("link", "M10 14a4 4 0 0 0 5.7 0l3-3a4 4 0 0 0-5.7-5.7l-1 1M14 10a4 4 0 0 0-5.7 0l-3 3a4 4 0 0 0 5.7 5.7l1-1")

    /** Groups and expenses pick an icon by category. */
    fun forCategory(cat: String): ImageVector = when (cat) {
        "food", "drinks" -> Food; "travel" -> Scooter; "stay", "home" -> House; "shopping" -> Bag
        "bills" -> Cash; "trip" -> Trip; "sport" -> Ball; else -> Basket
    }
}
