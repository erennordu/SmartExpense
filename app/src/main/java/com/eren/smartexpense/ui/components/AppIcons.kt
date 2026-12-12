/*
 * AppIcons.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Uygulamanın kendi ikon seti. Her ikon 24x24'lük bir tuvale SVG "path" yazısıyla çizilmiş bir ImageVector'dür
 *   (Compose'un koda yazılmış vektör resmi): altta %16 saydam yumuşak bir dolgu, üstte 1.7 kalınlığında yuvarlak uçlu çizgi.
 *
 * Nasıl renklenir:
 *   İkon siyah tanımlanır; Icon(tint = ...) bütün pikselleri o renge boyar ama saydamlığı korur. Böylece tek ikon
 *   açık temada, koyu temada ve her renkte aynı "iki tonlu" görünür.
 *
 * Bu dosyayı kullananlar:
 *   - ui/components/AppBottomBar.kt (MainActivity verir), CategoryVisuals.kt, SubscriptionVisuals.kt
 *   - ui/home, ui/menu, ui/debts, ui/income, ui/expenses, ui/subscriptions, ui/states, ui/onboarding, ui/summary
 *
 * Not: Alt çubuğun ortasındaki fiş tara simgesi burada değil, ScanFrameIcon.kt'de.
 */
package com.eren.smartexpense.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

// stroke: çizginin yolu. fill: arkasındaki yumuşak dolgunun yolu (yoksa boş).
private fun duotone(name: String, stroke: String, fill: String = ""): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        if (fill.isNotEmpty()) {
            addPath(pathData = addPathNodes(fill), fill = SolidColor(Color.Black), fillAlpha = 0.16f)
        }
        addPath(
            pathData = addPathNodes(stroke),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.7f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }.build()

// object: tek kopyası olan bir kutu; AppIcons.Home diye çağrılır. by lazy: ikon ilk kullanılana kadar kurulmaz.
object AppIcons {
    val Warning: ImageVector by lazy {
        duotone("Warning", "M12 4 21 19.5H3zM12 10v4M12 17h.01", "M12 4 21 19.5H3z")
    }

    val Bulb: ImageVector by lazy {
        duotone(
            "Bulb",
            "M9.5 15.5a6 6 0 1 1 5 0V17h-5zM10 20h4",
            "M9.5 15.5a6 6 0 1 1 5 0V17h-5z",
        )
    }

    val Document: ImageVector by lazy {
        duotone("Document", "M6 3.5h8l4 4v13H6zM14 3.5v4h4M9 12h6M9 15.5h6", "M6 3.5h8l4 4v13H6z")
    }

    val Home: ImageVector by lazy {
        duotone(
            "Home",
            "M4 10.5 12 4l8 6.5V19a1 1 0 0 1-1 1h-4.5v-5.5h-5V20H5a1 1 0 0 1-1-1z",
            "M4 10.5 12 4l8 6.5V20H4z",
        )
    }

    val Receipt: ImageVector by lazy {
        duotone(
            "Receipt",
            "M6 3.5h12v17l-2-1.3-2 1.3-2-1.3-2 1.3-2-1.3-2 1.3zM9 8h6M9 11.5h6M9 15h3",
            "M6 3.5h12v17l-2-1.3-2 1.3-2-1.3-2 1.3-2-1.3-2 1.3z",
        )
    }

    val Chart: ImageVector by lazy {
        duotone(
            "Chart",
            "M11 5a7.5 7.5 0 1 0 8 8h-8zM14.5 3.5a6 6 0 0 1 6 6h-6z",
            "M14.5 3.5a6 6 0 0 1 6 6h-6z",
        )
    }

    val Sparkle: ImageVector by lazy {
        duotone(
            "Sparkle",
            "M11 4c.7 4.3 2.7 6.3 7 7-4.3.7-6.3 2.7-7 7-.7-4.3-2.7-6.3-7-7 4.3-.7 6.3-2.7 7-7zM18.5 16.5v4M16.5 18.5h4",
            "M11 4c.7 4.3 2.7 6.3 7 7-4.3.7-6.3 2.7-7 7-.7-4.3-2.7-6.3-7-7 4.3-.7 6.3-2.7 7-7z",
        )
    }

    val Wallet: ImageVector by lazy {
        duotone(
            "Wallet",
            "M16 7V5H6a2 2 0 0 0 0 4h12a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V7M16 14h.01",
            "M4 9h14a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2z",
        )
    }

    val Target: ImageVector by lazy {
        duotone(
            "Target",
            "M12 4a8 8 0 1 0 0 16 8 8 0 0 0 0-16zM12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8zM12 12h.01",
            "M12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8z",
        )
    }

    val Card: ImageVector by lazy {
        duotone(
            "Card",
            "M5 6h14a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2zM3 10h18M7 14.5h4",
            "M3 8a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v2H3z",
        )
    }

    val Repeat: ImageVector by lazy { duotone("Repeat", "M5 11a5 5 0 0 1 5-5h8M15 3l3 3-3 3M19 13a5 5 0 0 1-5 5H6M9 21l-3-3 3-3") }

    val Cart: ImageVector by lazy {
        duotone(
            "Cart",
            "M3.5 4.5H6L8.3 15h9.2l2-7.5H7M9.5 19.5h.01M16.5 19.5h.01",
            "M7 7.5h12.5l-2 7.5H8.3z",
        )
    }

    val Food: ImageVector by lazy {
        duotone(
            "Food",
            "M6 3.5v5a2.5 2.5 0 0 0 5 0v-5M8.5 3.5v17M18 3.5c-2 1-3 3.5-3 7V14h3zM18 14v6.5",
            "M18 3.5c-2 1-3 3.5-3 7V14h3z",
        )
    }

    val Bus: ImageVector by lazy {
        duotone(
            "Bus",
            "M6 4h12a2 2 0 0 1 2 2v11H4V6a2 2 0 0 1 2-2zM4 11h16M7.5 17v2.5M16.5 17v2.5M7.5 14h.01M16.5 14h.01",
            "M4 11h16v6H4z",
        )
    }

    val Bolt: ImageVector by lazy {
        duotone(
            "Bolt",
            "M13 3 5 13.5h6L10.5 21 19 10.5h-6z",
            "M13 3 5 13.5h6L10.5 21 19 10.5h-6z",
        )
    }

    val Bag: ImageVector by lazy {
        duotone(
            "Bag",
            "M6 8h12l1 12.5H5zM9 10.5V7a3 3 0 0 1 6 0v3.5",
            "M6 8h12l1 12.5H5z",
        )
    }

    val Health: ImageVector by lazy {
        duotone(
            "Health",
            "M12 20s-8-4.8-8-10.5a4.2 4.2 0 0 1 8-2 4.2 4.2 0 0 1 8 2C20 15.2 12 20 12 20zM8 12h2l1.5-2.5 2 4.5 1-2H16",
            "M12 20s-8-4.8-8-10.5a4.2 4.2 0 0 1 8-2 4.2 4.2 0 0 1 8 2C20 15.2 12 20 12 20z",
        )
    }

    val Ticket: ImageVector by lazy {
        duotone(
            "Ticket",
            "M4 6.5h16V10a2 2 0 0 0 0 4v3.5H4V14a2 2 0 0 0 0-4zM14 7.5v1M14 11.5v1M14 15.5v1",
            "M4 6.5h16V10a2 2 0 0 0 0 4v3.5H4V14a2 2 0 0 0 0-4z",
        )
    }

    val Key: ImageVector by lazy {
        duotone(
            "Key",
            "M8 8a4.5 4.5 0 1 0 0 9 4.5 4.5 0 0 0 0-9zM12.5 12.5H21v3M17.5 12.5V15M8 12.5h.01",
            "M8 8a4.5 4.5 0 1 0 0 9 4.5 4.5 0 0 0 0-9z",
        )
    }

    val Bank: ImageVector by lazy {
        duotone(
            "Bank",
            "M3.5 9.5 12 4l8.5 5.5zM6 12.5v4.5M10 12.5v4.5M14 12.5v4.5M18 12.5v4.5M4 20h16",
            "M3.5 9.5 12 4l8.5 5.5z",
        )
    }

    val Shield: ImageVector by lazy {
        duotone(
            "Shield",
            "M12 3.5 19 6v5.5c0 4.5-3 7.5-7 9-4-1.5-7-4.5-7-9V6zM9 12l2 2 4-4",
            "M12 3.5 19 6v5.5c0 4.5-3 7.5-7 9-4-1.5-7-4.5-7-9V6z",
        )
    }

    val Box: ImageVector by lazy {
        duotone(
            "Box",
            "M12 3.5 20 8v8l-8 4.5L4 16V8zM4 8l8 4.5L20 8M12 12.5v8",
            "M4 8l8-4.5L20 8l-8 4.5z",
        )
    }

    val Sliders: ImageVector by lazy {
        duotone(
            "Sliders",
            "M4 7h8.8M17.2 7H20M4 17h2.8M11.2 17H20M15 4.8a2.2 2.2 0 1 0 0 4.4 2.2 2.2 0 0 0 0-4.4zM9 14.8a2.2 2.2 0 1 0 0 4.4 2.2 2.2 0 0 0 0-4.4z",
            "M15 4.8a2.2 2.2 0 1 0 0 4.4 2.2 2.2 0 0 0 0-4.4zM9 14.8a2.2 2.2 0 1 0 0 4.4 2.2 2.2 0 0 0 0-4.4z",
        )
    }

    val Bell: ImageVector by lazy {
        duotone(
            "Bell",
            "M6 16v-5a6 6 0 0 1 12 0v5l1.5 2h-15zM10 20.5a2 2 0 0 0 4 0",
            "M6 16v-5a6 6 0 0 1 12 0v5l1.5 2h-15z",
        )
    }

    val Book: ImageVector by lazy {
        duotone(
            "Book",
            "M12 6.5C10 5 7 4.5 4 5v13.5c3-.5 6 0 8 1.5 2-1.5 5-2 8-1.5V5c-3-.5-6 0-8 1.5zM12 6.5V20",
            "M12 6.5C14 5 17 4.5 20 5v13.5c-3-.5-6 0-8 1.5z",
        )
    }

    val Info: ImageVector by lazy {
        duotone(
            "Info",
            "M12 4a8 8 0 1 0 0 16 8 8 0 0 0 0-16zM12 11v5M12 8h.01",
            "M12 4a8 8 0 1 0 0 16 8 8 0 0 0 0-16z",
        )
    }

    val Camera: ImageVector by lazy {
        duotone(
            "Camera",
            "M4 8h3.5L9 5.5h6L16.5 8H20v11H4zM12 10a3.5 3.5 0 1 0 0 7 3.5 3.5 0 0 0 0-7z",
            "M12 10a3.5 3.5 0 1 0 0 7 3.5 3.5 0 0 0 0-7z",
        )
    }

    val Gallery: ImageVector by lazy {
        duotone(
            "Gallery",
            "M5 5h14v14H5zM5 16.5 9.5 12l3.5 3.5 2.5-2.5 3.5 3.5M15 8.5h.01",
            "M5 16.5 9.5 12l3.5 3.5 2.5-2.5 3.5 3.5V19H5z",
        )
    }

    val Pencil: ImageVector by lazy {
        duotone(
            "Pencil",
            "M15.5 4.5l4 4L9 19l-5 1 1-5zM13 7l4 4",
            "M15.5 4.5l4 4-2.5 2.5-4-4z",
        )
    }

    val Eye: ImageVector by lazy {
        duotone(
            "Eye",
            "M3 12s3.5-6 9-6 9 6 9 6-3.5 6-9 6-9-6-9-6zM12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6z",
            "M12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6z",
        )
    }

    val EyeOff: ImageVector by lazy { duotone("EyeOff", "M4 4l16 16M10 6.2c.6-.1 1.3-.2 2-.2 5.5 0 9 6 9 6a17 17 0 0 1-2.6 3.2M6.2 7.8A16 16 0 0 0 3 12s3.5 6 9 6c1.3 0 2.5-.3 3.5-.8") }

    val Film: ImageVector by lazy {
        duotone(
            "Film",
            "M4 9.5h16V20H4zM4 9.5l-.5-3L18.5 4l.8 3.8M9 5.6l2.5 3M14 4.8l2.5 3",
            "M4 9.5h16V20H4z",
        )
    }

    val Music: ImageVector by lazy {
        duotone(
            "Music",
            "M9 17.5V6l10-2v11.5M6.5 15a2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0-5zM16.5 13a2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0-5z",
            "M6.5 15a2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0-5zM16.5 13a2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0-5z",
        )
    }

    val Game: ImageVector by lazy {
        duotone(
            "Game",
            "M7 8h10a4 4 0 0 1 4 4.5l-.5 3.5a2 2 0 0 1-3.5 1L15 15H9l-2 2a2 2 0 0 1-3.5-1L3 12.5A4 4 0 0 1 7 8zM8 10v3M6.5 11.5h3M16 11.5h.01",
            "M7 8h10a4 4 0 0 1 4 4.5l-.5 3.5a2 2 0 0 1-3.5 1L15 15H9l-2 2a2 2 0 0 1-3.5-1L3 12.5A4 4 0 0 1 7 8z",
        )
    }

    val Sport: ImageVector by lazy { duotone("Sport", "M7 7v10M17 7v10M4 9.5v5M20 9.5v5M7 12h10") }

    val Phone: ImageVector by lazy {
        duotone(
            "Phone",
            "M8 3.5h8A1.5 1.5 0 0 1 17.5 5v14a1.5 1.5 0 0 1-1.5 1.5H8A1.5 1.5 0 0 1 6.5 19V5A1.5 1.5 0 0 1 8 3.5zM11 17.5h2",
            "M6.5 5h11v10h-11z",
        )
    }

    val Globe: ImageVector by lazy {
        duotone(
            "Globe",
            "M12 4a8 8 0 1 0 0 16 8 8 0 0 0 0-16zM4 12h16M12 4c2.2 2.3 3.3 5 3.3 8s-1.1 5.7-3.3 8c-2.2-2.3-3.3-5-3.3-8s1.1-5.7 3.3-8z",
            "M12 4a8 8 0 1 0 0 16 8 8 0 0 0 0-16z",
        )
    }

    val Cloud: ImageVector by lazy {
        duotone(
            "Cloud",
            "M7 18.5a4 4 0 0 1-.5-8 5.5 5.5 0 0 1 10.7 1.2 3.5 3.5 0 0 1-.7 6.8z",
            "M7 18.5a4 4 0 0 1-.5-8 5.5 5.5 0 0 1 10.7 1.2 3.5 3.5 0 0 1-.7 6.8z",
        )
    }

    val School: ImageVector by lazy {
        duotone(
            "School",
            "M2.5 9 12 4.5 21.5 9 12 13.5zM6.5 11v5c3 2.5 8 2.5 11 0v-5M21.5 9v5",
            "M2.5 9 12 4.5 21.5 9 12 13.5z",
        )
    }

    val News: ImageVector by lazy {
        duotone(
            "News",
            "M4 5h13v14H6a2 2 0 0 1-2-2zM17 9h3v8a2 2 0 0 1-2 2h-1M7 9h7M7 12.5h7M7 16h4",
            "M4 5h13v14H6a2 2 0 0 1-2-2z",
        )
    }

    val Clock: ImageVector by lazy {
        duotone(
            "Clock",
            "M12 4a8 8 0 1 0 0 16 8 8 0 0 0 0-16zM12 8v4.5l3 1.5",
            "M12 4a8 8 0 1 0 0 16 8 8 0 0 0 0-16z",
        )
    }

    val Check: ImageVector by lazy {
        duotone(
            "Check",
            "M12 4a8 8 0 1 0 0 16 8 8 0 0 0 0-16zM8.5 12.2l2.5 2.5 4.5-5",
            "M12 4a8 8 0 1 0 0 16 8 8 0 0 0 0-16z",
        )
    }

    val Lock: ImageVector by lazy {
        duotone(
            "Lock",
            "M7 10.5h10a1 1 0 0 1 1 1V19a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1v-7.5a1 1 0 0 1 1-1zM8.5 10.5V8a3.5 3.5 0 0 1 7 0v2.5M12 14.5v1.5",
            "M7 10.5h10a1 1 0 0 1 1 1V19a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1v-7.5a1 1 0 0 1 1-1z",
        )
    }

    val Undo: ImageVector by lazy { duotone("Undo", "M9 5 4.5 9.5 9 14M4.5 9.5H14a5.5 5.5 0 0 1 0 11h-3") }
}
