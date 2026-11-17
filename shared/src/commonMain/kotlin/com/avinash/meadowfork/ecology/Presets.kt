package com.avinash.meadowfork.ecology

class Preset(val id: String, val title: String, val blurb: String, val question: String, val config: WorldConfig)

object Presets {
    val all: List<Preset> = listOf(
        Preset(
            id = "savanna-classic",
            title = "Serengeti morning",
            blurb = "A lion pride, an elephant family and mixed herds around two waterholes.",
            question = "Who depends on whom? Watch where the animals gather as the dry season arrives.",
            config = WorldConfig(
                name = "Serengeti morning",
                environmentId = SpeciesCatalog.SAVANNA,
                seed = 7,
                founders = listOf("lion" to 3, "elephant" to 4, "zebra" to 18, "gazelle" to 14),
            ),
        ),
        Preset(
            id = "forest-classic",
            title = "Northern forest",
            blurb = "Wolves, deer, rabbits and foxes in a mosaic of woodland and glades.",
            question = "What happens to the rabbits and the grass when winter comes?",
            config = WorldConfig(
                name = "Northern forest",
                environmentId = SpeciesCatalog.TEMPERATE,
                seed = 11,
                founders = listOf("wolf" to 2, "deer" to 16, "rabbit" to 24, "fox" to 3),
            ),
        ),
        Preset(
            id = "last-waterhole",
            title = "The last waterhole",
            blurb = "The hot dry season with half the usual water. Thirsty herds, and elephants that drink deeply.",
            question = "Which species copes with scarce water, and which does not?",
            config = WorldConfig(
                name = "The last waterhole",
                environmentId = SpeciesCatalog.SAVANNA,
                seed = 21,
                founders = listOf("elephant" to 6, "zebra" to 18, "gazelle" to 12, "lion" to 2),
                waterPercent = 50,
                startSeason = 3,
            ),
        ),
        Preset(
            id = "too-many-lions",
            title = "Too many lions",
            blurb = "Eight lions and a small zebra herd. A challenge preset that is unlikely to stay balanced.",
            question = "How long can the prey support this many predators?",
            config = WorldConfig(
                name = "Too many lions",
                environmentId = SpeciesCatalog.SAVANNA,
                seed = 5,
                founders = listOf("lion" to 8, "zebra" to 12, "gazelle" to 10),
            ),
        ),
        Preset(
            id = "rabbit-boom",
            title = "Rabbits without predators",
            blurb = "Thirty rabbits, plenty of grass and nothing to hunt them.",
            question = "What finally limits a population when nothing eats it?",
            config = WorldConfig(
                name = "Rabbits without predators",
                environmentId = SpeciesCatalog.TEMPERATE,
                seed = 3,
                founders = listOf("rabbit" to 30, "deer" to 6),
            ),
        ),
        Preset(
            id = "lost-flock",
            title = "A flock on the savanna",
            blurb = "Farm sheep released among lions. Sheep are not native here, so this is a pure experiment.",
            question = "Which pressures hit a species outside its own habitat?",
            config = WorldConfig(
                name = "A flock on the savanna",
                environmentId = SpeciesCatalog.SAVANNA,
                seed = 9,
                founders = listOf("sheep" to 16, "lion" to 2, "zebra" to 8),
            ),
        ),
    )
}
