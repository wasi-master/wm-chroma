package com.wasimaster.wmchroma.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.ui.common.EmptyNote
import com.wasimaster.wmchroma.ui.common.TabScaffold

@Composable
fun LibraryScreen(open: (String) -> Unit) {
    TabScaffold(title = stringResource(R.string.tab_library), open = open) {
        EmptyNote(stringResource(R.string.soon))
    }
}
