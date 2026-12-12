/*
 * ExpenseFormParts.kt
 * ------------------------------------------------------------
 * Ne yapar:
 *   Harcama formunun (AddExpenseScreen) küçük, tekrar kullanılan parçalarını çizer:
 *     - ScanBanner     : "✨ Yapay zekâ fişi okudu. Kaydetmeden önce sarı alanlara bak." kutusu; solda fişin küçük resmi
 *                        (decodeReceiptThumbnail ile arka planda açılır, açılamazsa resimsiz)
 *     - FieldCard      : başlıklı alan kartı (Tutar, Mağaza, Tarih, Not). Sağ üstte güven etiketi çıkabilir:
 *                        "✓ Emin" (yeşil) ya da "⚠ Kontrol et" (sarı kart + neden yazısı)
 *     - CategoryPicker : kategori çipleri. Önce önerilen, sonra son kullanılanlar, sonra "Diğer ▾" menüsü
 *     - FormBottomBar  : altta sabit "Vazgeç" ve "✓ Kaydet" butonları, üstünde küçük "yapay zekâ hata yapabilir" uyarısı
 *   categoryChipOrder: hangi kategorilerin çip olarak, hangi sırayla görüneceğini hesaplayan saf fonksiyon.
 *
 * Ne işe yarar:
 *   AddExpenseScreen'in uzun olmasını önler: ekranın durumu (yazılanlar, seçimler) orada, çizim ayrıntıları burada.
 *   Güven fikri: yapay zekâ bir alandan emin değilse (ScannedReceipt.uncertainFields) o alanın kartı sarı olur
 *   ve nedeni yazar; emin olduklarında yeşil "Emin" görünür. Yüzde yerine iki seviye kullanıyoruz.
 *   Bu dosya renkleri sadece MaterialTheme.colorScheme ve MaterialTheme.extraColors'tan alır (sabit renk yok).
 *
 * Kullandığı dosyalar:
 *   - data/receipt/ImageLoader.kt        -> calculateInSampleSize (küçük resim için küçültme katsayısı)
 *   - data/model/Category.kt             -> kategori listesi ve adları (labelRes)
 *   - ui/components/CategoryVisuals.kt   -> Category.icon(): çipteki ikon
 *   - ui/theme/Theme.kt                  -> MaterialTheme.extraColors (warn*, ai*, down, text2)
 *   - res/values/strings_form.xml        -> form_... metinleri
 *
 * Bu dosyayı kullananlar:
 *   - ui/addexpense/AddExpenseScreen.kt -> bu parçaları alt alta dizerek formu kurar
 */
package com.eren.smartexpense.ui.addexpense

import com.eren.smartexpense.ui.components.categoryInk
import androidx.compose.material3.Icon
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.runtime.produceState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.eren.smartexpense.data.receipt.calculateInSampleSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.BorderStroke

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eren.smartexpense.R
import com.eren.smartexpense.data.model.Category
import com.eren.smartexpense.ui.components.icon
import com.eren.smartexpense.ui.theme.extraColors

// Bir alan kartının güven durumu.
//   NONE  : etiket yok (elle giriş ve düzenleme: yapay zekâ karışmadı)
//   SURE  : "✓ Emin"
//   CHECK : "⚠ Kontrol et" (sarı kart)
enum class FieldConfidence { NONE, SURE, CHECK }

// Fotoğrafı arka planda (Dispatchers.IO) açıp küçük bir Bitmap'e çeviren varsayılan fonksiyon.
// inJustDecodeBounds = true: resmi belleğe açmadan sadece boyunu öğrenir. Sonra calculateInSampleSize
// (ImageLoader.kt) ile "kaç kat küçülterek açayım" hesaplanır ve uzun kenar yaklaşık 300 piksele iner.
// Okunamazsa null döner; banner o zaman resimsiz çizilir.
internal suspend fun decodeReceiptThumbnail(context: Context, uri: Uri): Bitmap? =
    withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
            val options = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxEdge = 300)
            }
            val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                ?: return@withContext null
            // EXIF yönü: kamera fotoğrafı yan kaydedip yönü etikete yazar; etiketi okuyup bitmap'i döndürürüz.
            // Yeni bir InputStream gerekir (ilki tüketildi). Okunamazsa derece 0 sayılır, resim döndürülmez.
            val degrees = try {
                resolver.openInputStream(uri)?.use { stream ->
                    when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                } ?: 0f
            } catch (e: Exception) {
                0f
            }
            if (degrees == 0f) {
                decoded
            } else {
                val matrix = Matrix().apply { postRotate(degrees) }
                try {
                    Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                } catch (e: Exception) {
                    decoded
                }
            }
        } catch (e: Exception) {
            null
        }
    }

// Fiş okununca üstte çıkan mor (ai) kutu: solda fişin küçük resmi, yanında iki satır yazı.
// imageUri null ya da resim açılamazsa resim kutusu hiç çizilmez.
// loadBitmap: resmi açan fonksiyon; testte hazır bir Bitmap veren sürümle değiştirilebilir.
@Composable
internal fun ScanBanner(
    modifier: Modifier = Modifier,
    imageUri: Uri? = null,
    loadBitmap: suspend (Uri) -> Bitmap? = { uri -> null },
) {
    // produceState: arka planda (suspend) iş yapıp sonucu State olarak verir; uri değişirse yeniden çalışır.
    val bitmap by produceState<Bitmap?>(initialValue = null, imageUri) {
        value = if (imageUri == null) null else loadBitmap(imageUri)
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.extraColors.aiContainer,
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            bitmap?.let { receipt ->
                Image(
                    bitmap = receipt.asImageBitmap(),
                    contentDescription = stringResource(R.string.form_receipt_photo),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 44.dp, height = 56.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp)),
                )
            }
            Column {
                Text(
                    text = stringResource(R.string.form_banner_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.form_banner_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

// Başlıklı alan kartı. content: kartın değeri (yazı kutusu ya da tarih yazısı); çağıran verir.
// onClick verilirse bütün kart dokunulabilir olur (Tarih kartı takvimi böyle açar).
// note: sarı kartta değerin altında çıkan neden yazısı (null ise çıkmaz).
// content: @Composable () -> Unit = "içine çizim kodu alan parametre"; çağırırken süslü parantez içine yazılır.
@Composable
internal fun FieldCard(
    label: String,
    confidence: FieldConfidence,
    modifier: Modifier = Modifier,
    note: String? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val isCheck = confidence == FieldConfidence.CHECK
    val extra = MaterialTheme.extraColors
    val shape = RoundedCornerShape(20.dp)
    val color = if (isCheck) extra.warnContainer else MaterialTheme.colorScheme.surface
    // Sarı kartta çerçeve daha kalın ve sarı; normal kartta ince gri çerçeve.
    val border = if (isCheck) BorderStroke(2.dp, extra.warnBorder)
    else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)

    // Yazı kutulu kartlarda (onClick yok) başlığı ve etiketi ekran okuyucuya KUTUNUN kendisi söyler
    // (contentDescription = başlık, stateDescription = güven; AddExpenseScreen'de). Burada tekrar okunmasın diye
    // invisibleToUser: "ekran okuyucudan gizle ama ekranda göster". Tarih kartı tek bir düğme olduğu için
    // orada her şey okunur.
    val hideFromReader = onClick == null
    val readerModifier = if (hideFromReader) Modifier.semantics { invisibleToUser() } else Modifier

    // Kartın içi: üstte başlık; altta değer satırı (solda değer, sağda güven etiketi); en altta neden yazısı.
    val body: @Composable () -> Unit = {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (isCheck) extra.warn else extra.text2,
                modifier = readerModifier,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                // weight(1f): değer kalan yeri doldurur; güven etiketi sağa yaslanır.
                Column(modifier = Modifier.weight(1f)) { content() }
                when (confidence) {
                    FieldConfidence.SURE -> Text(
                        text = stringResource(R.string.form_confident),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = extra.down, // yeşil: "harcama azaldı" rengi burada "emin" anlamında da kullanılıyor
                        modifier = readerModifier.padding(start = 8.dp),
                    )
                    FieldConfidence.CHECK -> Text(
                        text = stringResource(R.string.form_check),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = extra.warn,
                        modifier = readerModifier.padding(start = 8.dp),
                    )
                    FieldConfidence.NONE -> Unit
                }
            }
            if (isCheck && note != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = extra.warn,
                )
            }
        }
    }

    // Surface(onClick = ...) sürümü: dokunma dalgası (ripple) kartın yuvarlak şeklini izler.
    // (clickable ile dalga dikdörtgen taşardı.) Role.Button'ı bu sürüm kendisi ekler.
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = color,
            border = border,
            content = body,
        )
    } else {
        Surface(modifier = modifier.fillMaxWidth(), shape = shape, color = color, border = border, content = body)
    }
}

/**
 * Hangi kategoriler çip olarak, hangi sırayla görünür?
 *   1) önerilen kategori (fişten gelen; yoksa atlanır)
 *   2) son kullanılanlar (recent)
 *   3) en az 4 çip olsun diye varsayılan sıradan tamamlama (yeni kullanıcının listesi boş kalmasın)
 *   4) seçili kategori listede yoksa sona eklenir (seçim hep görünsün)
 * "Diğer" (OTHER) çip olmaz; o, "Diğer ▾" menüsünde durur. İstisna: Claude "Diğer" önerdiyse onu da gösteririz.
 * Aynı kategori iki kez girmez (distinct).
 */
internal fun categoryChipOrder(
    suggested: Category?,
    recent: List<Category>,
    selected: Category,
): List<Category> {
    val result = mutableListOf<Category>()
    suggested?.let { result.add(it) }
    recent.filter { it != Category.OTHER }.forEach { if (it !in result) result.add(it) }
    Category.entries.filter { it != Category.OTHER }.forEach {
        if (result.size < 4 && it !in result) result.add(it)
    }
    if (selected != Category.OTHER && selected !in result) result.add(selected)
    return result
}

// Tasarımdaki çip görünümü: seçili çip primaryContainer zemin + primary yazı (çerçevesiz); seçili olmayan çip
// surfaceVariant zemin + ince outlineVariant çerçeve + onSurface yazı. Köşe 12dp, yükseklik 36dp.
private val FormChipShape = RoundedCornerShape(12.dp)

@Composable
private fun formChipColors() = FilterChipDefaults.filterChipColors(
    containerColor = MaterialTheme.colorScheme.surfaceVariant,
    labelColor = MaterialTheme.colorScheme.onSurface,
    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
    selectedLabelColor = MaterialTheme.colorScheme.primary,
)

@Composable
private fun formChipBorder(selected: Boolean) = FilterChipDefaults.filterChipBorder(
    enabled = true,
    selected = selected,
    borderColor = MaterialTheme.colorScheme.outlineVariant,
    selectedBorderColor = Color.Transparent,
)

// "Kategori" başlığı + çipler. Seçili çipte ✓ görünür (✓ süstür, ekran okuyucudan gizlenir).
// Başlığın yanında: fiş bir kategori önerdiyse "✨ önerilen"; kategori şüpheliyse sağda "⚠ Kontrol et".
// categoryNote: şüpheli kategorinin nedeni (yoksa null).
@OptIn(ExperimentalLayoutApi::class) // FlowRow henüz "deneysel" işaretli; bilerek kullanıyoruz.
@Composable
internal fun CategoryPicker(
    selected: Category,
    suggested: Category?,
    recent: List<Category>,
    categoryUncertain: Boolean,
    categoryNote: String?,
    onSelect: (Category) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extra = MaterialTheme.extraColors
    val shown = categoryChipOrder(suggested, recent, selected)
    // "Diğer ▾" menüsünde çip olarak görünmeyen bütün kategoriler durur.
    val rest = Category.entries.filter { it !in shown }
    var menuOpen by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.add_expense_category_label), // "Kategori"
                style = MaterialTheme.typography.labelLarge, // alan kartlarının başlıklarıyla aynı stil
                color = extra.text2,
            )
            if (suggested != null) {
                Text(
                    // "· ✨ önerilen": ayraç ve ✨ metnin kendisinde (strings_form.xml), kodda yapıştırma yok.
                    text = stringResource(R.string.form_category_suggested),
                    style = MaterialTheme.typography.labelLarge,
                    color = extra.ai,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            if (categoryUncertain) {
                Text(
                    text = stringResource(R.string.form_check),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = extra.warn,
                )
            }
        }
        if (categoryUncertain && categoryNote != null) {
            Text(text = categoryNote, style = MaterialTheme.typography.bodyMedium, color = extra.warn)
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            shown.forEach { category ->
                val isSelected = category == selected
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelect(category) },
                    modifier = Modifier.height(36.dp),
                    shape = FormChipShape,
                    colors = formChipColors(),
                    border = formChipBorder(isSelected),
                    leadingIcon = {
                        Icon(category.icon(), contentDescription = null, tint = categoryInk(category), modifier = Modifier.size(18.dp))
                    },
                    // Row içinde iki Text: ad ve (seçiliyse) ✓. Ekran okuyucu seçili durumunu FilterChip'ten zaten
                    // söylüyor; ✓ sadece süs olduğu için clearAndSetSemantics ile okuyucudan gizli ("seçili, tik" denmesin).
                    label = {
                        Row {
                            Text(stringResource(category.labelRes), style = MaterialTheme.typography.bodyLarge)
                            if (isSelected) {
                                Text(stringResource(R.string.form_check_mark), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.clearAndSetSemantics { })
                            }
                        }
                    },
                )
            }
            if (rest.isNotEmpty()) {
                // "Diğer ▾": çip + açılır menü. Box, menünün çipin altında açılması için ortak çapa.
                Box {
                    // Seçili kategori "Diğer" ise ve ayrı bir çipi yoksa bu çip seçili görünür.
                    val otherIsSelected = selected == Category.OTHER && Category.OTHER !in shown
                    // contentDescription: ekran okuyucu "Diğer aşağı üçgen" demesin, "Diğer kategoriler" desin.
                    val moreDescription = stringResource(R.string.form_category_more_description)
                    FilterChip(
                        selected = otherIsSelected,
                        onClick = { menuOpen = true },
                        modifier = Modifier.height(36.dp).semantics { contentDescription = moreDescription },
                        shape = FormChipShape,
                        colors = formChipColors(),
                        border = formChipBorder(otherIsSelected),
                        label = {
                            Row {
                                if (otherIsSelected) {
                                    Text(
                                        stringResource(R.string.form_check_mark_leading),
                                        modifier = Modifier.clearAndSetSemantics { },
                                    )
                                }
                                Text(stringResource(R.string.form_category_more), style = MaterialTheme.typography.bodyLarge)
                            }
                        },
                    )
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        rest.forEach { category ->
                            DropdownMenuItem(
                                text = { Text(stringResource(category.labelRes)) },
                                leadingIcon = {
                                    Icon(category.icon(), contentDescription = null, tint = categoryInk(category), modifier = Modifier.size(20.dp))
                                },
                                onClick = {
                                    menuOpen = false
                                    onSelect(category)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

// Altta sabit çubuk: (tarama varsa) küçük uyarı, altında "Vazgeç" (ince, dar) ve "✓ Kaydet" (dolu, geniş, 52dp).
// Fitts yasası: sık kullanılan, önemli buton (Kaydet) büyük ve başparmağın altında.
@Composable
internal fun FormBottomBar(
    showAiDisclaimer: Boolean,
    saveEnabled: Boolean,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (showAiDisclaimer) {
                    Text(
                        text = stringResource(R.string.form_ai_disclaimer),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.extraColors.text2,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Vazgeç: tasarımda surface zeminli, ince çerçeveli, onSurface renkli kalın yazı (ikincil, sönük).
                    OutlinedButton(
                        onClick = onCancel,
                        // weight: kalan genişliği oranla paylaşır. 1 : 1,6 -> Kaydet daha geniş.
                        modifier = Modifier.weight(1f).height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Text(
                            stringResource(R.string.form_cancel),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Button(
                        onClick = onSave,
                        enabled = saveEnabled,
                        modifier = Modifier.weight(1.6f).height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text(
                            stringResource(R.string.form_save),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
