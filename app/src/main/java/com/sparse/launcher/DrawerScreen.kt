package com.sparse.launcher

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sparse.launcher.ui.theme.LocalSparseFont
import com.sparse.launcher.ui.theme.dimContent
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DrawerScreen(vm: LauncherViewModel) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()

    val query by vm.drawerQuery.collectAsState()
    val allApps by vm.allApps.collectAsState()
    val hiddenApps by vm.hiddenApps.collectAsState()
    val theme by vm.themeState.collectAsState()
    val usageVersion by vm.usageVersion.collectAsState()
    val focusModeEnabled by vm.focusModeEnabled.collectAsState()
    val focusBlockedApps by vm.focusBlockedApps.collectAsState()
    val notifPackages by NotificationStore.active.collectAsState()

    val apps = remember(query, allApps, hiddenApps, theme.drawerSort, usageVersion) {
        vm.filteredApps()
    }
    val calcResult = remember(query) { QuickCalc.evaluate(query) }
    var copiedCalc by remember(calcResult) { mutableStateOf(false) }

    val focusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val font = LocalSparseFont.current
    val bodySp = when (theme.bodySize) {
        "small" -> 15.sp
        "large" -> 22.sp
        else -> 18.sp
    }

    var prevQueryLen by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        vm.setDrawerQuery("")
        prevQueryLen = 0
        if (theme.drawerAutoKeyboard) {
            focusRequester.requestFocus()
        }
    }

    LaunchedEffect(copiedCalc) {
        if (copiedCalc) {
            delay(1500L)
            copiedCalc = false
        }
    }

    LaunchedEffect(query, apps, calcResult, theme.autoLaunchSingleMatch) {
        val len = query.length
        val grew = len > prevQueryLen
        prevQueryLen = len
        if (grew && theme.autoLaunchSingleMatch && query.isNotBlank() && apps.size == 1 && calcResult == null) {
            vm.setDrawerQuery("")
            prevQueryLen = 0
            vm.launchApp(apps[0])
        }
    }

    // Pull-down at top to dismiss drawer without accidental fling triggers; hide keyboard on scroll drag
    val dismissNestedScroll = remember(listState, keyboard) {
        var pullAccum = 0f
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.Drag && available.y != 0f) {
                    keyboard?.hide()
                }
                if (source == NestedScrollSource.Drag && available.y < 0f && pullAccum > 0f) {
                    pullAccum = (pullAccum + available.y).coerceAtLeast(0f)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                val atTop = listState.firstVisibleItemIndex == 0 &&
                    listState.firstVisibleItemScrollOffset == 0
                if (source == NestedScrollSource.Drag && atTop && available.y > 0f) {
                    pullAccum += available.y
                    if (pullAccum > 140f) {
                        pullAccum = 0f
                        keyboard?.hide()
                        vm.back()
                    }
                } else if (!atTop) {
                    pullAccum = 0f
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                pullAccum = 0f
                return Velocity.Zero
            }
        }
    }

    // Build A-Z index when query is blank
    val indexEntries = remember(apps, query) {
        if (query.isNotBlank() || apps.isEmpty()) {
            emptyList()
        } else {
            val map = linkedMapOf<Char, Int>()
            apps.forEachIndexed { idx, app ->
                val first = app.displayLabel.trim().firstOrNull()?.uppercaseChar() ?: '#'
                val letter = if (first in 'A'..'Z') first else '#'
                if (letter !in map) map[letter] = idx
            }
            map.entries
                .sortedBy { if (it.key == '#') '{' else it.key }
                .map { it.key to it.value }
        }
    }

    fun launchQueryAction() {
        val trimmed = query.trim()
        if (apps.isNotEmpty() && calcResult == null) {
            vm.setDrawerQuery("")
            prevQueryLen = 0
            vm.launchApp(apps.first())
        } else if (trimmed.isNotEmpty() && calcResult == null) {
            launchWebSearch(ctx, trimmed)
            vm.setDrawerQuery("")
            prevQueryLen = 0
            vm.goHome()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .padding(start = 32.dp, end = 12.dp, top = 28.dp, bottom = 16.dp),
    ) {
        BasicTextField(
            value = query,
            onValueChange = { vm.setDrawerQuery(it) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { launchQueryAction() }),
            textStyle = TextStyle(
                fontSize = bodySp,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Light,
                fontFamily = font,
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.onBackground),
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 20.dp, bottom = 8.dp)
                .focusRequester(focusRequester),
            decorationBox = { inner ->
                if (query.isEmpty()) {
                    Text(
                        text = "search apps or calculate",
                        fontSize = bodySp,
                        color = MaterialTheme.dimContent,
                        fontWeight = FontWeight.Light,
                        fontFamily = font,
                    )
                }
                inner()
            },
        )

        Spacer(Modifier.height(16.dp))

        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .nestedScroll(dismissNestedScroll),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                if (calcResult != null) {
                    item(key = "__calc__") {
                        Text(
                            text = if (copiedCalc) "= $calcResult  ·  copied" else "= $calcResult",
                            fontSize = bodySp,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Normal,
                            fontFamily = font,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    clipboard.setText(AnnotatedString(calcResult))
                                    copiedCalc = true
                                }
                                .padding(vertical = 6.dp),
                        )
                    }
                }

                items(apps, key = { it.id }) { app ->
                    val isBlocked = focusModeEnabled && app.packageName in focusBlockedApps
                    val hasNotif = app.packageName in notifPackages
                    Text(
                        text = if (hasNotif) "${app.displayLabel} ·" else app.displayLabel,
                        fontSize = bodySp,
                        color = if (isBlocked) MaterialTheme.dimContent else MaterialTheme.colorScheme.onBackground,
                        fontFamily = font,
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = {
                                    vm.setDrawerQuery("")
                                    prevQueryLen = 0
                                    vm.launchApp(app)
                                },
                                onLongClick = { vm.navigate(Screen.AppSettings(app)) },
                            )
                            .padding(vertical = 4.dp),
                    )
                }

                if (query.isNotBlank()) {
                    item(key = "__web_search__") {
                        val trimmed = query.trim()
                        Text(
                            text = "search web for \"$trimmed\" →",
                            fontSize = bodySp * 0.88f,
                            color = MaterialTheme.dimContent,
                            fontFamily = font,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    launchWebSearch(ctx, trimmed)
                                    vm.setDrawerQuery("")
                                    prevQueryLen = 0
                                    vm.goHome()
                                }
                                .padding(vertical = 6.dp),
                        )
                    }
                }
            }

            if (indexEntries.isNotEmpty()) {
                AlphabetIndexRail(
                    entries = indexEntries,
                    font = font,
                    onJump = { targetIdx ->
                        scope.launch { listState.scrollToItem(targetIdx) }
                    },
                )
            }
        }
    }
}

@Composable
private fun AlphabetIndexRail(
    entries: List<Pair<Char, Int>>,
    font: androidx.compose.ui.text.font.FontFamily,
    onJump: (Int) -> Unit,
) {
    var heightPx by remember { mutableIntStateOf(0) }
    var lastIdx by remember { mutableIntStateOf(-1) }

    fun jumpForY(y: Float) {
        if (heightPx <= 0 || entries.isEmpty()) return
        val slot = ((y / heightPx) * entries.size).toInt().coerceIn(0, entries.lastIndex)
        if (slot != lastIdx) {
            lastIdx = slot
            onJump(entries[slot].second)
        }
    }

    Column(
        modifier = Modifier
            .width(24.dp)
            .fillMaxHeight()
            .onSizeChanged { heightPx = it.height }
            .pointerInput(entries) {
                detectTapGestures { offset ->
                    lastIdx = -1
                    jumpForY(offset.y)
                }
            }
            .pointerInput(entries) {
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        lastIdx = -1
                        jumpForY(offset.y)
                    },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        jumpForY(change.position.y)
                    },
                    onDragEnd = { lastIdx = -1 },
                    onDragCancel = { lastIdx = -1 },
                )
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        entries.forEach { (letter, _) ->
            Text(
                text = letter.toString(),
                fontSize = 10.sp,
                color = MaterialTheme.dimContent,
                fontFamily = font,
            )
        }
    }
}

private fun launchWebSearch(ctx: Context, query: String) {
    val searchIntent = Intent(Intent.ACTION_WEB_SEARCH).apply {
        putExtra(SearchManager.QUERY, query)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val launched = runCatching { ctx.startActivity(searchIntent) }.isSuccess
    if (!launched) {
        val browserIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { ctx.startActivity(browserIntent) }
    }
}
