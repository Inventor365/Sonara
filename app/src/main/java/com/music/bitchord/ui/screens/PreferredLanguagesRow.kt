package com.music.bitchord.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.MusicLanguage
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.icons.SfIcons
import java.util.Locale

/** Settings, Content: the languages Home leans towards, each a chip to tap on or off. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PreferredLanguagesRow(title: String) {
    val selected by AppSettings.preferredLanguages.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxWidth()) {
        SettingsRow(
            icon = SfIcons.Language,
            title = title,
            subtitle = stringResource(R.string.preferred_music_languages_subtitle),
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(start = TEXT_INSET, end = ROW_INSET, bottom = 14.dp),
        ) {
            MusicLanguage.entries.forEach { language ->
                val on = language in selected
                val colors = MaterialTheme.colorScheme
                Text(
                    // The language's own name for itself, as the app's language list has it.
                    text = Locale.forLanguageTag(language.code).let { it.getDisplayLanguage(it) }
                        .replaceFirstChar(Char::titlecase),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (on) colors.onPrimary else colors.onSurfaceVariant,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (on) colors.primary else colors.surfaceVariant)
                        .toggleable(value = on, role = Role.Checkbox) { AppSettings.togglePreferredLanguage(language) }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                )
            }
        }
    }
}
