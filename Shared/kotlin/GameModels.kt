package com.falloutlondon.companion

data class PlayerState(
    val hp: Double = 0.0,
    val maxHp: Double = 0.0,
    val ap: Double = 0.0,
    val maxAp: Double = 0.0,
    val radiation: Double = 0.0,
    val carryWeight: Double = 0.0,
    val maxWeight: Double = 0.0,
    val xpProgress: Double = 0.0,
    val perkPoints: Int = 0,
    val level: Int = 0,
    val special: List<Int> = List(7) { 0 },
    val limbConditions: Map<String, Double> = healthyLimbs(),
    val activeEffects: List<String> = emptyList()
) {
    companion object {
        fun from(db: PipboyDatabase, fallback: PlayerState): PlayerState {
            fun num(path: String, fallbackValue: Double): Double = when (val v = db.value(path)) {
                is PipboyValue.Float32 -> v.value.toDouble()
                is PipboyValue.Int32 -> v.value.toDouble()
                is PipboyValue.UInt32 -> v.value.toDouble()
                is PipboyValue.UInt8 -> v.value.toDouble()
                is PipboyValue.Int8 -> v.value.toDouble()
                else -> fallbackValue
            }
            fun int(path: String, fallbackValue: Int) = num(path, fallbackValue.toDouble()).toInt()
            return fallback.copy(
                hp = num("playerinfo.currhp", fallback.hp),
                maxHp = num("playerinfo.maxhp", fallback.maxHp),
                ap = num("playerinfo.currap", fallback.ap),
                maxAp = num("playerinfo.maxap", fallback.maxAp),
                carryWeight = num("playerinfo.currweight", fallback.carryWeight),
                maxWeight = num("playerinfo.maxweight", fallback.maxWeight),
                xpProgress = num("playerinfo.xpprogresspct", fallback.xpProgress).let { if (it > 1.0) it / 100 else it },
                perkPoints = int("playerinfo.perkpoints", fallback.perkPoints),
                level = int("playerinfo.xplevel", fallback.level),
                radiation = num("status.rads", fallback.radiation),
                special = (0 until 7).map { index -> int("special[${index}].value", fallback.special.getOrElse(index) { 5 }) },
                limbConditions = mapOf(
                    "HEAD" to num("stats.headcondition", -1.0) / 100.0,
                    "TORSO" to num("stats.torsocondition", -1.0) / 100.0,
                    "L ARM" to num("stats.larmcondition", -1.0) / 100.0,
                    "R ARM" to num("stats.rarmcondition", -1.0) / 100.0,
                    "L LEG" to num("stats.llegcondition", -1.0) / 100.0,
                    "R LEG" to num("stats.rlegcondition", -1.0) / 100.0
                ).filterValues { it >= 0 }
            )
        }
        private fun healthyLimbs() = mapOf(
            "HEAD" to 1.0, "TORSO" to 1.0, "L ARM" to 1.0, "R ARM" to 1.0,
            "L LEG" to 1.0, "R LEG" to 1.0
        )
    }
}

enum class MainTab(val label: String) { STAT("STAT"), MAP("MAP"), INV("ITEMS"), RADIO("RADIO"), QUESTS("QUESTS"), DATA("DATA") }
enum class InventoryCategory(val label: String) { WEAPONS("WEAPONS"), APPAREL("APPAREL"), AID("AID"), MISC("MISC"), JUNK("JUNK"), MODS("MODS"), AMMO("AMMO") }

data class InventoryItem(
    val id: String,
    val name: String,
    val count: Int,
    val equipped: Boolean,
    val favoriteSlot: Int?,
    val legendary: Boolean,
    val weight: Double,
    val value: Int,
    val damage: Double?,
    val armor: Double?,
    val radiationResistance: Double?,
    val energyResistance: Double?,
    val description: String?,
    val formId: Long?,
    val handleId: Long?,
    val stackIds: List<Long>,
    val category: InventoryCategory
)

class InventoryStore {
    var category = InventoryCategory.WEAPONS
    var selectedItemId: String? = null
    val items = mutableListOf<InventoryItem>()

    fun refresh(db: PipboyDatabase) {
        items.clear()
        val root = db.nodeId("inventory") ?: run { selectedItemId = null; return }
        val found = mutableListOf<InventoryItem>()
        scan(db, root, "inventory", null, 0, found)
        items.addAll(found.associateBy { it.id }.values.sortedBy { it.name.lowercase() })
        if (selectedItemId != null && items.none { it.id == selectedItemId }) selectedItemId = null
    }

    fun items(category: InventoryCategory) = items.filter { it.category == category }

    private fun scan(db: PipboyDatabase, nodeId: Long, path: String, inherited: InventoryCategory?, depth: Int, out: MutableList<InventoryItem>) {
        if (depth >= 8) return
        makeItem(db, path, nodeId, inherited)?.let { out += it; return }
        db.objectChildrenAtNode(nodeId).forEach { (key, child) ->
            if (depth == 0 && (key.equals("invcomponents", true) || key.equals("sortedids", true))) return@forEach
            scan(db, child, path + "." + key, categoryFromKey(key) ?: inherited, depth + 1, out)
        }
        db.arrayChildren(nodeId).forEachIndexed { index, child -> scan(db, child, path + "[" + index + "]", inherited, depth + 1, out) }
    }

    private fun makeItem(db: PipboyDatabase, path: String, nodeId: Long, inherited: InventoryCategory?): InventoryItem? {
        fun str(key: String) = (db.objectValue(nodeId, key) as? PipboyValue.StringValue)?.value
        fun num(key: String): Double? = when (val v = db.objectValue(nodeId, key)) {
            is PipboyValue.Float32 -> v.value.toDouble()
            is PipboyValue.Int32 -> v.value.toDouble()
            is PipboyValue.UInt32 -> v.value.toDouble()
            is PipboyValue.UInt8 -> v.value.toDouble()
            is PipboyValue.Int8 -> v.value.toDouble()
            else -> null
        }
        fun uint(key: String): Long? = num(key)?.takeIf { it >= 0 }?.toLong()
        val name = str("text") ?: str("name") ?: return null
        if (name.isBlank()) return null
        val form = uint("formid") ?: uint("formID")
        val handle = uint("handleid") ?: uint("handleID")
        val favoriteRaw = (num("favorite") ?: -2.0).toInt()
        val favorite = favoriteRaw.takeIf { it in 0..11 }
        val equipped = db.objectValue(nodeId, "equipped") == PipboyValue.Bool(true) || (num("equipstate") ?: num("equipped") ?: 0.0) != 0.0
        val stackNode = db.objectNodeId(nodeId, "stackid")
        val stacks = stackNode?.let { db.arrayChildren(it).mapNotNull { child -> asUInt(db.valueAtNode(child)) } } ?: emptyList()
        val resolved = inherited ?: categoryFromFilterFlag(num("filterflag")) ?: categoryFromItem(db, path)
        var cardWeight: Double? = null
        var cardPrice: Double? = null
        var cardDetail: String? = null
        for (row in children(db, db.objectNodeId(nodeId, "itemcardinfolist"))) {
            val label = (row.get("text") as? PipboyValue.StringValue)?.value ?: continue
            when (label.lowercase()) {
                "\$wt" -> cardWeight = row.num("value")
                "\$val" -> cardPrice = row.num("value")
                else -> if (row.flag("showasdescription")) cardDetail = label
            }
        }
        return InventoryItem(
            id = "$nodeId-${handle ?: form}-$resolved",
            name = name,
            count = (num("count") ?: num("quantity") ?: 1.0).toInt(),
            weight = num("weight") ?: cardWeight ?: 0.0,
            value = (num("value") ?: cardPrice ?: 0.0).toInt(),
            favoriteSlot = favorite,
            equipped = equipped,
            legendary = db.objectValue(nodeId, "islegendary") == PipboyValue.Bool(true) || (num("islegendary") ?: 0.0) != 0.0,
            damage = num("damage") ?: num("damagerating"),
            armor = num("armorrating") ?: num("damageresistance"),
            radiationResistance = num("radiationresistance"),
            energyResistance = num("energyresistance"),
            description = str("description") ?: cardDetail,
            formId = form, handleId = handle, stackIds = stacks, category = resolved
        )
    }

    private fun categoryFromKey(key: String): InventoryCategory? = when (key.lowercase()) {
        "weapons", "weapon" -> InventoryCategory.WEAPONS
        "apparel", "armor", "armour" -> InventoryCategory.APPAREL
        "aid", "medical" -> InventoryCategory.AID
        "misc", "miscellaneous" -> InventoryCategory.MISC
        "junk" -> InventoryCategory.JUNK
        "mod", "mods" -> InventoryCategory.MODS
        "ammo", "ammunition" -> InventoryCategory.AMMO
        else -> null
    }

    private fun categoryFromFilterFlag(value: Double?): InventoryCategory? = when (value?.toInt()) {
        2 -> InventoryCategory.WEAPONS
        4 -> InventoryCategory.APPAREL
        8 -> InventoryCategory.AID
        512, 640, 8704 -> InventoryCategory.MISC
        1024 -> InventoryCategory.JUNK
        2048 -> InventoryCategory.MODS
        4096 -> InventoryCategory.AMMO
        else -> null
    }

    private fun categoryFromItem(db: PipboyDatabase, path: String): InventoryCategory =
        when {
            db.nodeId(path + ".paperdollsection") != null -> InventoryCategory.APPAREL
            db.nodeId(path + ".currenthpgain") != null -> InventoryCategory.AID
            db.nodeId(path + ".damagerating") != null || db.nodeId(path + ".damage") != null -> InventoryCategory.WEAPONS
            else -> InventoryCategory.MISC
        }

    private fun asUInt(value: PipboyValue?): Long? = when (value) {
        is PipboyValue.UInt32 -> value.value
        is PipboyValue.Int32 -> value.value.toLong().takeIf { it >= 0 }
        is PipboyValue.UInt8 -> value.value.toLong()
        is PipboyValue.Int8 -> value.value.toLong().takeIf { it >= 0 }
        else -> null
    }
}

/** Trigger once per low-health episode, never on each database update. */
class MedicalController {
    var autoStimpakEnabled = false
    var threshold = 0.35
    private var used = false

    fun shouldUse(player: PlayerState, available: Boolean): Boolean {
        if (player.maxHp <= 0 || player.hp <= 0) return false
        val low = player.hp / player.maxHp <= threshold
        if (!low) used = false
        if (!autoStimpakEnabled || used || !low || !available) return false
        used = true
        return true
    }
}
