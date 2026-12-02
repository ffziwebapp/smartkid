package com.smartkid.app.ui.screens.parent

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartkid.app.SmartKidApp
import com.smartkid.app.data.repository.PinResult
import com.smartkid.app.security.PinHasher
import com.smartkid.app.ui.components.PinPad
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Gerbang PIN. Jika PIN belum dibuat, orang tua diminta membuatnya terlebih dulu. */
@Composable
fun ParentGateScreen(onBack: () -> Unit, onUnlocked: () -> Unit) {
    val container = (LocalContext.current.applicationContext as SmartKidApp).container
    val settings by container.settingsRepository.settings.collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var firstPin by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    var lockedSeconds by remember { mutableIntStateOf(0) }

    LaunchedEffect(lockedSeconds) {
        if (lockedSeconds > 0) {
            delay(1000)
            lockedSeconds -= 1
            if (lockedSeconds == 0) message = null
        }
    }

    val hasPin = settings?.hasPin ?: true
    val creating = settings != null && !hasPin

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.align(Alignment.Start)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") }
        Text("👨‍👩‍👧", fontSize = 48.sp)
        Text("Parent Mode", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(6.dp))
        Text(
            when {
                creating && firstPin == null -> "Buat PIN orang tua (4–6 angka)."
                creating -> "Ketik ulang PIN untuk konfirmasi."
                else -> "Masukkan PIN orang tua."
            },
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            when {
                lockedSeconds > 0 -> "Terlalu banyak percobaan. Coba lagi dalam $lockedSeconds detik."
                else -> message ?: " "
            },
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        PinPad(pin, onChange = { pin = it; message = null }, enabled = !checking && lockedSeconds == 0)
        Button(
            onClick = {
                if (creating) {
                    if (firstPin == null) {
                        firstPin = pin; pin = ""
                    } else if (firstPin == pin) {
                        checking = true
                        scope.launch {
                            container.settingsRepository.setPin(pin)
                            withContext(Dispatchers.Main.immediate) {
                                checking = false
                                onUnlocked()
                            }
                        }
                    } else {
                        message = "PIN tidak sama. Ulangi dari awal."
                        firstPin = null; pin = ""
                    }
                } else {
                    checking = true
                    scope.launch {
                        val r = container.settingsRepository.verifyPin(pin)
                        withContext(Dispatchers.Main.immediate) {
                            when (r) {
                                PinResult.Ok -> onUnlocked()
                                is PinResult.Wrong -> message = "PIN salah. Sisa percobaan: ${r.attemptsLeft}."
                                is PinResult.Locked -> {
                                    lockedSeconds = (((r.untilMillis - System.currentTimeMillis()) / 1000).toInt()).coerceAtLeast(1)
                                }
                            }
                            pin = ""
                            checking = false
                        }
                    }
                }
            },
            enabled = PinHasher.isValidFormat(pin) && !checking && lockedSeconds == 0,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (creating) (if (firstPin == null) "Lanjut" else "Simpan PIN") else "Buka") }
        Spacer(Modifier.height(12.dp))
        Text(
            "Lupa PIN? Hapus data aplikasi melalui Pengaturan HP → Aplikasi → SMARTKID → Penyimpanan. Semua data akan terhapus.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
