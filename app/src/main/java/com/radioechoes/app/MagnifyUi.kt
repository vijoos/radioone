package com.radioechoes.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** The magnifier's results: tries each query on the Internet Archive in turn and says which one was used. */
@Composable
fun MagnifyScreen(queries: List<String>) {
    var at by remember(queries) { mutableIntStateOf(0) }
    val q = queries[at]
    val result by rememberLoad("magnify:$q") { ArchiveSite.search(q, 1) }
    val r = result
    val empty = r is Load.Ok && r.v.items.isEmpty()
    LaunchedEffect(q, empty) { if (empty && at < queries.lastIndex) at++ }
    Column(Modifier.fillMaxSize()) {
        Header("Search", onBack = { Nav.pop() })
        Text("Results for “$q”", Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall)
        Box(Modifier.weight(1f)) { if (!empty || at == queries.lastIndex) SearchEverywhere(q) }
    }
}
