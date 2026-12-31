package cz.jirnec.imaginetosleep.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import cz.jirnec.imaginetosleep.R
import cz.jirnec.imaginetosleep.data.WordSet
import cz.jirnec.imaginetosleep.data.WordSets
import java.text.Collator
import java.util.Locale

/** Words removed from the default set, which can be brought back. */
@Composable
fun WordListScreen(
    words: Set<String>,
    language: String,
    onRestore: (String) -> Unit,
    onBack: () -> Unit,
) = SubScreen(stringResource(R.string.excluded_words), onBack) {
    item { Hint(stringResource(R.string.excluded_hint)) }
    item {
        if (words.isEmpty()) EmptyText(stringResource(R.string.empty_excluded))
        else WordChips(words, language, Icons.AutoMirrored.Rounded.Undo, R.string.restore_item, onRestore)
    }
}

@OptIn(ExperimentalLayoutApi::class)
/** A user word set: adding and removing words, import, export, renaming and deleting. */
@Composable
fun WordSetScreen(
    set: WordSet,
    language: String,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
    onImport: () -> Unit,
    onExport: () -> Unit,
    onBack: () -> Unit,
) {
    var renaming by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    SubScreen(
        set.name, onBack,
        actions = {
            IconButton({ renaming = true }) { Icon(Icons.Rounded.Edit, stringResource(R.string.rename)) }
            IconButton({ deleting = true }) { Icon(Icons.Rounded.Delete, stringResource(R.string.delete_set)) }
        },
    ) {
        item { Hint(stringResource(R.string.set_hint)) }
        item { AddWord(onAdd) }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onImport) {
                    Icon(Icons.Rounded.FileDownload, null, Modifier.padding(end = 8.dp))
                    Text(stringResource(R.string.import_file))
                }
                if (set.words.isNotEmpty()) FilledTonalButton(onExport) {
                    Icon(Icons.Rounded.FileUpload, null, Modifier.padding(end = 8.dp))
                    Text(stringResource(R.string.export_file))
                }
            }
        }
        item {
            if (set.words.isEmpty()) EmptyText(stringResource(R.string.empty_set))
            else {
                Text(
                    pluralStringResource(R.plurals.n_words, set.words.size, set.words.size),
                    Modifier.padding(top = 8.dp, bottom = 4.dp),
                    color = Muted,
                )
                WordChips(set.words, language, Icons.Rounded.Close, R.string.remove_item, onRemove)
            }
        }
    }
    if (renaming) NameDialog(R.string.rename, R.string.save, set.name, { renaming = false }) { onRename(it); renaming = false }
    if (deleting) AlertDialog(
        onDismissRequest = { deleting = false },
        text = { Text(stringResource(R.string.delete_set_confirm, set.name)) },
        confirmButton = { TextButton({ deleting = false; onDelete() }) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton({ deleting = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Asks for the name of a word set. */
@Composable
fun NameDialog(title: Int, confirm: Int, initial: String, onDismiss: () -> Unit, onDone: (String) -> Unit) {
    // The cursor starts at the end of the name.
    var field by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(initial, TextRange(initial.length))) }
    val name = field.text
    val focus = remember { FocusRequester() }
    val valid = name.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = {
            OutlinedTextField(
                field, { field = if (it.text.length <= WordSets.MAX_LENGTH) it else field },
                Modifier.fillMaxWidth().focusRequester(focus),
                label = { Text(stringResource(R.string.set_name)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions { if (valid) onDone(name.trim()) },
            )
            // The field opens with the keyboard; the dialog window may not be ready yet, which is harmless.
            LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
        },
        confirmButton = { TextButton({ onDone(name.trim()) }, enabled = valid) { Text(stringResource(confirm)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun EmptyText(text: String) = Text(text, Modifier.padding(top = 24.dp), color = Muted)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WordChips(
    words: Collection<String>,
    language: String,
    icon: ImageVector,
    action: Int,
    onClick: (String) -> Unit,
) {
    val sorted = remember(words, language) { words.sortedWith(Collator.getInstance(Locale.forLanguageTag(language))) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        sorted.forEach { word ->
            InputChip(
                selected = false,
                onClick = { onClick(word) },
                label = { Text(word) },
                trailingIcon = { Icon(icon, stringResource(action, word)) },
            )
        }
    }
}

@Composable
private fun AddWord(onAdd: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val submit = {
        val word = WordSets.clean(text)
        if (word.isNotEmpty()) onAdd(word)
        text = ""
    }
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedTextField(
            text, { text = it.take(WordSets.MAX_LENGTH) },
            Modifier.weight(1f),
            placeholder = { Text(stringResource(R.string.add_word)) },
            singleLine = true,
            shape = RoundedCornerShape(20.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions { submit() },
        )
        FilledIconButton(submit, enabled = text.isNotBlank()) {
            Icon(Icons.Rounded.Add, stringResource(R.string.add))
        }
    }
}
