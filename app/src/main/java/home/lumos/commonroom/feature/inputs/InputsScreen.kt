package home.lumos.commonroom.feature.inputs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import home.lumos.commonroom.core.design.BookHeading
import home.lumos.commonroom.core.design.BookLine
import home.lumos.commonroom.core.design.BookPage
import home.lumos.commonroom.core.design.OpenBook
import home.lumos.commonroom.core.platform.TvInput

@Composable
fun InputsScreen(inputs: List<TvInput>, onOpen: (TvInput) -> Unit, onSettings: () -> Unit) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.requestFocus() }
    OpenBook(
        left = {
            BookPage(
                "TV Inputs", null,
                if (inputs.isEmpty()) "This TV does not tell other apps about its inputs. Look for them in TV Settings."
                else "Switch to whatever is plugged into the TV: a set-top box, a game console or a disc player.",
            )
        },
        right = {
            BookHeading("Choose an Input")
            inputs.forEachIndexed { i, input ->
                BookLine(input.name, if (input.connected) "Connected" else null, { onOpen(input) }, if (i == 0) Modifier.focusRequester(first) else Modifier)
            }
            BookLine("TV Settings", null, onSettings, if (inputs.isEmpty()) Modifier.focusRequester(first) else Modifier)
        },
    )
}
