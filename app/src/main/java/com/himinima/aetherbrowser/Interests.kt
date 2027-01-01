package com.himinima.aetherbrowser

enum class Interest(val id: String, val title: String) {
    TECH("tech", "Технологии"),
    GAMES("games", "Игры"),
    SPORT("sport", "Спорт"),
    MOVIES("movies", "Кино и сериалы"),
    MUSIC("music", "Музыка"),
    SCIENCE("science", "Наука"),
    TRAVEL("travel", "Путешествия"),
    FOOD("food", "Еда");

    companion object {
        fun fromId(id: String): Interest? = entries.firstOrNull { it.id == id }
    }
}

object Interests {
    fun encode(values: Collection<Interest>): String =
        values.map { it.id }.distinct().sorted().joinToString(",")

    fun parse(raw: String): Set<Interest> =
        raw.split(',').mapNotNull { Interest.fromId(it.trim()) }.toSet()
}
