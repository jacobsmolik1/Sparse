package com.sparse.launcher

import androidx.compose.foundation.layout.*
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sparse.launcher.ui.theme.LocalSparseFont
import com.sparse.launcher.ui.theme.dimContent
import kotlin.math.ceil
import kotlinx.coroutines.delay

@Composable
fun GateScreen(vm: LauncherViewModel, app: AppInfo, reason: GateReason = GateReason.Mindful) {
    val font = LocalSparseFont.current
    val theme by vm.themeState.collectAsState()

    when (reason) {
        GateReason.Mindful -> MindfulGate(vm, app, theme.mindfulDelaySec.coerceIn(1, 30), font)
        GateReason.LimitReached -> LimitReachedGate(vm, app, font)
        GateReason.FocusBlock -> FocusBlockGate(vm, app, font)
    }
}

@Composable
private fun MindfulGate(
    vm: LauncherViewModel,
    app: AppInfo,
    delaySec: Int,
    font: androidx.compose.ui.text.font.FontFamily,
) {
    val totalMs = delaySec * 1000L
    var elapsedMs by remember(app.packageName, delaySec) { mutableLongStateOf(0L) }
    val opensToday = remember(app.packageName) { vm.usage.getOpensToday(app.packageName) }
    val progress = (elapsedMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
    val secondsLeft = ceil((totalMs - elapsedMs) / 1000.0).toInt().coerceAtLeast(0)

    LaunchedEffect(app.packageName, delaySec) {
        val start = System.currentTimeMillis()
        while (true) {
            val nowElapsed = System.currentTimeMillis() - start
            if (nowElapsed >= totalMs) {
                elapsedMs = totalMs
                vm.doLaunch(app)
                break
            }
            elapsedMs = nowElapsed
            delay(50L)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(48.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = app.displayLabel,
            fontSize = 24.sp,
            fontWeight = FontWeight.Light,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            fontFamily = font,
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = "take a breath",
            fontSize = 14.sp,
            color = MaterialTheme.dimContent,
            fontFamily = font,
        )

        if (opensToday > 0) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "opened $opensToday times today",
                fontSize = 13.sp,
                color = MaterialTheme.dimContent,
                fontFamily = font,
            )
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = "opening in $secondsLeft…",
            fontSize = 14.sp,
            color = MaterialTheme.dimContent,
            fontFamily = font,
        )

        Spacer(Modifier.height(32.dp))

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.onBackground,
            trackColor = MaterialTheme.dimContent.copy(alpha = 0.2f),
        )

        Spacer(Modifier.height(40.dp))

        TextButton(onClick = { vm.goHome() }) {
            Text(
                text = "go back",
                fontSize = 14.sp,
                color = MaterialTheme.dimContent,
                fontFamily = font,
            )
        }
    }
}

@Composable
private fun LimitReachedGate(
    vm: LauncherViewModel,
    app: AppInfo,
    font: androidx.compose.ui.text.font.FontFamily,
) {
    val opensToday = remember(app.packageName) { vm.usage.getOpensToday(app.packageName) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(48.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = app.displayLabel,
            fontSize = 24.sp,
            fontWeight = FontWeight.Light,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            fontFamily = font,
        )

        Spacer(Modifier.height(12.dp))

        Text(
            text = "daily limit reached",
            fontSize = 16.sp,
            color = MaterialTheme.dimContent,
            fontFamily = font,
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = "opened $opensToday times today",
            fontSize = 14.sp,
            color = MaterialTheme.dimContent,
            fontFamily = font,
        )

        Spacer(Modifier.height(40.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            TextButton(onClick = { vm.goHome() }) {
                Text(
                    text = "go back",
                    fontSize = 14.sp,
                    color = MaterialTheme.dimContent,
                    fontFamily = font,
                )
            }
            TextButton(onClick = { vm.doLaunch(app) }) {
                Text(
                    text = "open anyway",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontFamily = font,
                )
            }
        }
    }
}

@Composable
private fun FocusBlockGate(
    vm: LauncherViewModel,
    app: AppInfo,
    font: androidx.compose.ui.text.font.FontFamily,
) {
    val focusEndTimeMs by vm.focusEndTimeMs.collectAsState()
    var emergencyCounting by remember { mutableStateOf(false) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    val emergencyTotalMs = 5_000L
    val remainingMin = remember(focusEndTimeMs) {
        if (focusEndTimeMs > 0L) {
            val ms = focusEndTimeMs - System.currentTimeMillis()
            if (ms > 0L) ceil(ms / 60_000.0).toInt().coerceAtLeast(1) else null
        } else null
    }

    LaunchedEffect(emergencyCounting) {
        if (!emergencyCounting) {
            elapsedMs = 0L
            return@LaunchedEffect
        }
        val start = System.currentTimeMillis()
        while (emergencyCounting) {
            val nowElapsed = System.currentTimeMillis() - start
            if (nowElapsed >= emergencyTotalMs) {
                elapsedMs = emergencyTotalMs
                vm.doLaunch(app)
                break
            }
            elapsedMs = nowElapsed
            delay(50L)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(48.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = app.displayLabel,
            fontSize = 24.sp,
            fontWeight = FontWeight.Light,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            fontFamily = font,
        )

        Spacer(Modifier.height(12.dp))

        Text(
            text = if (remainingMin != null) {
                "focus mode is on  ·  ${remainingMin}m left"
            } else {
                "focus mode is on"
            },
            fontSize = 16.sp,
            color = MaterialTheme.dimContent,
            textAlign = TextAlign.Center,
            fontFamily = font,
        )

        if (emergencyCounting) {
            val secondsLeft = ceil((emergencyTotalMs - elapsedMs) / 1000.0).toInt().coerceAtLeast(0)
            Spacer(Modifier.height(20.dp))
            Text(
                text = "opening in $secondsLeft…",
                fontSize = 14.sp,
                color = MaterialTheme.dimContent,
                fontFamily = font,
            )
            Spacer(Modifier.height(16.dp))
            LinearProgressIndicator(
                progress = { (elapsedMs.toFloat() / emergencyTotalMs.toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.onBackground,
                trackColor = MaterialTheme.dimContent.copy(alpha = 0.2f),
            )
        }

        Spacer(Modifier.height(40.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            TextButton(onClick = { vm.goHome() }) {
                Text(
                    text = "go back",
                    fontSize = 14.sp,
                    color = MaterialTheme.dimContent,
                    fontFamily = font,
                )
            }
            if (!emergencyCounting) {
                TextButton(onClick = { emergencyCounting = true }) {
                    Text(
                        text = "5s emergency open",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontFamily = font,
                    )
                }
            }
        }
    }
}
