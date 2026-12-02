package com.craftflowtechnologies.meetingmind.feature.learn.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.craftflowtechnologies.meetingmind.core.ui.mm.PrimaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.SecondaryButton
import com.craftflowtechnologies.meetingmind.feature.learn.StudyTheme
import com.craftflowtechnologies.meetingmind.ui.theme.MM

/**
 * A bottom sheet with one text field, to rename something in Learning (a course or a lecture).
 * [onSave] gets the trimmed name; Save is disabled while the name is blank.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RenameSheet(
    title: String,
    label: String,
    initial: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by rememberSaveable { mutableStateOf(initial) }
    val clean = text.trim()

    StudyTheme {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MM.colors.surfaceRaised,
            shape = MM.radius.sheet,
            modifier = Modifier.testTag("learning_rename_sheet")
        ) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = MM.space.l).padding(bottom = MM.space.xl),
                verticalArrangement = Arrangement.spacedBy(MM.space.s)
            ) {
                Text(
                    title,
                    style = MM.type.title,
                    color = MM.colors.ink,
                    modifier = Modifier.semantics { heading() }
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(label) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("learning_rename_field")
                )
                PrimaryButton(
                    text = "Save",
                    onClick = { onSave(clean) },
                    enabled = clean.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().testTag("learning_rename_save")
                )
                SecondaryButton(
                    text = "Cancel",
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().testTag("learning_rename_cancel")
                )
            }
        }
    }
}
