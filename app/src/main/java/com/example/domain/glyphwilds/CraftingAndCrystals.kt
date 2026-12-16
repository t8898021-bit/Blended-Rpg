package com.example.domain.glyphwilds

import kotlin.math.roundToInt
import kotlin.random.Random

object CraftingAndCrystals {

    data class SmithingRecipe(
        val id: String,
        val name: String,
        val requiredOreName: String,
        val oreQty: Int,
        val requiredSkill: Int,
        val slot: EquipSlot,
        val baseAttack: Int,
        val baseDefense: Int,
        val baseMagic: Int,
        val baseMining: Int,
        val baseLight: Int,
        val socketCount: Int
    )

    val smithingRecipes = listOf(
        SmithingRecipe("smith_iron_blade", "Forged Iron Runeblade", "Iron Ore", 2, 1, EquipSlot.MAIN_HAND, 11, 0, 3, 0, 0, 2),
        SmithingRecipe("smith_silver_shield", "Silvered Ward Shield", "Silver Ore", 2, 2, EquipSlot.OFF_HAND, 0, 10, 2, 0, 0, 2),
        SmithingRecipe("smith_mithril_mail", "Mithril Linked Hauberk", "Mithril Ore", 3, 4, EquipSlot.CHEST, 0, 16, 4, 0, 0, 3),
        SmithingRecipe("smith_sunsteel_pick", "Sunsteel Delver Pick", "Sunsteel Ingot", 2, 4, EquipSlot.PICKAXE, 6, 0, 0, 5, 2, 2),
        SmithingRecipe("smith_obsidian_staff", "Void-Obsidian Arcstaff", "Void-Obsidian", 3, 6, EquipSlot.MAIN_HAND, 9, 2, 18, 0, 3, 4),
        SmithingRecipe("smith_adamant_blade", "Adamantite Titan-Edge", "Adamantite Ore", 3, 7, EquipSlot.MAIN_HAND, 24, 4, 6, 0, 0, 4)
    )

    fun gainSkillXp(hero: HeroCharacter, skill: SkillType, amount: Int): Pair<HeroCharacter, Boolean> {
        val raceBonus = if (hero.race == HeroRace.OUTLANDER) 1.15f else 1.0f
        val curLevel = hero.skills[skill] ?: 1
        val curProg = (hero.skillProgress[skill] ?: 0) + (amount * raceBonus).roundToInt()
        val threshold = 40 + curLevel * 25
        return if (curProg >= threshold) {
            val newSkills = hero.skills.toMutableMap().apply { put(skill, curLevel + 1) }
            val newProg = hero.skillProgress.toMutableMap().apply { put(skill, curProg - threshold) }
            hero.copy(skills = newSkills, skillProgress = newProg) to true
        } else {
            val newProg = hero.skillProgress.toMutableMap().apply { put(skill, curProg) }
            hero.copy(skillProgress = newProg) to false
        }
    }

    fun grantCapToCrystals(
        state: WorldState,
        baseCap: Int
    ): Pair<WorldState, List<String>> {
        val slottedIds = state.heroes.flatMap { hero ->
            hero.equipment.values.flatMap { eqId ->
                state.inventory.firstOrNull { it.id == eqId }?.slottedCrystalIds ?: emptyList()
            }
        }.toSet() + state.creatures.mapNotNull { it.heldCrystalId }.toSet()

        if (slottedIds.isEmpty()) return state to emptyList()

        val heroBonusPct = state.activeHero.birthsign.capBonusPct +
            ((state.activeHero.skills[SkillType.CRYSTAL_MASTERY] ?: 1) * 4)
        val totalCap = (baseCap * (1.0f + heroBonusPct / 100f)).roundToInt().coerceAtLeast(1)

        val logs = mutableListOf<String>()
        val spawnedOffspring = mutableListOf<CrystalItem>()

        val updatedCrystals = state.crystals.map { c ->
            if (c.id !in slottedIds) return@map c
            if (c.rank >= 5 && c.masteredSplitDone) return@map c
            var cap = c.currentCap + totalCap
            var rank = c.rank
            var nextCap = c.nextRankCap
            var splitDone = c.masteredSplitDone

            while (cap >= nextCap && rank < 5) {
                cap -= nextCap
                rank++
                nextCap = rank * 140
                logs.add("Crystal Growth! ${c.aspect.label} reached Rank $rank (${c.copy(rank = rank).activeSpellName})!")
            }
            if (rank >= 5 && !splitDone) {
                splitDone = true
                spawnedOffspring.add(
                    CrystalItem(
                        id = "cryst_birth_${System.nanoTime()}_${Random.nextInt(9999)}",
                        aspect = c.aspect,
                        rank = 1,
                        currentCap = 0,
                        nextRankCap = 100
                    )
                )
                logs.add("MASTER BIRTH! ${c.aspect.label} mastered at Rank 5 and split a new Rank 1 crystal!")
            }
            c.copy(rank = rank, currentCap = cap.coerceAtMost(nextCap), nextRankCap = nextCap, masteredSplitDone = splitDone)
        }

        return state.copy(crystals = updatedCrystals + spawnedOffspring) to logs
    }

    fun slotCrystalIntoItem(
        state: WorldState,
        itemId: String,
        crystalId: String
    ): Pair<WorldState, String> {
        val item = state.inventory.firstOrNull { it.id == itemId } ?: return state to "Item not found."
        val crystal = state.crystals.firstOrNull { it.id == crystalId } ?: return state to "Crystal not found."
        if (item.socketCount <= 0) return state to "${item.name} has no crystal sockets."

        // Remove crystal from any other item first
        val clearedInv = state.inventory.map { invItem ->
            if (crystalId in invItem.slottedCrystalIds) {
                invItem.copy(slottedCrystalIds = invItem.slottedCrystalIds.filterNot { it == crystalId })
            } else invItem
        }
        val targetItem = clearedInv.first { it.id == itemId }
        val newSlots = if (targetItem.slottedCrystalIds.size >= targetItem.socketCount) {
            targetItem.slottedCrystalIds.drop(1) + crystalId
        } else {
            targetItem.slottedCrystalIds + crystalId
        }
        val finalInv = clearedInv.map { if (it.id == itemId) it.copy(slottedCrystalIds = newSlots) else it }
        return state.copy(inventory = finalInv) to "Slotted ${crystal.aspect.label} (Rk.${crystal.rank}) into ${item.name}."
    }

    fun craftCustomEnchantment(
        state: WorldState,
        itemId: String,
        crystalId: String,
        customName: String,
        trigger: EnchantTrigger,
        magnitude: Int,
        durationTurns: Int,
        areaRadius: Int
    ): Pair<WorldState, String> {
        val item = state.inventory.firstOrNull { it.id == itemId }
            ?: return state to "Target item not found."
        val crystal = state.crystals.firstOrNull { it.id == crystalId }
            ?: return state to "Crystal not found."
        if (crystal.aspect.isSupport) {
            return state to "Support crystals link in sockets; use an Elemental Crystal for imprinting."
        }
        if (item.equipSlot == null || item.enchantCapacity <= 0) {
            return state to "${item.name} cannot hold custom enchantments."
        }

        val hero = state.activeHero
        val enchSkill = hero.skills[SkillType.ENCHANTING] ?: 1
        val raceMult = if (hero.race == HeroRace.CLOCKWORK) 1.35f else 1.0f
        val maxPower = ((item.enchantCapacity + enchSkill * 6) * crystal.potencyMultiplier * raceMult).roundToInt()
        val requestedCost = magnitude * 3 + durationTurns * 2 + areaRadius * 10 + (if (trigger == EnchantTrigger.CONSTANT) 20 else 8)

        if (requestedCost > maxPower) {
            return state to "Enchant cost ($requestedCost) exceeds Capacity ($maxPower). Level your crystal or reduce magnitude!"
        }

        val element = crystal.aspect.element ?: ElementType.ARCANE
        val ench = CustomEnchantment(
            customName = customName.ifBlank { "${crystal.aspect.element?.label ?: "Arcane"} Imprint" },
            trigger = trigger,
            element = element,
            magnitude = magnitude,
            durationTurns = durationTurns,
            areaRadius = areaRadius,
            bonusStatLabel = "+$magnitude ${element.shortTag} (${trigger.label})",
            chargesMax = if (trigger == EnchantTrigger.ON_USE) 8 + crystal.rank * 3 else 0,
            chargesLeft = if (trigger == EnchantTrigger.ON_USE) 8 + crystal.rank * 3 else 0
        )

        val updatedInv = state.inventory.map {
            if (it.id == itemId) it.copy(enchantment = ench, isIdentified = true) else it
        }
        val (updatedHero, leveledSkill) = gainSkillXp(hero, SkillType.ENCHANTING, 35 + crystal.rank * 12)
        val updatedHeroes = state.heroes.mapIndexed { idx, h -> if (idx == state.activeHeroIndex) updatedHero else h }
        val skillNote = if (leveledSkill) " Enchanting skill increased!" else ""

        return state.copy(
            heroes = updatedHeroes,
            inventory = updatedInv,
            forgedCount = state.forgedCount + 1
        ) to "Imprinted '${ench.customName}' onto ${item.name} using Rank ${crystal.rank} ${crystal.aspect.label} (no souls used)!$skillNote"
    }

    fun forgeRecipe(state: WorldState, recipe: SmithingRecipe): Pair<WorldState, String> {
        val hero = state.activeHero
        val smithSkill = hero.skills[SkillType.SMITHING] ?: 1
        if (smithSkill < recipe.requiredSkill) {
            return state to "Requires Smithing Lv.${recipe.requiredSkill} (current: Lv.$smithSkill)."
        }
        val oreItems = state.inventory.filter { it.category == ItemCategory.ORE && it.name == recipe.requiredOreName }
        val totalQty = oreItems.sumOf { it.quantity }
        if (totalQty < recipe.oreQty) {
            return state to "Need ${recipe.oreQty}× ${recipe.requiredOreName} (have $totalQty)."
        }

        // Deduct ores
        var remaining = recipe.oreQty
        val newInv = mutableListOf<ItemEntity>()
        for (item in state.inventory) {
            if (remaining > 0 && item.category == ItemCategory.ORE && item.name == recipe.requiredOreName) {
                val take = minOf(remaining, item.quantity)
                remaining -= take
                if (item.quantity - take > 0) {
                    newInv.add(item.copy(quantity = item.quantity - take))
                }
            } else {
                newInv.add(item)
            }
        }

        val qualityMult = 1.0f + (smithSkill * 0.08f)
        val rarity = if (smithSkill >= 6) ItemRarity.EXOTIC else if (smithSkill >= 3) ItemRarity.RUNIC else ItemRarity.FINE
        val forged = ItemEntity(
            id = "forged_${System.nanoTime()}",
            name = recipe.name,
            category = if (recipe.slot == EquipSlot.PICKAXE) ItemCategory.TOOL else if (recipe.slot == EquipSlot.MAIN_HAND) ItemCategory.WEAPON else ItemCategory.ARMOR,
            equipSlot = recipe.slot,
            rarity = rarity,
            glyph = if (recipe.slot == EquipSlot.MAIN_HAND) '/' else if (recipe.slot == EquipSlot.PICKAXE) '\\' else '[',
            colorHex = rarity.colorHex,
            weight = 3.0f,
            valueGold = 75 + smithSkill * 20,
            attackBonus = (recipe.baseAttack * qualityMult).roundToInt(),
            defenseBonus = (recipe.baseDefense * qualityMult).roundToInt(),
            magicBonus = (recipe.baseMagic * qualityMult).roundToInt(),
            miningPower = recipe.baseMining,
            lightRadius = recipe.baseLight,
            enchantCapacity = 40 + smithSkill * 8,
            socketCount = recipe.socketCount,
            linkedPairs = recipe.socketCount / 2,
            description = "Masterwork forged gear (Smithing Lv.$smithSkill)."
        )
        newInv.add(forged)

        val (updatedHero, leveled) = gainSkillXp(hero, SkillType.SMITHING, 42)
        val updatedHeroes = state.heroes.mapIndexed { idx, h -> if (idx == state.activeHeroIndex) updatedHero else h }
        val lvlMsg = if (leveled) " Smithing leveled up!" else ""
        return state.copy(
            heroes = updatedHeroes,
            inventory = newInv,
            forgedCount = state.forgedCount + 1
        ) to "Forged ${forged.name} with ${forged.socketCount} sockets!$lvlMsg"
    }

    fun brewAlchemyOrMeal(state: WorldState, recipeKind: String): Pair<WorldState, String> {
        val reagents = state.inventory.filter { it.category == ItemCategory.REAGENT }
        val total = reagents.sumOf { it.quantity }
        if (total < 2) {
            return state to "Requires 2 Reagents/Herbs in pack (have $total)."
        }

        var remaining = 2
        val newInv = mutableListOf<ItemEntity>()
        for (item in state.inventory) {
            if (remaining > 0 && item.category == ItemCategory.REAGENT) {
                val take = minOf(remaining, item.quantity)
                remaining -= take
                if (item.quantity - take > 0) newInv.add(item.copy(quantity = item.quantity - take))
            } else {
                newInv.add(item)
            }
        }

        val hero = state.activeHero
        return if (recipeKind == "CAMP_MEAL") {
            val healedHero = hero.copy(
                hp = (hero.hp + hero.maxHp / 2).coerceAtMost(hero.maxHp),
                mp = (hero.mp + hero.maxMp / 2).coerceAtMost(hero.maxMp),
                hunger = 100,
                statuses = (hero.statuses + StatusEffect.REGEN).distinct(),
                statusDurations = hero.statusDurations + (StatusEffect.REGEN to 12)
            )
            val updatedHeroes = state.heroes.mapIndexed { i, h -> if (i == state.activeHeroIndex) healedHero else h }
            state.copy(heroes = updatedHeroes, inventory = newInv) to "Cooked Hearty Camp Ration! Restored HP/MP/Hunger & gained Regeneration."
        } else {
            val created = when (recipeKind) {
                "CAP_SERUM" -> ItemEntity(
                    id = "brew_${System.nanoTime()}",
                    name = "Brewed Crystal Growth Serum",
                    category = ItemCategory.CONSUMABLE,
                    rarity = ItemRarity.RUNIC,
                    glyph = '!',
                    colorHex = 0xFFA78BFA,
                    weight = 0.4f,
                    valueGold = 65,
                    consumableKind = "CAP_POTION",
                    description = "Grants +75 Crystal AP to all slotted crystals."
                )
                else -> ItemEntity(
                    id = "brew_${System.nanoTime()}",
                    name = "Alchemical Elixir of Vitality",
                    category = ItemCategory.CONSUMABLE,
                    rarity = ItemRarity.FINE,
                    glyph = '!',
                    colorHex = 0xFFEF4444,
                    weight = 0.4f,
                    valueGold = 38,
                    consumableKind = "HEAL_POTION",
                    description = "Restores 45% HP and cures Bleed."
                )
            }
            newInv.add(created)
            val (updatedHero, leveled) = gainSkillXp(hero, SkillType.ALCHEMY, 36)
            val updatedHeroes = state.heroes.mapIndexed { i, h -> if (i == state.activeHeroIndex) updatedHero else h }
            state.copy(heroes = updatedHeroes, inventory = newInv) to "Brewed ${created.name}!${if (leveled) " Alchemy leveled up!" else ""}"
        }
    }
}
