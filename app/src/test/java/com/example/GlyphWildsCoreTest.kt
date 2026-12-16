package com.example

import com.example.data.local.AdvisorPersona
import com.example.data.local.AiFeedVerbosity
import com.example.data.local.CompanionAutonomy
import com.example.data.local.VoidloopVoice
import com.example.domain.glyphwilds.AiTacticalComplexity
import com.example.domain.glyphwilds.Birthsign
import com.example.domain.glyphwilds.CombatAndTurnEngine
import com.example.domain.glyphwilds.CombatMode
import com.example.domain.glyphwilds.CraftingAndCrystals
import com.example.domain.glyphwilds.CrystalAspect
import com.example.domain.glyphwilds.CrystalItem
import com.example.domain.glyphwilds.ElementType
import com.example.domain.glyphwilds.EnchantTrigger
import com.example.domain.glyphwilds.GlyphOracleEngine
import com.example.domain.glyphwilds.HeroClass
import com.example.domain.glyphwilds.HeroDraft
import com.example.domain.glyphwilds.HeroRace
import com.example.domain.glyphwilds.IdentificationMode
import com.example.domain.glyphwilds.MonsterEntity
import com.example.domain.glyphwilds.PartyArchetype
import com.example.domain.glyphwilds.PermadeathMode
import com.example.domain.glyphwilds.WildernessSize
import com.example.domain.glyphwilds.WorldConfig
import com.example.domain.glyphwilds.WorldInitializer
import com.example.domain.meridian.Commodity
import com.example.domain.meridian.MeridianAnalyst
import com.example.domain.meridian.MeridianEngine
import com.example.domain.voidloop.EchoGridState
import com.example.domain.voidloop.VoidDraftOption
import com.example.domain.voidloop.VoidSurgeState
import com.example.domain.voidloop.VoidWeaponType
import com.example.domain.voidloop.VoidloopCopilot
import com.example.domain.voidloop.VoidloopEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GlyphWildsCoreTest {

    @Test
    fun worldCreationAndTurnMovementWork() {
        val config = WorldConfig(
            worldId = "test_w1",
            worldName = "Test Wilds",
            seed = 424242L,
            wildernessSize = WildernessSize.INFINITE,
            combatMode = CombatMode.GRID,
            permadeathMode = PermadeathMode.IRONMAN,
            identificationMode = IdentificationMode.CLASSIC,
            partyArchetype = PartyArchetype.VANGUARD_COMPANY
        )
        val drafts = listOf(
            HeroDraft("Ael", HeroRace.OUTLANDER, HeroClass.RUNEBLADE, Birthsign.THE_PRISM),
            HeroDraft("Bor", HeroRace.STONEBORN, HeroClass.ARTIFICER, Birthsign.THE_ANVIL),
            HeroDraft("Cyl", HeroRace.STARLIT_ELF, HeroClass.CHRONO_SCHOLAR, Birthsign.THE_COMET)
        )
        val (state, chunks) = WorldInitializer.createNewWorld(config, drafts)
        assertEquals(3, state.heroes.size)
        assertTrue(chunks.isNotEmpty())
        assertTrue(state.quests.size == 3)

        val outcome = CombatAndTurnEngine.stepOrAct(state, chunks, 1, 0)
        assertEquals(2L, outcome.state.turnCount)
    }

    @Test
    fun crystalCapLevelingSplitsAtMasterAndEnchantsWithoutSouls() {
        val config = WorldConfig(
            worldId = "test_w2",
            worldName = "Crystal Reach",
            seed = 777L,
            wildernessSize = WildernessSize.SMALL,
            combatMode = CombatMode.BATTLE_VIEW,
            permadeathMode = PermadeathMode.SANDBOX,
            identificationMode = IdentificationMode.AUTO_APPRAISE,
            partyArchetype = PartyArchetype.BEASTMASTER_KIN
        )
        val (initial, _) = WorldInitializer.createNewWorld(
            config,
            listOf(HeroDraft("Vey", HeroRace.CLOCKWORK, HeroClass.ARTIFICER, Birthsign.THE_FORGEFIRE))
        )
        // Grant massive CAP to push starter slotted crystal to Rank 5 Master
        val (afterCap, logs) = CraftingAndCrystals.grantCapToCrystals(initial, 3000)
        assertTrue(logs.any { it.contains("MASTER BIRTH") })
        assertTrue(afterCap.crystals.size > initial.crystals.size)

        val masterCrystal = afterCap.crystals.first { it.rank >= 5 }
        val weaponId = afterCap.activeHero.equipment.values.first()
        val (afterEnch, msg) = CraftingAndCrystals.craftCustomEnchantment(
            state = afterCap,
            itemId = weaponId,
            crystalId = masterCrystal.id,
            customName = "Sunflare Edge",
            trigger = EnchantTrigger.ON_STRIKE,
            magnitude = 12,
            durationTurns = 4,
            areaRadius = 1
        )
        assertTrue(msg.contains("no souls used"))
        assertNotNull(afterEnch.inventory.first { it.id == weaponId }.enchantment)
    }

    @Test
    fun sideGamesVoidloopAndMeridianOperateCleanly() {
        val echo = EchoGridState()
        val stepped = VoidloopEngine.stepEchoGrid(echo, 1, 0, false)
        assertEquals(1, stepped.turnInLoop)

        val meridian = MeridianEngine.createNewCaptain("Capt. Test", "SS Horizon", 99L)
        assertEquals(10, meridian.ports.size)
        val (bought, _) = MeridianEngine.buyCommodity(meridian, Commodity.FOOD_RATIONS, 2)
        assertEquals(2, bought.cargo[Commodity.FOOD_RATIONS.name])
    }

    @Test
    fun moshiAdaptersRoundTripWorldAndMeridianState() {
        val moshi = com.example.data.local.GameMoshi.moshi
        val worldAdapter = moshi.adapter(com.example.domain.glyphwilds.WorldState::class.java)
        val chunkAdapter = moshi.adapter(com.example.domain.glyphwilds.ChunkData::class.java)
        val meridianAdapter = moshi.adapter(com.example.domain.meridian.MeridianState::class.java)

        val config = WorldConfig(
            worldId = "test_m",
            worldName = "Moshi Realm",
            seed = 123L,
            wildernessSize = WildernessSize.INFINITE,
            combatMode = CombatMode.GRID,
            permadeathMode = PermadeathMode.IRONMAN,
            identificationMode = IdentificationMode.CLASSIC,
            partyArchetype = PartyArchetype.LONE_WANDERER
        )
        val (state, chunks) = WorldInitializer.createNewWorld(
            config,
            listOf(HeroDraft("Hero", HeroRace.OUTLANDER, HeroClass.RUNEBLADE, Birthsign.THE_ANVIL))
        )
        val json = worldAdapter.toJson(state)
        val decoded = worldAdapter.fromJson(json)
        assertNotNull(decoded)
        assertEquals(state.config.worldName, decoded?.config?.worldName)

        val firstChunk = chunks.values.first()
        val chunkJson = chunkAdapter.toJson(firstChunk)
        assertNotNull(chunkAdapter.fromJson(chunkJson))

        val mer = MeridianEngine.createNewCaptain("Capt", "Ship", 1L)
        val merJson = meridianAdapter.toJson(mer)
        assertNotNull(meridianAdapter.fromJson(merJson))
    }

    @Test
    fun offlineOracleAndTacticalAiWork() {
        val config = WorldConfig(
            worldId = "test_ai",
            worldName = "Oracle Reach",
            seed = 888L,
            wildernessSize = WildernessSize.MEDIUM,
            combatMode = CombatMode.BATTLE_VIEW,
            permadeathMode = PermadeathMode.SANDBOX,
            identificationMode = IdentificationMode.AUTO_APPRAISE,
            partyArchetype = PartyArchetype.BEASTMASTER_KIN,
            aiComplexity = AiTacticalComplexity.RUTHLESS
        )
        val (initial, chunks) = WorldInitializer.createNewWorld(
            config,
            listOf(HeroDraft("Aria", HeroRace.STARLIT_ELF, HeroClass.CHRONO_SCHOLAR, Birthsign.THE_PRISM))
        )

        val nearbyEnemy = MonsterEntity(
            id = "m_frost",
            name = "Glacier Drake",
            glyph = 'D',
            element = ElementType.FROST,
            level = 3,
            maxHp = 40,
            hp = 16,
            attack = 10,
            defense = 4,
            speed = 100,
            x = initial.playerX + 1,
            y = initial.playerY
        )
        val withMonster = initial.copy(monsters = listOf(nearbyEnemy))

        val briefing = GlyphOracleEngine.buildBriefing(
            withMonster,
            chunks,
            AdvisorPersona.TACTICIAN_KORR,
            AiFeedVerbosity.BLENDED,
            "THREAT"
        )
        assertTrue(briefing.headline.contains("Glacier Drake"))
        assertTrue(briefing.telemetryLines.any { it.contains("Weak To") })

        val qa = GlyphOracleEngine.answerOfflineQuery(withMonster, "How does Morrowind enchanting work without souls?", AdvisorPersona.ARCHIVIST_VAELEN)
        assertTrue(qa.contains("without souls"))

        // Bump into monster to enter Battle-View and test enemy counter-turn & intent updates
        val enteredBattle = CombatAndTurnEngine.stepOrAct(
            withMonster,
            chunks,
            1,
            0,
            CompanionAutonomy.SMART_ASSIST,
            AiFeedVerbosity.BLENDED
        )
        assertNotNull(enteredBattle.state.battleView)
        val afterAction = CombatAndTurnEngine.performBattleViewAction(enteredBattle.state, chunks, "ATTACK")
        assertTrue(afterAction.state.battleView == null || afterAction.state.battleView!!.enemyIntentLabel.isNotBlank())
    }

    @Test
    fun voidloopCopilotAndMeridianAnalystWork() {
        val surge = VoidSurgeState(
            isRunning = true,
            hp = 30,
            maxHp = 100,
            weapons = mapOf(VoidWeaponType.PULSE_REPEATER to 3),
            draftChoices = listOf(
                VoidDraftOption("evo_PULSE_REPEATER", "SYNERGY: Solar Gatling", "Evolve!", VoidWeaponType.PULSE_REPEATER, "EVOLVE"),
                VoidDraftOption("repair", "Hull Nano-Repair", "+40 HP", passiveKind = "REPAIR")
            )
        )
        val rec = VoidloopCopilot.recommendDraftChoice(surge, surge.draftChoices, VoidloopVoice.TACTICAL_CPU)
        assertNotNull(rec)
        assertEquals("repair", rec?.bestOptionId)

        val advice = VoidloopCopilot.liveSurgeAdvice(surge, VoidloopVoice.SALVAGE_ACE)
        assertTrue(advice.contains("Hull critical"))

        val meridian = MeridianEngine.createNewCaptain("Capt. Ledger", "SS Profit", 321L)
        val summary = MeridianAnalyst.analyzeSector(meridian)
        assertTrue(summary.topRoutes.isNotEmpty())
        assertTrue(summary.topRoutes.first().netProfitPerUnit > 0)
    }
}
