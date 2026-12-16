package home.lumos.commonroom.feature.apps

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import home.lumos.commonroom.R
import home.lumos.commonroom.app.AppEntry
import home.lumos.commonroom.core.design.AppCard
import home.lumos.commonroom.core.design.Palette
import home.lumos.commonroom.core.design.WordCard

/** Every row is centred, and a short list also sits in the middle of the wall. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppsScreen(apps: List<AppEntry>, onLaunch: (AppEntry) -> Unit, onToggleFavourite: (AppEntry) -> Unit, onTvSettings: () -> Unit, onInputs: () -> Unit) {
    val first = remember { FocusRequester() }
    LaunchedEffect(apps.isNotEmpty()) { if (apps.isNotEmpty()) first.requestFocus() }
    Box(Modifier.fillMaxSize()) {
        Image(painterResource(R.drawable.page_apps), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Column(
            Modifier.fillMaxSize().background(Palette.Ink.copy(alpha = 0.35f)).padding(top = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("All Apps", style = MaterialTheme.typography.headlineMedium, color = Palette.PaleGold)
            Text("OK opens an app. Hold OK to move it to the front, or back again.", style = MaterialTheme.typography.bodyMedium, color = Palette.Parchment.copy(alpha = 0.75f))
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                Box(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(horizontal = 40.dp, vertical = 30.dp),
                    Alignment.Center,
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(26.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        maxItemsInEachRow = 4,
                    ) {
                        apps.forEachIndexed { i, entry ->
                            // Keyed, so focus follows an app when it moves to the front.
                            key(entry.app.packageName) {
                                Column(Modifier.width(190.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    AppCard(
                                        entry.label, entry.app.banner, entry.app.icon, { onLaunch(entry) },
                                        Modifier.fillMaxWidth().then(if (i == 0) Modifier.focusRequester(first) else Modifier),
                                        onLongClick = { onToggleFavourite(entry) },
                                    )
                                    Text(
                                        if (entry.favourite) "★ ${entry.label}" else entry.label,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (entry.favourite) Palette.Gold else Palette.Parchment,
                                    )
                                }
                            }
                        }
                        listOf("TV Settings" to onTvSettings, "HDMI" to onInputs).forEach { (name, open) ->
                            Column(Modifier.width(190.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                WordCard(name, open, Modifier.fillMaxWidth())
                                Text(name, maxLines = 1, style = MaterialTheme.typography.labelMedium, color = Palette.Parchment)
                            }
                        }
                    }
                }
            }
        }
    }
}
