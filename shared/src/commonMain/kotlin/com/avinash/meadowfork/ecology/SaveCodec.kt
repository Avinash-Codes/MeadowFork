package com.avinash.meadowfork.ecology

class SavedWorld(
    val name: String,
    val config: WorldConfig,
    val log: List<TimedIntervention>,
    val ticks: Int,
    val catalogVersion: Int = SpeciesCatalog.VERSION,
    val counts: List<Pair<String, Int>> = emptyList(),
    val savedAtMillis: Long = 0L,
) {
    val day: Int get() = ticks / Eco.HOURS_PER_DAY
    val needsCatalogWarning: Boolean get() = catalogVersion != SpeciesCatalog.VERSION
}

class SaveLibrary(val saves: List<SavedWorld>, val unreadable: List<String>)

object SaveCodec {
    const val FORMAT = 1
    const val MAX_DAYS = 5000
    private const val HEADER = "meadowfork-ecosystem"
    private const val SEPARATOR = "---"
    private const val MAX_TICKS = Eco.HOURS_PER_DAY * MAX_DAYS

    fun canSave(world: World): Boolean = world.tick in 0..MAX_TICKS

    fun capture(world: World, name: String, savedAtMillis: Long = 0L): SavedWorld {
        requireSupportedAge(world.tick)
        return SavedWorld(
            clean(name).ifBlank { world.config.name },
            world.config,
            world.log.toList(),
            world.tick,
            counts = SpeciesCatalog.all.map { it.id to world.count(it) }.filter { it.second > 0 },
            savedAtMillis = savedAtMillis,
        )
    }

    fun restore(saved: SavedWorld): World {
        requireSupportedAge(saved.ticks)
        return EcoEngine.replay(saved.config.copy(name = saved.name), saved.log, saved.ticks)
    }

    fun encode(saves: List<SavedWorld>, unreadable: List<String> = emptyList()): String =
        (saves.map(::encodeOne) + unreadable).joinToString("\n$SEPARATOR\n")

    fun read(text: String): SaveLibrary {
        val saves = ArrayList<SavedWorld>()
        val unreadable = ArrayList<String>()
        for (block in text.split("\n$SEPARATOR\n").filter { it.isNotBlank() }) {
            val save = runCatching { decodeOne(block) }.getOrNull()
            if (save == null) unreadable += block else saves += save
        }
        return SaveLibrary(saves, unreadable)
    }

    private fun encodeOne(save: SavedWorld): String {
        requireSupportedAge(save.ticks)
        return listOf(
            "$HEADER $FORMAT",
            "catalog=${save.catalogVersion}",
            "name=${clean(save.name)}",
            "environment=${save.config.environmentId}",
            "seed=${save.config.seed}",
            "vegetation=${save.config.vegetationPercent}",
            "water=${save.config.waterPercent}",
            "season=${save.config.startSeason}",
            "rules=${save.config.rules}",
            "founders=" + save.config.founders.joinToString(",") { "${it.first}:${it.second}" },
            "ticks=${save.ticks}",
            "log=" + save.log.joinToString(";") { "${it.tick}:${encode(it.intervention)}" },
            "counts=" + save.counts.joinToString(",") { "${it.first}:${it.second}" },
            "saved=${save.savedAtMillis}",
        ).joinToString("\n")
    }

    fun decode(text: String): List<SavedWorld> = read(text).saves

    private fun decodeOne(block: String): SavedWorld? {
        val lines = block.trim().lines()
        if (lines.firstOrNull() != "$HEADER $FORMAT") return null
        val fields = lines.drop(1).associate { line ->
            val split = line.indexOf('=')
            require(split > 0)
            line.substring(0, split) to line.substring(split + 1)
        }
        val environment = fields.getValue("environment")
        Environments.get(environment)
        val founders = fields.getValue("founders").split(",").filter { it.isNotBlank() }.map { entry ->
            val (id, count) = entry.split(":")
            SpeciesCatalog.get(id)
            require(count.toInt() in 1..Eco.MAX_ANIMALS)
            id to count.toInt()
        }
        val log = fields.getValue("log").split(";").filter { it.isNotBlank() }.map { entry ->
            val split = entry.indexOf(':')
            TimedIntervention(entry.substring(0, split).toInt(), decodeIntervention(entry.substring(split + 1)))
        }
        val config = WorldConfig(
            name = fields.getValue("name"),
            environmentId = environment,
            seed = fields.getValue("seed").toLong(),
            founders = founders,
            vegetationPercent = fields.getValue("vegetation").toInt(),
            waterPercent = fields.getValue("water").toInt(),
            startSeason = fields.getValue("season").toInt(),
            rules = fields["rules"]?.toInt() ?: 1,
        )
        val ticks = fields.getValue("ticks").toInt()
        require(config.seed >= 0 && ticks in 0..MAX_TICKS && config.rules in 1..Eco.RULES)
        require(config.vegetationPercent in 20..200 && config.waterPercent in 5..200 && config.startSeason in 0..3)
        require(log.all { it.tick in 0..ticks })
        require(log.zipWithNext().all { (before, after) -> before.tick <= after.tick })
        val counts = fields["counts"].orEmpty().split(",").filter { it.isNotBlank() }.mapNotNull { entry ->
            val (id, count) = entry.split(":")
            SpeciesCatalog.find(id)?.let { it.id to count.toInt().coerceIn(0, Eco.MAX_ANIMALS) }
        }
        val saved = fields["saved"]?.toLongOrNull() ?: 0L
        return SavedWorld(config.name, config, log, ticks, fields.getValue("catalog").toInt(), counts, saved)
    }

    private fun encode(intervention: Intervention): String = when (intervention) {
        is AddAnimals -> "add:${intervention.speciesId}:${intervention.count}"
        is RemoveSpecies -> "remove:${intervention.speciesId}"
        is SetDrought -> "drought:${if (intervention.active) 1 else 0}"
        is ScaleWater -> "water:${intervention.percent}"
        is ScaleVegetation -> "vegetation:${intervention.percent}"
    }

    private fun decodeIntervention(text: String): Intervention {
        val parts = text.split(":")
        require(parts.size == if (parts[0] == "add") 3 else 2)
        return when (parts[0]) {
            "add" -> AddAnimals(
                SpeciesCatalog.get(parts[1]).id,
                parts[2].toInt().also { require(it in 1..Eco.MAX_ANIMALS) },
            )
            "remove" -> RemoveSpecies(SpeciesCatalog.get(parts[1]).id)
            "drought" -> SetDrought(parts[1].also { require(it == "0" || it == "1") } == "1")
            "water" -> ScaleWater(parts[1].toInt().also { require(it in 1..400) })
            "vegetation" -> ScaleVegetation(parts[1].toInt().also { require(it in 1..400) })
            else -> error("Unknown intervention ${parts[0]}")
        }
    }

    private fun requireSupportedAge(ticks: Int) {
        require(ticks in 0..MAX_TICKS) {
            "Saves support ages from 0 to $MAX_DAYS model days. This world is outside that range."
        }
    }

    private fun clean(name: String): String = name.replace('\n', ' ').replace('\r', ' ').trim().take(40)
}
