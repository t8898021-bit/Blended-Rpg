package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.GameRepository
import com.example.data.local.GlyphWildsDatabase
import com.example.data.local.MeridianCaptainEntity
import com.example.domain.meridian.Commodity
import com.example.domain.meridian.MeridianAnalysisSummary
import com.example.domain.meridian.MeridianAnalyst
import com.example.domain.meridian.MeridianEngine
import com.example.domain.meridian.MeridianState
import com.example.domain.meridian.SectorContract
import com.example.domain.meridian.StarPort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MeridianTab(val label: String) {
    SECTOR_MAP("Sector Map"),
    MARKET("Market & Permits"),
    LEDGER_AI("Ledger AI"),
    CONTRACTS("Contracts & RTGs"),
    SHIP_CREW("Ship & Crew")
}

class MeridianViewModel(application: Application) : AndroidViewModel(application) {
    private val db = GlyphWildsDatabase.getInstance(application)
    private val repo = GameRepository(db.glyphWildsDao(), db.sideGamesDao())

    val savedCaptains: StateFlow<List<MeridianCaptainEntity>> = repo.meridianCaptains
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _state = MutableStateFlow<MeridianState?>(null)
    val state: StateFlow<MeridianState?> = _state.asStateFlow()

    val analysis: StateFlow<MeridianAnalysisSummary?> = _state
        .map { cur -> if (cur != null) MeridianAnalyst.analyzeSector(cur) else null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _tab = MutableStateFlow(MeridianTab.SECTOR_MAP)
    val tab: StateFlow<MeridianTab> = _tab.asStateFlow()

    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()

    fun selectTab(t: MeridianTab) { _tab.value = t }
    fun dismissToast() { _toast.value = null }

    fun newCareer(captainName: String, shipName: String) {
        val fresh = MeridianEngine.createNewCaptain(captainName, shipName, System.currentTimeMillis())
        _state.value = fresh
        persist(fresh)
    }

    fun loadCareer(captainId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val loaded = repo.loadMeridianState(captainId)
            if (loaded != null) _state.value = loaded
        }
    }

    fun exitCareer() {
        _state.value?.let { persist(it) }
        _state.value = null
    }

    fun warpTo(port: StarPort) {
        val cur = _state.value ?: return
        val next = MeridianEngine.warpToPort(cur, port)
        _state.value = next
        persist(next)
    }

    fun buy(comm: Commodity, qty: Int) {
        val cur = _state.value ?: return
        val (next, msg) = MeridianEngine.buyCommodity(cur, comm, qty)
        _state.value = next
        _toast.value = msg
        persist(next)
    }

    fun sell(comm: Commodity, qty: Int) {
        val cur = _state.value ?: return
        val (next, msg) = MeridianEngine.sellCommodity(cur, comm, qty)
        _state.value = next
        _toast.value = msg
        persist(next)
    }

    fun buyRtg() {
        val cur = _state.value ?: return
        val (next, msg) = MeridianEngine.buyRareTradeGood(cur)
        _state.value = next
        _toast.value = msg
        persist(next)
    }

    fun sellRtg(entry: String) {
        val cur = _state.value ?: return
        val (next, msg) = MeridianEngine.sellRareTradeGood(cur, entry)
        _state.value = next
        _toast.value = msg
        persist(next)
    }

    fun buyPermit() {
        val cur = _state.value ?: return
        val (next, msg) = MeridianEngine.buyFactionPermit(cur)
        _state.value = next
        _toast.value = msg
        persist(next)
    }

    fun acceptContract(contract: SectorContract) {
        val cur = _state.value ?: return
        val next = cur.copy(
            activeContract = contract,
            captainLog = (listOf("Accepted Contract: ${contract.title}") + cur.captainLog).take(25)
        )
        _state.value = next
        _toast.value = "Accepted ${contract.title}"
        persist(next)
    }

    fun resolveInterdiction(action: String) {
        val cur = _state.value ?: return
        val next = MeridianEngine.resolveInterdictionAction(cur, action)
        _state.value = next
        persist(next)
    }

    fun refuelRepair() {
        val cur = _state.value ?: return
        val (next, msg) = MeridianEngine.refuelAndRepair(cur)
        _state.value = next
        _toast.value = msg
        persist(next)
    }

    fun upgradeModule(kind: String) {
        val cur = _state.value ?: return
        val (next, msg) = MeridianEngine.upgradeShipModule(cur, kind)
        _state.value = next
        _toast.value = msg
        persist(next)
    }

    private fun persist(state: MeridianState) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.saveMeridianState(state)
        }
    }
}
