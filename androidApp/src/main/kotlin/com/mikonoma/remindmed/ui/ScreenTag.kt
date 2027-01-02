package com.mikonoma.remindmed.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId

/** Names a screen, dialog or menu for tests (docs/test-strategy.md). Maestro sees this tag, and those inside, as resource IDs. */
fun Modifier.screenTag(tag: String): Modifier = semantics { testTagsAsResourceId = true }.testTag(tag)
