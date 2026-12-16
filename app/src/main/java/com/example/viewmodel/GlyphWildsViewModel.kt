package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AdvisorPersona
import com.example.data.local.AiFeedVerbosity
import com.example.data.local.CodexEntryEntity
import com.example.data.local.CompanionAutonomy
import com.example.data.local.GameRepository
import com.example.data.local.GlyphWildsDatabase
import com.example.data.local.HallOfLegendsEntity
import com.example.data.local.VisualPreferencesRepository
import com.example.data.local.VisualSettings
import com.example.data.local.VoidloopVoice
import com.example.data.local.WorldSaveEntity
import com.example.domain.glyphwilds.ChunkData
import com.example.domain.glyphwilds.CombatAndTurnEngine
import com.example.domain.glyphwilds.CraftingAndCrystals
import com.example.domain.glyphwilds.EnchantTrigger
import com.example.domain.glyphwilds.FovAndLighting
import com.example.domain.glyphwilds.GlyphOracleEngine
import com.example.domain.glyphwilds.HeroDraft
import com.example.domain.glyphwilds.MonsterEntity
import com.example.domain.glyphwilds.OracleAlertBadge
import com.example.domain.glyphwilds.OracleBriefing
import com.example.domain.glyphwilds.ProceduralGen
import com.example.domain.glyphwilds.QuestRewardType
import com.example.domain.glyphwilds.WorldConfig
import com.example.domain.glyphwilds.WorldInitializer
import com.example.domain.glyphwilds.WorldState
import com.example.ui.theme.AsciiRenderPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class GlyphSheetTab(val label: String) {
    INVENTORY("Pack & Gear"),
    CHARACTER("Hero & Skills"),
    CRYSTALS("Crystals & Enchant"),
    FORGE("Forge & Brew"),
    CREATURES("Creatures"),
    QUESTS("Quests")
}

class GlyphWildsViewModel(application: Application) : AndroidViewModel(application) {
    private val db = GlyphWildsDatabase.getInstance(application)
    private val repo = GameRepository(db.glyphWildsDao(), db.sideGamesDao())
    private val prefsRepo = VisualPreferencesRepository(application)

    val savedWorlds: StateFlow<List<WorldSaveEntity>> = repo.allWorlds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val hallOfLegends: StateFlow<List<HallOfLegendsEntity>> = repo.hallOfLegends
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val codexEntries: StateFlow<List<CodexEntryEntity>> = repo.codexEntries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val visualSettings: StateFlow<VisualSettings> = prefsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), VisualSettings())

    private val _worldState = MutableStateFlow<WorldState?>(null)
    val worldState: StateFlow<WorldState?> = _worldState.asStateFlow()

    private val _loadedChunks = MutableStateFlow<Map<Pair<Int, Int>, ChunkData>>(emptyMap())
    val loadedChunks: StateFlow<Map<Pair<Int, Int>, ChunkData>> = _loadedChunks.asStateFlow()

    private val _activeSheet = MutableStateFlow<GlyphSheetTab?>(null)
    val activeSheet: StateFlow<GlyphSheetTab?> = _activeSheet.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _isOracleOpen = MutableStateFlow(false)
    val isOracleOpen: StateFlow<Boolean> = _isOracleOpen.asStateFlow()

    private val _oracleTopic = MutableStateFlow("SITUATION")
    val oracleTopic: StateFlow<String> = _oracleTopic.asStateFlow()

    private val _oracleQueryAnswer = MutableStateFlow<String?>(null)
    val oracleQueryAnswer: StateFlow<String?> = _oracleQueryAnswer.asStateFlow()

    val oracleAlerts: StateFlow<List<OracleAlertBadge>> =
        combine(_worldState, _loadedChunks) { state, chunks ->
            if (state != null) GlyphOracleEngine.computeHudAlerts(state, chunks) else emptyList()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val oracleBriefing: StateFlow<OracleBriefing?> =
        combine(_worldState, _loadedChunks, visualSettings, _oracleTopic) { state, chunks, vis, topic ->
            if (state != null) {
                GlyphOracleEngine.buildBriefing(state, chunks, vis.advisorPersona, vis.aiFeedVerbosity, topic)
            } else null
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val mutableChunks = mutableMapOf<Pair<Int, Int>, ChunkData>()

    fun setAsciiPreset(preset: AsciiRenderPreset) {
        viewModelScope.launch { prefsRepo.setAsciiPreset(preset) }
    }

    fun setMapZoom(zoom: Float) {
        viewModelScope.launch { prefsRepo.setMapZoom(zoom) }
    }

    fun setLeftHandedDpad(left: Boolean) {
        viewModelScope.launch { prefsRepo.setLeftHandedDpad(left) }
    }

    fun setAdvisorPersona(persona: AdvisorPersona) {
        viewModelScope.launch { prefsRepo.setAdvisorPersona(persona) }
    }

    fun setAiFeedVerbosity(verbosity: AiFeedVerbosity) {
        viewModelScope.launch { prefsRepo.setAiFeedVerbosity(verbosity) }
    }

    fun setCompanionAutonomy(autonomy: CompanionAutonomy) {
        viewModelScope.launch { prefsRepo.setCompanionAutonomy(autonomy) }
    }

    fun setVoidloopVoice(voice: VoidloopVoice) {
        viewModelScope.launch { prefsRepo.setVoidloopVoice(voice) }
    }

    fun openOracle(topic: String = "SITUATION") {
        if (topic == "QUESTS") {
            _activeSheet.value = GlyphSheetTab.QUESTS
            return
        }
        _oracleTopic.value = topic
        _isOracleOpen.value = true
    }

    fun closeOracle() {
        _isOracleOpen.value = false
    }

    fun selectOracleTopic(topic: String) {
        _oracleTopic.value = topic
    }

    fun askOracle(query: String) {
        val state = _worldState.value ?: return
        _oracleQueryAnswer.value = GlyphOracleEngine.answerOfflineQuery(state, query, visualSettings.value.advisorPersona)
    }

    fun openSheet(tab: GlyphSheetTab?) {
        _activeSheet.value = tab
    }

    fun dismissBanner() {
        _bannerMessage.value = null
    }

    fun startNewWorld(config: WorldConfig, drafts: List<HeroDraft>, onReady: () -> Unit) {
        viewModelScope.launch(Dispatchers.Default) {
            val (state, chunks) = WorldInitializer.createNewWorld(config, drafts)
            mutableChunks.clear()
            mutableChunks.putAll(chunks)
            _loadedChunks.value = mutableChunks.toMap()
            _worldState.value = state
            repo.saveWorldState(state, mutableChunks, zoneIdFor(state.currentDepth))
            launch(Dispatchers.Main) { onReady() }
        }
    }

    fun loadSavedWorld(worldId: String, onReady: () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val state = repo.loadWorldState(worldId) ?: return@launch
            val savedChunks = repo.loadZoneChunks(worldId, zoneIdFor(state.currentDepth))
            mutableChunks.clear()
            if (savedChunks.isNotEmpty()) {
                mutableChunks.putAll(savedChunks)
            } else if (state.currentDepth > 0) {
                val floor = ProceduralGen.generateDungeonFloor(state.config, state.currentDepth)
                mutableChunks.putAll(floor.chunks)
            }
            CombatAndTurnEngine.ensureChunksAround(state.config, mutableChunks, state.currentDepth, state.playerX, state.playerY)
            FovAndLighting.updateVisibility(mutableChunks, state.playerX, state.playerY, FovAndLighting.calculateLightRadius(state))
            _loadedChunks.value = mutableChunks.toMap()
            _worldState.value = state
            launch(Dispatchers.Main) { onReady() }
        }
    }

    fun deleteWorld(worldId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.deleteWorldAndChunks(worldId)
            if (_worldState.value?.config?.worldId == worldId) {
                _worldState.value = null
            }
        }
    }

    fun moveOrAct(dx: Int, dy: Int) {
        val state = _worldState.value ?: return
        val vis = visualSettings.value
        applyTurnOutcome(CombatAndTurnEngine.stepOrAct(state, mutableChunks, dx, dy, vis.companionAutonomy, vis.aiFeedVerbosity))
    }

    fun mineAdjacent() {
        val state = _worldState.value ?: return
        val vis = visualSettings.value
        applyTurnOutcome(CombatAndTurnEngine.mineAdjacentOrHere(state, mutableChunks, vis.companionAutonomy, vis.aiFeedVerbosity))
    }

    fun interactTile() {
        val state = _worldState.value ?: return
        applyTurnOutcome(CombatAndTurnEngine.interactCurrentTile(state, mutableChunks))
    }

    fun tameAdjacent() {
        val state = _worldState.value ?: return
        val vis = visualSettings.value
        applyTurnOutcome(CombatAndTurnEngine.tameAdjacentOnGrid(state, mutableChunks, vis.companionAutonomy, vis.aiFeedVerbosity))
    }

    fun castCrystal(crystalId: String) {
        val state = _worldState.value ?: return
        val vis = visualSettings.value
        applyTurnOutcome(CombatAndTurnEngine.castCrystalSpellOnGrid(state, mutableChunks, crystalId, vis.companionAutonomy, vis.aiFeedVerbosity))
    }

    fun battleViewAction(action: String, crystalId: String? = null) {
        val state = _worldState.value ?: return
        applyTurnOutcome(CombatAndTurnEngine.performBattleViewAction(state, mutableChunks, action, crystalId))
    }

    fun useItem(itemId: String) {
        val state = _worldState.value ?: return
        applyTurnOutcome(CombatAndTurnEngine.useInventoryItem(state, mutableChunks, itemId))
    }

    fun switchActiveHero(index: Int) {
        val state = _worldState.value ?: return
        if (index in state.heroes.indices) {
            val upd = state.copy(activeHeroIndex = index)
            _worldState.value = CombatAndTurnEngine.appendLog(upd, "Switched active leader to ${upd.activeHero.name}.", 0xFFF5A623)
            persistAsync(_worldState.value!!)
        }
    }

    fun setActiveCreature(creatureId: String) {
        val state = _worldState.value ?: return
        _worldState.value = state.copy(activeCreatureId = creatureId)
        persistAsync(_worldState.value!!)
    }

    fun cyclePartyStance() {
        val state = _worldState.value ?: return
        val stances = listOf("Guard Leader", "Aggressive", "Ranged Support", "Hold Position")
        val next = stances[(stances.indexOf(state.partyStance) + 1) % stances.size]
        _worldState.value = CombatAndTurnEngine.appendLog(state.copy(partyStance = next), "Party Stance set to $next.", 0xFF38BDF8)
    }

    fun slotCrystal(itemId: String, crystalId: String) {
        val state = _worldState.value ?: return
        val (upd, msg) = CraftingAndCrystals.slotCrystalIntoItem(state, itemId, crystalId)
        _worldState.value = CombatAndTurnEngine.appendLog(upd, msg, 0xFFA78BFA)
        _bannerMessage.value = msg
        persistAsync(_worldState.value!!)
    }

    fun enchantItem(
        itemId: String,
        crystalId: String,
        customName: String,
        trigger: EnchantTrigger,
        magnitude: Int,
        durationTurns: Int,
        areaRadius: Int
    ) {
        val state = _worldState.value ?: return
        val (upd, msg) = CraftingAndCrystals.craftCustomEnchantment(
            state, itemId, crystalId, customName, trigger, magnitude, durationTurns, areaRadius
        )
        _worldState.value = CombatAndTurnEngine.appendLog(upd, msg, 0xFFF5A623)
        _bannerMessage.value = msg
        persistAsync(_worldState.value!!)
    }

    fun forgeRecipe(recipe: CraftingAndCrystals.SmithingRecipe) {
        val state = _worldState.value ?: return
        val (upd, msg) = CraftingAndCrystals.forgeRecipe(state, recipe)
        _worldState.value = CombatAndTurnEngine.appendLog(upd, msg, 0xFFF5A623)
        _bannerMessage.value = msg
        persistAsync(_worldState.value!!)
    }

    fun brewOrCook(kind: String) {
        val state = _worldState.value ?: return
        val (upd, msg) = CraftingAndCrystals.brewAlchemyOrMeal(state, kind)
        _worldState.value = CombatAndTurnEngine.appendLog(upd, msg, 0xFF34D399)
        _bannerMessage.value = msg
        persistAsync(_worldState.value!!)
    }

    fun evolveCreature(creatureId: String, crystalId: String) {
        val state = _worldState.value ?: return
        val (upd, msg) = CombatAndTurnEngine.evolveCreatureWithCrystal(state, creatureId, crystalId)
        _worldState.value = upd
        _bannerMessage.value = msg
        persistAsync(upd)
    }

    fun claimQuest(questId: String, rewardType: QuestRewardType) {
        val state = _worldState.value ?: return
        val (upd, msg) = CombatAndTurnEngine.claimQuestReward(state, questId, rewardType)
        _worldState.value = upd
        _bannerMessage.value = msg
        persistAsync(upd)
    }

    fun fastTravelWaystone(coords: Pair<Int, Int>) {
        val state = _worldState.value ?: return
        if (state.currentDepth != 0) {
            _bannerMessage.value = "Waystone travel only works in the Wilderness."
            return
        }
        CombatAndTurnEngine.ensureChunksAround(state.config, mutableChunks, 0, coords.first, coords.second)
        val upd = state.copy(playerX = coords.first, playerY = coords.second)
        FovAndLighting.updateVisibility(mutableChunks, coords.first, coords.second, FovAndLighting.calculateLightRadius(upd))
        _loadedChunks.value = mutableChunks.toMap()
        _worldState.value = CombatAndTurnEngine.appendLog(upd, "Warped to Waystone (${coords.first}, ${coords.second}).", 0xFF38BDF8)
        persistAsync(_worldState.value!!)
    }

    fun saveAndExitToHub(onDone: () -> Unit) {
        val state = _worldState.value
        if (state == null) {
            onDone()
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            if (!state.isGameOver) {
                repo.saveWorldState(state, mutableChunks, zoneIdFor(state.currentDepth))
            }
            launch(Dispatchers.Main) { onDone() }
        }
    }

    private fun applyTurnOutcome(outcome: CombatAndTurnEngine.TurnOutcome) {
        if (outcome.newFloorChunks != null) {
            mutableChunks.clear()
            mutableChunks.putAll(outcome.newFloorChunks)
        }
        _loadedChunks.value = mutableChunks.toMap()
        _worldState.value = outcome.state

        if (outcome.newlyDiscoveredCodex.isNotEmpty()) {
            recordCodexMonsters(outcome.newlyDiscoveredCodex)
        }

        if (outcome.triggeredPermadeath) {
            handlePermadeath(outcome.state)
        } else if (outcome.zoneChangedToDepth != null || outcome.state.turnCount % 4L == 0L) {
            persistAsync(outcome.state)
        }
    }

    private fun handlePermadeath(deadState: WorldState) {
        viewModelScope.launch(Dispatchers.IO) {
            val mastered = deadState.crystals.count { it.rank >= 5 }
            repo.recordLegend(
                HallOfLegendsEntity(
                    worldName = deadState.config.worldName,
                    seed = deadState.config.seed,
                    partySummary = deadState.heroes.joinToString(", ") { "${it.name} Lv.${it.level} ${it.heroClass.label}" },
                    causeOfEnd = deadState.deathSummary ?: "Perished in the GlyphWilds",
                    isVictory = false,
                    deepestDepth = deadState.deepestDepth,
                    turnsSurvived = deadState.turnCount,
                    questsCompleted = deadState.questsCompletedCount,
                    crystalsMastered = mastered,
                    creaturesTamed = deadState.tamedCount,
                    recordedAtMillis = System.currentTimeMillis()
                )
            )
            repo.deleteWorldAndChunks(deadState.config.worldId)
        }
    }

    private fun recordCodexMonsters(monsters: List<MonsterEntity>) {
        viewModelScope.launch(Dispatchers.IO) {
            val entries = monsters.map { m ->
                CodexEntryEntity(
                    entryKey = "mon_${m.name.lowercase().replace(" ", "_")}",
                    category = "Bestiary",
                    title = m.name,
                    glyph = m.glyph.toString(),
                    colorHex = m.element.glyphColorHex,
                    summary = "${m.element.label} • Lv.${m.level} • ${if (m.isTamable) "Tamable" else "Untamable Boss"}",
                    details = "ATK ${m.attack} | DEF ${m.defense} | SPD ${m.speed}. ${m.passiveNote}",
                    discoveredAtMillis = System.currentTimeMillis()
                )
            }
            repo.recordCodexDiscoveries(entries)
        }
    }

    private fun persistAsync(state: WorldState) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.saveWorldState(state, mutableChunks, zoneIdFor(state.currentDepth))
        }
    }

    private fun zoneIdFor(depth: Int): String = if (depth == 0) "overworld" else "dungeon_$depth"
}
