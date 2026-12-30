package dev.nyxoraz.ui

import dev.nyxoraz.branding.NyxorazBranding

/**
 * Settings descriptor model for the custom Nyxoraz settings section.
 * Designed to plug into Microcord's existing settings screen alongside
 * upstream Discord client preferences.
 */
data class SettingsItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val route: String,
)

object NyxorazSettings {
    val items: List<SettingsItem> = listOf(
        SettingsItem(
            id = "audio_studio",
            title = "Nyxoraz Audio Studio",
            subtitle = "Real-time mic EQ, compressor, gate, noise suppression & limiter",
            route = "nyxoraz://audio_studio",
        ),
        SettingsItem(
            id = "appearance",
            title = "Appearance & Purple Accents",
            subtitle = "Deep black theme and Nyxoraz visual density",
            route = "nyxoraz://appearance",
        ),
        SettingsItem(
            id = "data_isolation",
            title = "App Data & Package",
            subtitle = "Independent storage (${NyxorazBranding.APPLICATION_ID})",
            route = "nyxoraz://about",
        ),
        SettingsItem(
            id = "attribution",
            title = "Licenses & Attribution",
            subtitle = "Built on ${NyxorazBranding.UPSTREAM_NAME} (${NyxorazBranding.LICENSE_NAME})",
            route = "nyxoraz://licenses",
        ),
    )
}
