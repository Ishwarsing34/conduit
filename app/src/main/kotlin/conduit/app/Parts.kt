package conduit.app

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import conduit.engine.Length
import kotlin.math.min

private val shape = RoundedCornerShape(12.dp)

@Composable
fun Panel(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val body: @Composable () -> Unit = { Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp), content = content) }
    val m = modifier.fillMaxWidth()
    val color = MaterialTheme.colorScheme.surfaceContainer
    if (onClick == null) Surface(m, shape, color, content = body) else Surface(onClick, m, shape = shape, color = color, content = body)
}

@Composable
fun Heading(text: String) = Text(text, Modifier.padding(top = 8.dp).semantics { heading() }, style = MaterialTheme.typography.titleMedium)

@Composable
fun Quiet(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)

@Composable
fun Alert(text: String) = Surface(Modifier.fillMaxWidth(), shape, MaterialTheme.colorScheme.errorContainer) {
    Text(text, Modifier.padding(14.dp), MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyLarge)
}

@Composable
fun NameValue(name: String, value: String) = Row(Modifier.fillMaxWidth().semantics(true) {}, Arrangement.spacedBy(12.dp)) {
    Text(name, Modifier.weight(1f), MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
    Text(value, style = MaterialTheme.typography.titleMedium)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> Choices(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (o in options) FilterChip(o == selected, { onSelect(o) }, { Text(label(o), Modifier.padding(vertical = 10.dp)) })
    }

@Composable
fun Confirm(title: String, text: String, action: String, onDismiss: () -> Unit, onConfirm: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = { Text(text) },
    confirmButton = { TextButton({ onDismiss(); onConfirm() }) { Text(action) } },
    dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
)

/** Reads pad text. A trailing point, as in "12.", counts as 12. */
fun readLength(text: String): Length? = Length.parse(text.removeSuffix("."))

/** A measurement box. Tapping it opens the number pad instead of the phone keyboard. */
@Composable
fun MeasureBox(field: Field, text: String, active: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val invalid = text.isNotEmpty() && readLength(text) == null
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(shape).background(colors.surfaceContainer)
                .border(BorderStroke(if (active) 3.dp else 1.dp, if (active) Tape else colors.outlineVariant), shape)
                .clickable(role = Role.Button, onClickLabel = "Enter ${field.label}", onClick = onClick)
                .semantics(true) { contentDescription = "${field.label}, ${if (text.isEmpty()) "empty" else "$text inches"}. ${field.help}" }
                .heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 10.dp),
            Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(field.label, style = MaterialTheme.typography.titleMedium)
                Quiet(field.help)
            }
            Text(if (text.isEmpty()) "–" else "$text\"", style = MaterialTheme.typography.headlineMedium)
        }
        if (invalid) Text("Enter more than 0 and up to 240 inches", color = colors.error, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun PadKey(label: String, spoken: String, modifier: Modifier, strong: Boolean = false, onClick: () -> Unit) = Surface(
    onClick, modifier.heightIn(min = 52.dp).semantics { contentDescription = spoken }, shape = RoundedCornerShape(8.dp),
    color = if (strong) Tape else MaterialTheme.colorScheme.surfaceContainerHighest,
    contentColor = if (strong) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
) { Text(label, Modifier.padding(vertical = 12.dp, horizontal = 4.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLarge) }

/** Number pad with every sixteenth one tap away. Shows the value itself, because the box may be scrolled out of sight. */
@Composable
fun NumberPad(label: String, text: String, nextLabel: String, onNext: () -> Unit, onChange: (String) -> Unit) {
    val density = LocalDensity.current
    val maxHeight = with(density) { (LocalWindowInfo.current.containerSize.height * 0.68f).toDp() }
    // The keys are already large, so very large text settings enlarge them only a little.
    CompositionLocalProvider(LocalDensity provides Density(density.density, min(density.fontScale, 1.3f))) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 8.dp) {
            Column(Modifier.fillMaxWidth().heightIn(max = maxHeight).padding(8.dp), Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(
                        Modifier.weight(1f).padding(start = 8.dp).clearAndSetSemantics {
                            liveRegion = LiveRegionMode.Polite
                            contentDescription = "$label: ${if (text.isEmpty()) "empty" else "$text inches"}"
                        },
                    ) {
                        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                        Text(if (text.isEmpty()) "–" else "$text\"", style = MaterialTheme.typography.titleLarge, maxLines = 1)
                    }
                    PadKey(nextLabel, nextLabel, Modifier.widthIn(min = 112.dp), true, onNext)
                }
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp)) {
                        // Common fractions first: halves, quarters and eighths, then sixteenths.
                        for (f in PadInput.fractions.sortedBy { it.endsWith("/16") }) {
                            PadKey(f, "Fraction $f", Modifier.widthIn(min = 64.dp), text.substringAfter("-") == f) { onChange(PadInput.fraction(text, f)) }
                        }
                    }
                    for (row in listOf("123", "456", "789")) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (d in row) PadKey("$d", "$d", Modifier.weight(1f)) { onChange(PadInput.digit(text, d)) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PadKey(".", "Point", Modifier.weight(1f)) { onChange(PadInput.point(text)) }
                        PadKey("0", "0", Modifier.weight(1f)) { onChange(PadInput.digit(text, '0')) }
                        PadKey("⌫", "Delete", Modifier.weight(1f)) { onChange(PadInput.backspace(text)) }
                    }
                }
            }
        }
    }
}

/** Stops the screen turning off while someone is marking pipe. Ends when the screen is left. */
@Composable
fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

/** Opens Android's share menu. Nothing is sent until the user picks an app and sends it there. */
@Composable
fun ShareButton(text: () -> String) {
    val context = LocalContext.current
    OutlinedButton({
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text())
        context.startActivity(Intent.createChooser(send, "Share marks"))
    }) { Text("Share marks", Modifier.padding(vertical = 8.dp)) }
}
