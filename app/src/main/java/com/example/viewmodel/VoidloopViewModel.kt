package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.GameRepository
import com.example.data.local.GlyphWildsDatabase
import com.example.data.local.VisualPreferencesRepository
import com.example.data.local.VoidloopMetaEntity
import com.example.data.local.VoidloopVoice
import com.example.domain.voidloop.EchoGridState
import com.example.domain.voidloop.ShipHull
import com.example.domain.voidloop.VoidDraftOption
import com.example.domain.voidloop.VoidDraftRecommendation
import com.example.domain.voidloop.VoidSurgeState
import com.example.domain.voidloop.VoidloopCopilot
import com.example.domain.voidloop.VoidloopEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class VoidloopMode { SURGE, CHRONO_ECHO, HANGAR }

class VoidloopViewModel(application: Application) : AndroidViewModel(application) {
    private val db = GlyphWildsDatabase.getInstance(application)
    private val repo = GameRepository(db.glyphWildsDao(), db.sideGamesDao())
    private val prefsRepo = VisualPreferencesRepository(application)

    val voidloopVoice: StateFlow<VoidloopVoice> = prefsRepo.settingsFlow
        .map { it.voidloopVoice }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), VoidloopVoice.TACTICAL_CPU)

    val meta: StateFlow<VoidloopMetaEntity> = repo.voidloopMeta
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), VoidloopMetaEntity())
        .let { flow ->
            val out = MutableStateFlow(VoidloopMetaEntity())
            viewModelScope.launch {
                val init = repo.getOrCreateVoidloopMeta()
                out.value = init
                flow.collect { if (it != null) out.value = it }
            }
            out
        }

    private val _mode = MutableStateFlow(VoidloopMode.SURGE)
    val mode: StateFlow<VoidloopMode> = _mode.asStateFlow()

    private val _surgeState = MutableStateFlow(VoidSurgeState())
    val surgeState: StateFlow<VoidSurgeState> = _surgeState.asStateFlow()

    private val _echoState = MutableStateFlow(EchoGridState())
    val echoState: StateFlow<EchoGridState> = _echoState.asStateFlow()

    val surgeAdvice: StateFlow<String> = combine(_surgeState, voidloopVoice) { surge, voice ->
        VoidloopCopilot.liveSurgeAdvice(surge, voice)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val draftRecommendation: StateFlow<VoidDraftRecommendation?> = combine(_surgeState, voidloopVoice) { surge, voice ->
        if (surge.isPausedForDraft) VoidloopCopilot.recommendDraftChoice(surge, surge.draftChoices, voice) else null
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val echoHint: StateFlow<String> = combine(_echoState, voidloopVoice) { echo, voice ->
        VoidloopCopilot.echoGridHint(echo, voice)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    private var loopJob: Job? = null

    fun setVoidloopVoice(voice: VoidloopVoice) {
        viewModelScope.launch { prefsRepo.setVoidloopVoice(voice) }
    }

    fun setMode(newMode: VoidloopMode) {
        if (newMode != VoidloopMode.SURGE) {
            loopJob?.cancel()
            _surgeState.value = _surgeState.value.copy(isRunning = false)
        }
        _mode.value = newMode
    }

    fun startSurgeRun() {
        loopJob?.cancel()
        val currentMeta = meta.value
        _surgeState.value = VoidloopEngine.startNewSurge(currentMeta)
        _mode.value = VoidloopMode.SURGE
        loopJob = viewModelScope.launch {
            while (true) {
                delay(33L)
                val cur = _surgeState.value
                if (!cur.isRunning || cur.isGameOver) {
                    if (cur.isGameOver) commitRunResults(cur)
                    break
                }
                if (!cur.isPausedForDraft) {
                    val next = VoidloopEngine.stepSurge(cur, meta.value, 0.033f)
                    _surgeState.value = next
                    if (next.isGameOver) {
                        commitRunResults(next)
                        break
                    }
                }
            }
        }
    }

    fun steerShip(normX: Float, normY: Float) {
        _surgeState.value = _surgeState.value.copy(
            targetX = normX.coerceIn(0.06f, 0.94f),
            targetY = normY.coerceIn(0.06f, 0.94f)
        )
    }

    fun pickDraft(option: VoidDraftOption) {
        _surgeState.value = VoidloopEngine.applyDraftChoice(_surgeState.value, option)
    }

    fun stopSurge() {
        loopJob?.cancel()
        val cur = _surgeState.value
        if (cur.dustEarned > 0) {
            commitRunResults(cur)
        }
        _surgeState.value = VoidSurgeState()
    }

    private fun commitRunResults(run: VoidSurgeState) {
        viewModelScope.launch(Dispatchers.IO) {
            val curMeta = repo.getOrCreateVoidloopMeta()
            val bountyBonus = if (run.wave >= 4) 60 else 0
            val updated = curMeta.copy(
                voidDust = curMeta.voidDust + run.dustEarned + bountyBonus,
                bestWave = maxOf(curMeta.bestWave, run.wave),
                bestScore = maxOf(curMeta.bestScore, run.score)
            )
            repo.saveVoidloopMeta(updated)
        }
    }

    fun unlockOrSelectHull(hull: ShipHull) {
        viewModelScope.launch(Dispatchers.IO) {
            val cur = repo.getOrCreateVoidloopMeta()
            val unlocked = cur.unlockedHullsCsv.split(",").filter { it.isNotBlank() }.toMutableSet()
            if (hull.name in unlocked) {
                repo.saveVoidloopMeta(cur.copy(activeHull = hull.name))
            } else if (cur.voidDust >= hull.costDust) {
                unlocked.add(hull.name)
                repo.saveVoidloopMeta(
                    cur.copy(
                        voidDust = cur.voidDust - hull.costDust,
                        unlockedHullsCsv = unlocked.joinToString(","),
                        activeHull = hull.name
                    )
                )
            }
        }
    }

    fun upgradeHangarStat(kind: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val cur = repo.getOrCreateVoidloopMeta()
            val cost = 75
            if (cur.voidDust < cost) return@launch
            val updated = when (kind) {
                "TURRET" -> cur.copy(voidDust = cur.voidDust - cost, turretPowerLevel = cur.turretPowerLevel + 1)
                "ARMOR" -> cur.copy(voidDust = cur.voidDust - cost, hullArmorLevel = cur.hullArmorLevel + 1)
                "MAGNET" -> cur.copy(voidDust = cur.voidDust - cost, magnetRadiusLevel = cur.magnetRadiusLevel + 1)
                else -> cur
            }
            repo.saveVoidloopMeta(updated)
        }
    }

    // Chrono-Echo Actions
    fun stepEcho(dx: Int, dy: Int, fire: Boolean) {
        val next = VoidloopEngine.stepEchoGrid(_echoState.value, dx, dy, fire)
        _echoState.value = next
        if (next.stageCleared) {
            viewModelScope.launch(Dispatchers.IO) {
                val cur = repo.getOrCreateVoidloopMeta()
                repo.saveVoidloopMeta(
                    cur.copy(
                        voidDust = cur.voidDust + 80,
                        echoStagesCleared = cur.echoStagesCleared + 1
                    )
                )
            }
        }
    }

    fun nextOrResetEchoStage(advance: Boolean) {
        val nextStage = if (advance) _echoState.value.stage + 1 else _echoState.value.stage
        val gates = if (nextStage % 2 == 1) listOf(4 to 1, 4 to 7) else listOf(2 to 2, 6 to 6)
        _echoState.value = EchoGridState(
            stage = nextStage,
            gateSwitches = gates,
            coreHp = 5 + nextStage * 2
        )
    }

    override fun onCleared() {
        loopJob?.cancel()
        super.onCleared()
    }
}
