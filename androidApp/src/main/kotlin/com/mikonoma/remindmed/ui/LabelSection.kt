package com.mikonoma.remindmed.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.meds.MedFormIntent
import com.mikonoma.remindmed.meds.MedFormState
import com.mikonoma.remindmed.meds.Scan
import com.mikonoma.remindmed.photoIntent
import java.io.File

/** Filling in the name and the note from a photo of a label. */
@Composable
fun LabelSection(state: MedFormState, onIntent: (MedFormIntent) -> Unit) {
    Column {
        if (state.isScanning) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(Modifier.size(24.dp))
                Text(stringResource(R.string.scanning_label))
            }
        } else {
            FilledTonalButton(onClick = { onIntent(MedFormIntent.ScanLabel) }, Modifier.testTag("scan-label")) {
                Icon(painterResource(R.drawable.ic_camera), contentDescription = null, Modifier.size(18.dp))
                Text(stringResource(R.string.scan_label), Modifier.padding(start = 8.dp))
            }
            Text(
                stringResource(R.string.scan_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Passing(state.scan, { it != null }) { if (it != null) ScanCard(it, onIntent) }
    }
}

/** Screen readers say it when it appears. */
@Composable
private fun ScanCard(scan: Scan, onIntent: (MedFormIntent) -> Unit) {
    Card(Modifier.fillMaxWidth().padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (scan) {
                is Scan.Done -> FromLabel(scan, onIntent)

                Scan.NothingFound -> {
                    Text(stringResource(R.string.scanned_nothing))
                    Row(Modifier.align(Alignment.End)) {
                        TextButton(onClick = { onIntent(MedFormIntent.CloseScan) }, Modifier.testTag("scan-close")) { Text(stringResource(R.string.got_it)) }
                        TextButton(onClick = {
                            onIntent(MedFormIntent.ScanLabel)
                        }, Modifier.testTag("scan-again")) { Text(stringResource(R.string.scan_again)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.FromLabel(scan: Scan.Done, onIntent: (MedFormIntent) -> Unit) {
    val (label, otherMed) = scan.label to scan.otherMed
    Text(stringResource(R.string.scanned), style = MaterialTheme.typography.titleSmall)
    if (scan.isNameFilledIn) Text(stringResource(R.string.change_name, label.med.orEmpty()))
    if (otherMed != null) Text(stringResource(R.string.scanned_other_med, otherMed))
    if (label.med == null) Text(stringResource(R.string.scanned_no_med))
    Text(stringResource(if (label.instructions == null) R.string.scanned_no_note else R.string.scanned_note))
    Row(Modifier.align(Alignment.End)) {
        if (scan.hasChanges) TextButton(onClick = { onIntent(MedFormIntent.UndoScan) }, Modifier.testTag("scan-undo")) { Text(stringResource(R.string.undo)) }
        TextButton(onClick = { onIntent(MedFormIntent.CloseScan) }, Modifier.testTag("scan-close")) { Text(stringResource(R.string.got_it)) }
    }
}

/** In the phone's camera app, or what stands in for it in the `fake` app. */
class TakePhoto : ActivityResultContracts.TakePicture() {
    override fun createIntent(context: Context, input: Uri): Intent = photoIntent(context, super.createIntent(context, input))
}

/** False if there is no camera app. */
fun ActivityResultLauncher<Uri>.takePhoto(context: Context, file: File): Boolean = try {
    launch(FileProvider.getUriForFile(context, "${context.packageName}.photos", file))
    true
} catch (_: ActivityNotFoundException) {
    Toast.makeText(context, R.string.no_camera, Toast.LENGTH_LONG).show()
    false
}
