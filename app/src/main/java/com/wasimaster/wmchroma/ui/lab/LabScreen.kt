package com.wasimaster.wmchroma.ui.lab

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.ui.common.EmptyNote
import com.wasimaster.wmchroma.ui.common.TabScaffold

@Composable
fun LabScreen(open: (String) -> Unit) {
    TabScaffold(title = stringResource(R.string.tab_lab), open = open) {
        EmptyNote(stringResource(R.string.soon))
    }
}
