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
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import cz.jirnec.imaginetosleep.R
import java.text.Collator
import java.util.Locale

/** Vlastní slova (s přidáváním), nebo vyřazená slova (onAdd == null). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WordListScreen(
    words: Set<String>,
    language: String,
    onAdd: ((String) -> Unit)?,
    onRemove: (String) -> Unit,
    onBack: () -> Unit,
) {
    val custom = onAdd != null
    val sorted = words.sortedWith(Collator.getInstance(Locale.forLanguageTag(language)))
    SubScreen(stringResource(if (custom) R.string.custom_words else R.string.excluded_words), onBack) {
        item { Hint(stringResource(if (custom) R.string.custom_hint else R.string.excluded_hint)) }
        if (onAdd != null) item { AddWord(onAdd) }
        item {
            if (sorted.isEmpty()) {
                Text(
                    stringResource(if (custom) R.string.empty_custom else R.string.empty_excluded),
                    Modifier.padding(top = 24.dp),
                    color = Muted,
                )
            } else FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                sorted.forEach { word ->
                    val action = stringResource(if (custom) R.string.remove_item else R.string.restore_item, word)
                    InputChip(
                        selected = false,
                        onClick = { onRemove(word) },
                        label = { Text(word) },
                        trailingIcon = {
                            Icon(if (custom) Icons.Rounded.Close else Icons.AutoMirrored.Rounded.Undo, action)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun AddWord(onAdd: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val submit = {
        val word = text.trim().replace(Regex("\\s+"), " ")
        if (word.isNotEmpty()) onAdd(word)
        text = ""
    }
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedTextField(
            text, { text = it.take(40) },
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
