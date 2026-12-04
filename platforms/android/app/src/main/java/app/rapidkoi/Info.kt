package app.rapidkoi

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import org.json.JSONArray
import org.json.JSONObject

/*
 * App info (PRP-090), in All apps' place: the desktop's left column and
 * App data, in its words and order, and Forget's question over it. Draws
 * only; every change goes through `send`.
 */

/** App info for `info`: ← All apps, then its facts once core has read them. */
@Composable
fun InfoPage(info: Info, pinned: Boolean, send: (Msg) -> Unit, modifier: Modifier) {
    Column(
        modifier
            .verticalScroll(rememberScrollState())
            .padding(Sizes.spaceLg),
        verticalArrangement = Arrangement.spacedBy(Sizes.spaceLg),
    ) {
        TextButton(onClick = { send(Msg.Back) }, modifier = Modifier.heightIn(min = Sizes.touch)) {
            Icon(
                painterResource(R.drawable.ic_back),
                contentDescription = null,
                tint = Colours.text,
                modifier = Modifier.size(Sizes.icon),
            )
            Spacer(Modifier.width(Sizes.spaceXs))
            Text(stringResource(R.string.all_apps), color = Colours.text, fontSize = Sizes.body)
        }
        val facts = info.facts
        if (facts == null) {
            // Being read from the disk.
            Box(Modifier.fillMaxWidth()) {
                CircularProgressIndicator(Modifier.align(Alignment.Center), color = Colours.accent)
            }
        } else {
            Facts(info.address, facts, pinned, send)
        }
    }
    val asked = info.facts
    if (info.asking && asked != null && asked.forgettable) {
        ForgetQuestion(info.address, asked.name, send)
    }
}

/** Who the app is, Open and Pin, then Publisher, Used, App data and Forget. */
@Composable
private fun Facts(address: String, f: AppFacts, pinned: Boolean, send: (Msg) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Sizes.spaceMd)) {
        // Its icon, or its letter when it has none.
        val icon = hostOf(address)?.let { LocalDecoded.current.drawings[iconKey(it)] }
        if (icon != null) {
            Box(Modifier.size(Sizes.touch)) { DrawingView(icon, cover = false) }
        } else {
            Text(f.name.take(1).uppercase(), color = Colours.text, fontSize = Sizes.title, fontWeight = FontWeight.Bold)
        }
        Column {
            Text(f.name, color = Colours.text, fontSize = Sizes.title, fontWeight = FontWeight.Bold)
            if (f.version.isNotEmpty()) Text(f.version, color = Colours.dim, fontSize = Sizes.body)
        }
    }
    if (f.description.isNotEmpty()) Text(f.description, color = Colours.text, fontSize = Sizes.body)
    Row(horizontalArrangement = Arrangement.spacedBy(Sizes.spaceSm)) {
        Action(stringResource(R.string.open), Colours.accent, Colours.onAccent) {
            hostOf(address)?.let { send(Msg.OpenApp(it)) }
        }
        Action(
            stringResource(if (pinned) R.string.unpin_from_dock else R.string.pin_to_dock),
            Colours.control,
            Colours.text,
        ) { send(Msg.InfoPin(address, !pinned)) }
    }
    Section(stringResource(R.string.publisher)) {
        for (r in f.publisher) {
            Column(Modifier.padding(Sizes.spaceMd)) {
                Text(r.label, color = Colours.dim, fontSize = Sizes.body)
                Text(r.value, color = Colours.text, fontSize = Sizes.body)
            }
        }
    }
    if (f.used.isNotEmpty()) {
        Section(stringResource(R.string.used)) { for (r in f.used) FactRow(r.label, r.value) }
    }
    if (f.data.isNotEmpty()) {
        Section(stringResource(R.string.app_data)) { FactRow(stringResource(R.string.data), f.data) }
    }
    if (f.forgettable) {
        Action(stringResource(R.string.forget_this_app), Colours.danger, Colours.onDanger, Modifier.fillMaxWidth()) {
            send(Msg.AskForget)
        }
    }
}

/** One of App info's sections: its title, dim, over its rows in a group. */
@Composable
private fun Section(title: String, rows: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Sizes.spaceXs)) {
        Text(title, color = Colours.dim, fontSize = Sizes.body)
        Column(
            Modifier
                .fillMaxWidth()
                .background(Colours.control, RoundedCornerShape(Sizes.cornerLarge)),
        ) { rows() }
    }
}

/** A fact's row: its label, and its value at the end, dim. */
@Composable
private fun FactRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Sizes.spaceMd, vertical = Sizes.spaceSm),
        horizontalArrangement = Arrangement.spacedBy(Sizes.spaceSm),
    ) {
        Text(label, color = Colours.text, fontSize = Sizes.body, modifier = Modifier.weight(1f))
        Text(value, color = Colours.dim, fontSize = Sizes.body)
    }
}

/** One of App info's buttons, in its colours, at the touch size. */
@Composable
private fun Action(label: String, fill: Color, ink: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = fill, contentColor = ink),
        shape = RoundedCornerShape(Sizes.cornerMedium),
        modifier = modifier.heightIn(min = Sizes.touch),
    ) {
        Text(label, fontSize = Sizes.body)
    }
}

/** Forget's question, over App info, in the desktop's words: Forget, or Cancel. */
@Composable
private fun ForgetQuestion(address: String, name: String, send: (Msg) -> Unit) {
    AlertDialog(
        onDismissRequest = { send(Msg.KeepApp) },
        containerColor = Colours.frame,
        title = { Text(stringResource(R.string.forget_name, name), color = Colours.text) },
        text = { Text(stringResource(R.string.forget_said), color = Colours.text, fontSize = Sizes.body) },
        confirmButton = {
            Action(stringResource(R.string.forget), Colours.danger, Colours.onDanger) { send(Msg.Forget(address)) }
        },
        dismissButton = {
            Action(stringResource(R.string.cancel), Colours.control, Colours.text) { send(Msg.KeepApp) }
        },
    )
}

/** What went wrong, at the bottom of the page, for a few seconds. */
@Composable
fun Notice(said: String, modifier: Modifier) {
    Text(
        said,
        color = Colours.text,
        fontSize = Sizes.body,
        modifier = modifier
            .padding(Sizes.spaceMd)
            .background(Colours.frame, RoundedCornerShape(Sizes.cornerLarge))
            .padding(horizontal = Sizes.spaceMd, vertical = Sizes.spaceSm),
    )
}

/** App info's facts from core's JSON (`app_info`); its `pinned` isn't read, since the shell's pins are newer. */
fun parseFacts(json: String): AppFacts {
    val o = JSONObject(json)
    return AppFacts(
        name = o.getString("name"),
        version = o.getString("version"),
        description = o.getString("description"),
        publisher = facts(o.getJSONArray("publisher")),
        used = facts(o.getJSONArray("used")),
        data = o.getString("data"),
        forgettable = o.getBoolean("forgettable"),
    )
}

private fun facts(a: JSONArray): List<Fact> = (0 until a.length()).map { i ->
    val r = a.getJSONObject(i)
    Fact(r.getString("label"), r.getString("value"))
}
