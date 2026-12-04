package com.riyadmondol2006.taskfern.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.riyadmondol2006.taskfern.R

@Composable
internal fun WelcomeGuide(onUniversity: () -> Unit, onImport: () -> Unit, onSkip: () -> Unit) {
    AlertDialog(
        onDismissRequest = onSkip,
        title = { Text(stringResource(R.string.welcome_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.welcome_description))
                Button(onClick = onUniversity, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.welcome_university))
                }
                OutlinedButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.welcome_import))
                }
            }
        },
        confirmButton = { TextButton(onClick = onSkip) { Text(stringResource(R.string.welcome_skip)) } },
    )
}
