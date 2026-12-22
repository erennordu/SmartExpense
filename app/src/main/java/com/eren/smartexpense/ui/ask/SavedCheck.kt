/*
 * SavedCheck.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Asistan bir harcamayı (ya da taksiti, aboneliği) kaydedince kartta oynayan "Kaydedildi" animasyonu:
 *     1. kart hafifçe büyür, yeşil bir çizgi çevresini dolaşır (savedFrame)
 *     2. yeşil daire açılır, içine tik çizilir, telefon hafifçe titreşir (SavedCheck)
 *     3. tutar bir an yeşile döner ve büyür (savedPulse), çizgi söner; tik kalır
 *
 * Ne işe yarar:
 *   Harcama sormadan kaydedildiği için kullanıcı kaydın gerçekten yapıldığını hemen görsün.
 *
 * Nasıl çalışır:
 *   Tek bir sayı var: progress, 1,4 saniyede 0'dan 1'e gider. Her parça "ben şu milisaniyeler arasında oynarım"
 *   der (phase) ve kendini bu sayıdan çizer; böylece parçalar birbirinden kopmaz. progress = 1 bitmiş haldir:
 *   eski kartlar hep 1 ile çizilir, yani tik hazır durur ve hiçbir şey oynamaz.
 *   Telefonda animasyonlar kapalıysa Compose süreyi 0 sayar, tik doğrudan hazır görünür.
 *
 * Bu dosyayı kullanan:
 *   - ui/ask/AskScreen.kt -> MessageBubble (progress'i başlatır, çerçeve), kartlar (tutar), SuggestionActions (tik)
 */
package com.eren.smartexpense.ui.ask

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

internal const val SAVED_ANIMATION_MILLIS = 1400

// Tikin çizilmeye başladığı an; titreşim de burada.
private const val TICK_MILLIS = 940

/** Animasyonun [fromMillis]..[toMillis] arasındaki parçası ne kadar ilerledi: başlamadıysa 0, bittiyse 1. */
internal fun phase(progress: Float, fromMillis: Int, toMillis: Int): Float =
    ((progress * SAVED_ANIMATION_MILLIS - fromMillis) / (toMillis - fromMillis)).coerceIn(0f, 1f)

/** Önce 0'dan 1'e çıkıp sonra 0'a dönen dalga: tutarın bir an yeşerip eski haline dönmesi. */
internal fun savedPulse(progress: Float): Float = sin(phase(progress, 760, 1320) * PI).toFloat().coerceAtLeast(0f)

/**
 * Animasyonun ilerleyişini verir. [play] true olunca bir kez oynatır ve hemen [onStarted] ile haber verir;
 * ViewModel de işareti kaldırır, böylece ekrana geri dönülünce tekrar oynamaz.
 * Sonuç bir sayı değil fonksiyon: okuyan yalnızca o küçük parçayı yeniden çizer, bütün ekranı değil.
 */
@Composable
internal fun rememberSavedProgress(play: Boolean, onStarted: () -> Unit): () -> Float {
    val progress = remember { Animatable(1f) }
    var playing by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(play) {
        if (play) {
            progress.snapTo(0f)
            playing = true
            onStarted()
        }
    }
    // Ayrı LaunchedEffect: onStarted, play'i false yapar ve yukarıdaki blok iptal olur; oynatma yarıda kalmasın.
    LaunchedEffect(playing) {
        if (playing) {
            val tickAt = TICK_MILLIS.toFloat() / SAVED_ANIMATION_MILLIS
            progress.animateTo(tickAt, tween(TICK_MILLIS, easing = LinearEasing))
            // Confirm: Android'in "onaylandı" titreşimi, Android 11'de (30) geldi; eskilerde en yakını LongPress.
            haptic.performHapticFeedback(
                if (Build.VERSION.SDK_INT >= 30) HapticFeedbackType.Confirm else HapticFeedbackType.LongPress,
            )
            progress.animateTo(1f, tween(SAVED_ANIMATION_MILLIS - TICK_MILLIS, easing = LinearEasing))
            playing = false
        }
    }
    // play geldi ama yukarıdaki blok henüz çalışmadı: ilk karede bitmiş tik bir an görünmesin.
    return { if (play) 0f else progress.value }
}

/** Kartın çevresini dolaşan çizgi. drawWithCache: çizginin yolunu her karede değil, boyut değişince hesaplar. */
internal fun Modifier.savedFrame(color: Color, corner: Dp, progress: () -> Float): Modifier = drawWithCache {
    val width = 3.dp.toPx()
    // Yolu elle kuruyoruz ki çizgi sol üstten başlayıp saat yönünde dönsün (hazır addRoundRect ters yöne gidiyor).
    val box = Rect(Offset.Zero, size).deflate(width / 2)
    val d = (corner.toPx() - width / 2) * 2
    val outline = Path().apply {
        moveTo(box.left + d / 2, box.top)
        arcTo(Rect(box.right - d, box.top, box.right, box.top + d), -90f, 90f, forceMoveTo = false)
        arcTo(Rect(box.right - d, box.bottom - d, box.right, box.bottom), 0f, 90f, forceMoveTo = false)
        arcTo(Rect(box.left, box.bottom - d, box.left + d, box.bottom), 90f, 90f, forceMoveTo = false)
        arcTo(Rect(box.left, box.top, box.left + d, box.top + d), 180f, 90f, forceMoveTo = false)
    }
    // PathMeasure: bir yolun uzunluğunu ölçer ve istenen kadarını kesip verir.
    val measure = PathMeasure().apply { setPath(outline, forceClosed = true) }
    val drawn = Path()
    onDrawWithContent {
        drawContent()
        val p = progress()
        if (p < 1f) {
            drawn.reset()
            measure.getSegment(0f, measure.length * FastOutSlowInEasing.transform(phase(p, 180, 900)), drawn)
            drawPath(drawn, color, alpha = 1f - phase(p, 900, 1380), style = Stroke(width, cap = StrokeCap.Round))
        }
    }
}

/** Yeşil daire ve içine çizilen tik. Süs olduğu için ekran okuyucuya bir şey demez; yanında "Kaydedildi" yazıyor. */
@Composable
internal fun SavedCheck(disc: Color, tick: Color, progress: () -> Float, modifier: Modifier = Modifier) {
    val full = remember { Path() }
    val drawn = remember { Path() }
    val measure = remember { PathMeasure() }
    Canvas(modifier.size(24.dp)) {
        val p = progress()
        // Daire yaylanarak açılır: önce biraz fazla büyür (sin dalgası), sonra yerine oturur.
        val open = phase(p, 720, 1040)
        val scale = open + 0.18f * sin(open * PI).toFloat()
        drawCircle(disc, radius = size.minDimension / 2 * 0.86f * scale)

        full.reset()
        full.moveTo(size.width * 0.31f, size.height * 0.52f)
        full.lineTo(size.width * 0.45f, size.height * 0.65f)
        full.lineTo(size.width * 0.70f, size.height * 0.38f)
        measure.setPath(full, forceClosed = false)
        drawn.reset()
        val length = measure.length * phase(p, TICK_MILLIS, 1240)
        if (length > 0f) {
            measure.getSegment(0f, length, drawn)
            drawPath(drawn, tick, style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
