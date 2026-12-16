package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AsciiRenderPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.visualPrefsDataStore by preferencesDataStore(name = "glyphwilds_visual_prefs")

enum class AdvisorPersona(val label: String, val roleTitle: String, val desc: String) {
    UNIFIED_ORACLE("Unified Prism Oracle", "All-in-One Synthesis", "Blends lore, combat math, and creature insight"),
    ARCHIVIST_VAELEN("Archivist Vaelen", "Lore & Forge Sage", "Recipes, FF7 crystal math & Morrowind enchanting"),
    TACTICIAN_KORR("Tactician Korr", "Combat & Threat Analyst", "Live damage odds, elemental counters & trap warnings"),
    BEAST_SPEAKER_LYRA("Beast-Speaker Lyra", "Resonance & Companion Guide", "Taming percentages, bond growth & crystal evolutions")
}

enum class AiFeedVerbosity(val label: String, val desc: String) {
    BLENDED("Blended Lore + Math", "Immersive persona insights paired with exact stats"),
    TELEMETRY("Compact Telemetry", "Crisp numbers, multipliers, and intent tags"),
    ON_DEMAND("On-Demand Only", "Quiet HUD log; consult via Oracle button & badges")
}

enum class CompanionAutonomy(val label: String, val desc: String) {
    SMART_ASSIST("Smart Auto-Assist", "Companions exploit weaknesses & heal wounded allies"),
    TACTICAL_STANCE("Tactical Stance AI", "Follows strict Guard, Aggressive, Support, or Hold orders"),
    MANUAL("Manual Focus", "Only acts when directly commanded")
}

enum class VoidloopVoice(val label: String, val desc: String) {
    TACTICAL_CPU("ASTRID-7 Tactical CPU", "Precise DPS, synergy, and hazard telemetry"),
    SALVAGE_ACE("ASTRID-7 Salvage Ace", "Bold pilot banter with shard & bounty tips"),
    CHRONO_SCIENTIST("ASTRID-7 Chrono-Lab", "Time-loop geometry and phase-resonance analysis")
}

data class VisualSettings(
    val asciiPreset: AsciiRenderPreset = AsciiRenderPreset.GLOWING_TERMINAL,
    val mapZoom: Float = 1.0f,
    val leftHandedDpad: Boolean = false,
    val fastAnimations: Boolean = false,
    val advisorPersona: AdvisorPersona = AdvisorPersona.UNIFIED_ORACLE,
    val aiFeedVerbosity: AiFeedVerbosity = AiFeedVerbosity.BLENDED,
    val companionAutonomy: CompanionAutonomy = CompanionAutonomy.SMART_ASSIST,
    val voidloopVoice: VoidloopVoice = VoidloopVoice.TACTICAL_CPU
)

class VisualPreferencesRepository(private val context: Context) {
    private object Keys {
        val ASCII_PRESET = stringPreferencesKey("ascii_preset")
        val MAP_ZOOM = floatPreferencesKey("map_zoom")
        val LEFT_HANDED_DPAD = booleanPreferencesKey("left_handed_dpad")
        val FAST_ANIMATIONS = booleanPreferencesKey("fast_animations")
        val ADVISOR_PERSONA = stringPreferencesKey("advisor_persona")
        val AI_FEED_VERBOSITY = stringPreferencesKey("ai_feed_verbosity")
        val COMPANION_AUTONOMY = stringPreferencesKey("companion_autonomy")
        val VOIDLOOP_VOICE = stringPreferencesKey("voidloop_voice")
    }

    val settingsFlow: Flow<VisualSettings> = context.visualPrefsDataStore.data.map { prefs ->
        val preset = AsciiRenderPreset.entries.firstOrNull { it.name == prefs[Keys.ASCII_PRESET] }
            ?: AsciiRenderPreset.GLOWING_TERMINAL
        val persona = AdvisorPersona.entries.firstOrNull { it.name == prefs[Keys.ADVISOR_PERSONA] }
            ?: AdvisorPersona.UNIFIED_ORACLE
        val verbosity = AiFeedVerbosity.entries.firstOrNull { it.name == prefs[Keys.AI_FEED_VERBOSITY] }
            ?: AiFeedVerbosity.BLENDED
        val autonomy = CompanionAutonomy.entries.firstOrNull { it.name == prefs[Keys.COMPANION_AUTONOMY] }
            ?: CompanionAutonomy.SMART_ASSIST
        val voice = VoidloopVoice.entries.firstOrNull { it.name == prefs[Keys.VOIDLOOP_VOICE] }
            ?: VoidloopVoice.TACTICAL_CPU

        VisualSettings(
            asciiPreset = preset,
            mapZoom = (prefs[Keys.MAP_ZOOM] ?: 1.0f).coerceIn(0.7f, 1.8f),
            leftHandedDpad = prefs[Keys.LEFT_HANDED_DPAD] ?: false,
            fastAnimations = prefs[Keys.FAST_ANIMATIONS] ?: false,
            advisorPersona = persona,
            aiFeedVerbosity = verbosity,
            companionAutonomy = autonomy,
            voidloopVoice = voice
        )
    }

    suspend fun setAsciiPreset(preset: AsciiRenderPreset) {
        context.visualPrefsDataStore.edit { it[Keys.ASCII_PRESET] = preset.name }
    }

    suspend fun setMapZoom(zoom: Float) {
        context.visualPrefsDataStore.edit { it[Keys.MAP_ZOOM] = zoom.coerceIn(0.7f, 1.8f) }
    }

    suspend fun setLeftHandedDpad(leftHanded: Boolean) {
        context.visualPrefsDataStore.edit { it[Keys.LEFT_HANDED_DPAD] = leftHanded }
    }

    suspend fun setFastAnimations(fast: Boolean) {
        context.visualPrefsDataStore.edit { it[Keys.FAST_ANIMATIONS] = fast }
    }

    suspend fun setAdvisorPersona(persona: AdvisorPersona) {
        context.visualPrefsDataStore.edit { it[Keys.ADVISOR_PERSONA] = persona.name }
    }

    suspend fun setAiFeedVerbosity(verbosity: AiFeedVerbosity) {
        context.visualPrefsDataStore.edit { it[Keys.AI_FEED_VERBOSITY] = verbosity.name }
    }

    suspend fun setCompanionAutonomy(autonomy: CompanionAutonomy) {
        context.visualPrefsDataStore.edit { it[Keys.COMPANION_AUTONOMY] = autonomy.name }
    }

    suspend fun setVoidloopVoice(voice: VoidloopVoice) {
        context.visualPrefsDataStore.edit { it[Keys.VOIDLOOP_VOICE] = voice.name }
    }
}
