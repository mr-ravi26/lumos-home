package home.lumos.commonroom.core.design

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import home.lumos.commonroom.R

/** The supplied open book. The right page holds the list and keeps the D-pad inside it; Back always closes it. */
@Composable
fun OpenBook(left: @Composable ColumnScope.() -> Unit, right: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Palette.Ink)) {
        Image(painterResource(R.drawable.page_spellbook), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        // These margins are the edges of the two pages in page_spellbook.
        Row(Modifier.fillMaxSize().padding(start = 168.dp, end = 160.dp, top = 58.dp, bottom = 56.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight().padding(end = 26.dp), Arrangement.Center, Alignment.CenterHorizontally, left)
            Column(
                Modifier.weight(1f).fillMaxHeight().padding(start = 26.dp).focusProperties { onExit = { cancelFocusChange() } }.focusGroup(),
                Arrangement.Center, content = right,
            )
        }
    }
}

/** What the left page says about the line chosen on the right. */
@Composable
fun ColumnScope.BookPage(title: String, standardName: String?, text: String?) {
    Crest(Modifier.height(128.dp))
    Text(scripted(title), style = TextStyle(fontFamily = Type.Script, fontSize = 36.sp, lineHeight = 44.sp, textAlign = TextAlign.Center), color = Palette.Chestnut)
    if (standardName != null) Text(standardName, style = TextStyle(fontFamily = Type.Caps, fontSize = 19.sp, textAlign = TextAlign.Center), color = Palette.InkBrown)
    Flourish(Modifier.padding(vertical = 10.dp).width(180.dp), Palette.InkBrown)
    if (text != null) {
        Text(
            text, style = TextStyle(fontFamily = Type.Pen, fontSize = 18.sp, lineHeight = 25.sp, textAlign = TextAlign.Center),
            color = Palette.InkBrown,
        )
    }
}

@Composable
fun BookHeading(text: String) = Text(
    text, Modifier.fillMaxWidth().padding(bottom = 8.dp),
    style = TextStyle(fontFamily = Type.Caps, fontSize = 21.sp, textAlign = TextAlign.Center), color = Palette.InkBrown,
)

/** One line of the index, marked by a wax seal when chosen. [note] sits at the right-hand edge. With [onTurn], left and right change the value. */
@Composable
fun BookLine(label: String, note: String?, onClick: () -> Unit, modifier: Modifier = Modifier, height: Dp = 38.dp, onFocus: () -> Unit = {}, onTurn: ((Int) -> Unit)? = null) {
    var focused by remember { mutableStateOf(false) }
    val source = remember { MutableInteractionSource() }
    val ink = if (focused) Palette.Chestnut else Palette.InkBrown
    Row(
        modifier.wandTarget().fillMaxWidth().height(height).onFocusChanged { focused = it.isFocused; if (it.isFocused) onFocus() }
            .then(
                if (onTurn == null) Modifier else Modifier.onKeyEvent {
                    val way = when (it.key) { Key.DirectionLeft -> -1; Key.DirectionRight -> 1; else -> 0 }
                    if (way != 0 && it.type == KeyEventType.KeyDown) onTurn(way)
                    way != 0
                },
            )
            .clickable(source, null, role = Role.Button, onClick = onClick)
            .background(Brush.horizontalGradient(listOf(Palette.Bronze.copy(alpha = if (focused) 0.38f else 0f), Color.Transparent))),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(40.dp), Alignment.Center) {
            if (focused) Image(painterResource(R.drawable.wax_seal), null, Modifier.size(32.dp))
        }
        Text(label, style = TextStyle(fontFamily = Type.Pen, fontSize = 20.sp), color = ink, maxLines = 1)
        if (note != null) {
            Text(
                note, Modifier.weight(1f).padding(start = 8.dp, end = 4.dp),
                style = TextStyle(fontFamily = Type.Pen, fontSize = 14.sp, textAlign = TextAlign.End),
                color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A line to write on. */
@Composable
fun BookField(value: String, onChange: (String) -> Unit, hint: String, action: ImeAction = ImeAction.Done, onDone: () -> Unit = {}) {
    var focused by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val ink = TextStyle(fontFamily = Type.Pen, fontSize = 20.sp, color = Palette.InkBrown)
    val done = { onDone(); if (action == ImeAction.Done) focus.moveFocus(FocusDirection.Down) }
    BasicTextField(
        value, onChange,
        Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }
            // A text field keeps the arrows for its cursor, so up and down have to be told to leave.
            .onPreviewKeyEvent { e ->
                val way = when (e.key) { Key.DirectionDown -> FocusDirection.Down; Key.DirectionUp -> FocusDirection.Up; else -> null }
                if (way != null && e.type == KeyEventType.KeyDown) focus.moveFocus(way)
                way != null
            }
            .border(if (focused) 2.dp else 1.dp, if (focused) Palette.Chestnut else Palette.InkBrown.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
            .padding(horizontal = 12.dp, vertical = 5.dp),
        textStyle = ink, singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = action), keyboardActions = KeyboardActions(onDone = { done() }, onSearch = { done() }),
        decorationBox = { field -> if (value.isEmpty()) Text(hint, style = ink.copy(fontStyle = FontStyle.Italic), color = Palette.InkBrown.copy(alpha = 0.75f)); field() },
    )
}
