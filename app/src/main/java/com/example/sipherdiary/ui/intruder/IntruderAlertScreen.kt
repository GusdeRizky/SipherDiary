package com.example.sipherdiary.ui.intruder

import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NoPhotography
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sipherdiary.data.local.entity.IntruderLogEntity
import com.example.sipherdiary.security.LockoutPolicy
import com.example.sipherdiary.ui.components.OutlineButton
import com.example.sipherdiary.ui.components.PrimaryButton
import com.example.sipherdiary.ui.components.ScreenHeader
import com.example.sipherdiary.ui.components.SectionLabel
import com.example.sipherdiary.ui.components.SipherCard
import com.example.sipherdiary.ui.theme.SipherColor
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Layar 08 — Peringatan Penyusup.
 * Mode "terkunci": muncul setelah PIN salah 3×, hanya menampilkan hitung mundur.
 *   Orang yang belum membuka kunci TIDAK boleh melihat riwayat & foto penyusup.
 * Mode "riwayat": dibuka pemilik dari Pusat Keamanan untuk melihat log & foto penyusup.
 *
 * @param logs  hanya ditampilkan di mode riwayat
 * @param lockRemainingMillis  sisa kunci (jam monotonic); hitung mundur memakai elapsedRealtime
 * @param photoTaken  apakah foto penyusup barusan berhasil diambil (untuk pesan peringatan)
 */
@Composable
fun IntruderAlertScreen(
    logs: List<IntruderLogEntity>,
    lockRemainingMillis: Long,
    photoTaken: Boolean,
    loadPhoto: suspend (String?) -> ImageBitmap?,
    isHistoryMode: Boolean,
    onBack: () -> Unit,
    onTryAgain: () -> Unit,
    onClearLogs: () -> Unit
) {
    val deadline = remember(lockRemainingMillis) { SystemClock.elapsedRealtime() + lockRemainingMillis }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(deadline) {
        while (SystemClock.elapsedRealtime() < deadline) {
            now = SystemClock.elapsedRealtime()
            delay(1000)
        }
        now = SystemClock.elapsedRealtime()
    }
    val remainingMs = (deadline - now).coerceAtLeast(0)
    val visibleLogs = if (isHistoryMode) logs else emptyList()

    Scaffold(containerColor = SipherColor.Bg) { inner ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ScreenHeader(
                    title = if (isHistoryMode) "Log Penyusup" else "Peringatan Penyusup",
                    overline = "Deteksi percobaan masuk",
                    onBack = if (isHistoryMode) onBack else null
                )
            }

            if (!isHistoryMode) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = SipherColor.Danger.copy(alpha = 0.08f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Outlined.ReportProblem, null,
                                tint = SipherColor.Danger, modifier = Modifier.size(40.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "PIN salah 3 kali",
                                fontSize = 20.sp, fontWeight = FontWeight.Bold, color = SipherColor.Ink900
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (photoTaken)
                                    "Foto orang yang mencoba membuka diary sudah diambil dan disimpan terenkripsi."
                                else "Percobaan masuk sudah dicatat.",
                                fontSize = 13.5.sp, color = SipherColor.Ink600, textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(14.dp))
                            Text(
                                LockoutPolicy.formatRemaining(remainingMs),
                                fontSize = 36.sp, fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace, color = SipherColor.Danger
                            )
                            Text(
                                if (remainingMs > 0) "Aplikasi terkunci sementara" else "Kamu bisa mencoba lagi",
                                fontSize = 12.5.sp, color = SipherColor.Ink600
                            )
                        }
                    }
                }
            }

            if (isHistoryMode) {
                item { SectionLabel("Riwayat percobaan (${visibleLogs.size})") }

                if (visibleLogs.isEmpty()) {
                    item {
                        SipherCard(color = SipherColor.Subtle) {
                            Text("Belum ada percobaan masuk yang gagal.", fontSize = 13.5.sp, color = SipherColor.Ink600)
                        }
                    }
                } else {
                    items(visibleLogs, key = { it.id }) { log -> IntruderLogCard(log, loadPhoto) }
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                if (isHistoryMode) {
                    if (visibleLogs.isNotEmpty()) OutlineButton("Hapus semua log", onClearLogs, color = SipherColor.Danger)
                } else {
                    PrimaryButton(
                        text = if (remainingMs > 0) "Tunggu ${LockoutPolicy.formatRemaining(remainingMs)}" else "Coba lagi",
                        enabled = remainingMs == 0L,
                        onClick = onTryAgain
                    )
                }
            }
        }
    }
}

@Composable
private fun IntruderLogCard(log: IntruderLogEntity, loadPhoto: suspend (String?) -> ImageBitmap?) {
    var photo by remember(log.id) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(log.id) { photo = loadPhoto(log.photoPath) }
    val time = remember(log.occurredAt) {
        SimpleDateFormat("EEEE, d MMM yyyy · HH.mm.ss", Locale.forLanguageTag("id-ID")).format(Date(log.occurredAt))
    }

    SipherCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SipherColor.Subtle),
                contentAlignment = Alignment.Center
            ) {
                val bmp = photo
                if (bmp != null) {
                    Image(bmp, "Foto penyusup", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Icon(Icons.Outlined.NoPhotography, null, tint = SipherColor.Ink600)
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(log.note, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = SipherColor.Ink900)
                Text(time, fontSize = 12.5.sp, color = SipherColor.Ink600)
                if (!log.seen) {
                    Spacer(Modifier.height(4.dp))
                    Text("Baru", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = SipherColor.Danger)
                }
            }
        }
    }
}