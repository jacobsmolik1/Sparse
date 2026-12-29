package com.sparse.launcher

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sparse.launcher.ui.theme.LocalSparseFont
import com.sparse.launcher.ui.theme.dimContent

@Composable
fun HiddenAppsScreen(vm: LauncherViewModel) {
    val font = LocalSparseFont.current
    val allApps by vm.allApps.collectAsState()
    val hiddenPkgs by vm.hiddenApps.collectAsState()
    var query by remember { mutableStateOf("") }

    val hiddenList = remember(allApps, hiddenPkgs) {
        allApps.filter { it.packageName in hiddenPkgs }
    }
    val visibleToHide = remember(allApps, hiddenPkgs, query) {
        val q = query.trim().lowercase()
        allApps
            .filter { it.packageName !in hiddenPkgs }
            .filter { q.isBlank() || it.displayLabel.lowercase().contains(q) }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 32.dp),
        contentPadding = PaddingValues(top = 40.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "__header__") {
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Text(
                    text = "hidden apps",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Light,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontFamily = font,
                )
                if (hiddenList.isEmpty()) {
                    Text(
                        text = "no hidden apps",
                        fontSize = 15.sp,
                        color = MaterialTheme.dimContent,
                        fontFamily = font,
                    )
                } else {
                    Text(
                        text = "hidden",
                        fontSize = 12.sp,
                        color = MaterialTheme.dimContent,
                        letterSpacing = 1.sp,
                        fontFamily = font,
                    )
                }
            }
        }

        items(hiddenList, key = { "hidden_${it.id}" }) { app ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = app.displayLabel,
                    fontSize = 17.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontFamily = font,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { vm.unhideApp(app.packageName) }) {
                    Text(
                        text = "show",
                        fontSize = 14.sp,
                        color = MaterialTheme.dimContent,
                        fontFamily = font,
                    )
                }
            }
        }

        item(key = "__hide_header__") {
            Column(modifier = Modifier.padding(top = 16.dp)) {
                Text(
                    text = "hide app",
                    fontSize = 12.sp,
                    color = MaterialTheme.dimContent,
                    letterSpacing = 1.sp,
                    fontFamily = font,
                )
                Spacer(Modifier.height(10.dp))
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontFamily = font,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.onBackground),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                    decorationBox = { inner ->
                        if (query.isEmpty()) {
                            Text(
                                text = "search…",
                                fontSize = 16.sp,
                                color = MaterialTheme.dimContent,
                                fontFamily = font,
                            )
                        }
                        inner()
                    },
                )
            }
        }

        items(visibleToHide, key = { "hide_${it.id}" }) { app ->
            Text(
                text = app.displayLabel,
                fontSize = 16.sp,
                color = MaterialTheme.dimContent,
                fontFamily = font,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        vm.hideApp(app.packageName)
                        query = ""
                    }
                    .padding(vertical = 2.dp),
            )
        }

        item(key = "__done__") {
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = { vm.back() }, contentPadding = PaddingValues(0.dp)) {
                Text(
                    text = "done",
                    color = MaterialTheme.dimContent,
                    fontFamily = font,
                )
            }
        }
    }
}
