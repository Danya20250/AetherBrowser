package com.himinima.aetherbrowser

import java.time.LocalDate

data class PopularQuery(
    val title: String,
    val url: String,
    val topic: Interest
)

/**
 * Подборка заголовков статей по выбранным интересам.
 * Каждый день подборка сдвигается, поэтому карточки не повторяются изо дня в день.
 */
object PopularQueries {
    fun today(
        selected: Set<Interest>,
        language: String = Loc.current,
        day: Long = LocalDate.now().toEpochDay()
    ): List<PopularQuery> {
        val lang = when (language) {
            "en" -> "en"
            "es" -> "es"
            else -> "ru"
        }
        val pools = ARTICLES[lang] ?: ARTICLES.getValue("ru")
        val topics = selected.sortedBy { it.ordinal }.ifEmpty { Interest.entries.toList() }
        val result = mutableListOf<PopularQuery>()
        val seen = mutableSetOf<String>()

        for (round in 0 until 6) {
            for (topic in topics) {
                if (result.size >= 4) break
                val pool = pools[topic] ?: continue
                val index = Math.floorMod((day + topic.ordinal * 3L + round).toInt(), pool.size)
                val article = pool[index]
                if (seen.add(article.url)) {
                    result += PopularQuery(article.title, article.url, topic)
                }
            }
            if (result.size >= 4) break
        }
        return result
    }

    private data class Article(val title: String, val url: String)

    private val RU: Map<Interest, List<Article>> = mapOf(
        Interest.TECH to listOf(
            Article("Четыре месяца с LM Studio Bionic: обзор ИИ-агента", "https://habr.com/ru/articles/1127374/"),
            Article("Сплиттер для АБ-тестов изнутри", "https://habr.com/ru/articles/1127448/"),
            Article("Почему в 2027 году мы всё ещё пользуемся Ramus?", "https://habr.com/ru/articles/1127446/"),
            Article("Как поменять device-mode в Mikrotik hap ac2", "https://habr.com/ru/articles/1127444/")
        ),
        Interest.GAMES to listOf(
            Article("Энциклопедия игр для Радио-86РК", "https://habr.com/ru/articles/1127250/"),
            Article("Новогодний режим (Y/N): обзор пасхалок", "https://habr.com/ru/companies/ispsystem/articles/1127232/"),
            Article("Полностью рабочая коза, проверено программистами", "https://habr.com/ru/articles/1127022/"),
            Article("В поиске ботов на Twitch", "https://habr.com/ru/articles/1127126/")
        ),
        Interest.SPORT to listOf(
            Article("Почеттино о Шоу и Магуайре", "https://www.sports.ru/football/1117534316-maurisio-pochettino-ya-ochen-dovolen-shou-i-maguajrom-esli-lyuk-zdorov.html"),
            Article("Алиса Двоеглазова: 2026 год научил не сдаваться", "https://www.sports.ru/figure-skating/1117534307-alisa-dvoeglazova-2026-god-byl-odnim-iz-samyx-slozhnyx-v-moej-zhizni-n.html"),
            Article("Чемпионат Англии: «Лидс» примет «Эвертон»", "https://www.sports.ru/football/1117533653-chempionat-anglii-lids-primet-everton-brajton-manchester-yunajted.html"),
            Article("United Cup: Швейцария играет с Польшей", "https://www.sports.ru/tennis/1117533208-united-cup-2027-rezultaty-pervogo-tura-gruppovogo-etapa.html")
        ),
        Interest.MOVIES to listOf(
            Article("Премьеры января 2027", "https://www.kinopoisk.ru/premiere/"),
            Article("250 лучших фильмов по версии «Кинопоиска»", "https://www.kinopoisk.ru/lists/m_act%5Btop%5D/250/"),
            Article("Кинематограф", "https://ru.wikipedia.org/wiki/Кинематограф"),
            Article("Сериал", "https://ru.wikipedia.org/wiki/Сериал")
        ),
        Interest.MUSIC to listOf(
            Article("Умер участник Los Lobos Луи Перес", "https://www.intermedia.ru/news/409134"),
            Article("Леонид Агутин поздравил балбесов с Новым годом", "https://www.intermedia.ru/news/409133"),
            Article("Новогодний кринж: мюзиклы из нулевых", "https://www.intermedia.ru/news/409083"),
            Article("Сегодня 85 лет Сергею Шакурову", "https://www.intermedia.ru/news/409090")
        ),
        Interest.SCIENCE to listOf(
            Article("Квадрантиды и суперлуние", "https://nplus1.ru/blog/2027/01/01/astrocast-january"),
            Article("Искристая физика", "https://nplus1.ru/blog/2026/12/31/burning-sparklers-for-science"),
            Article("Обретенное время", "https://nplus1.ru/material/2026/12/31/smell-resurrects-the-past"),
            Article("Физики поспорили о природе события LZ", "https://nplus1.ru/news/2026/12/30/lz-event-as-higgsino")
        ),
        Interest.TRAVEL to listOf(
            Article("Туризм и путешествия", "https://ru.wikipedia.org/wiki/Туризм"),
            Article("Золотое кольцо России", "https://ru.wikipedia.org/wiki/Золотое_кольцо"),
            Article("Байкал", "https://ru.wikipedia.org/wiki/Байкал"),
            Article("Всемирное наследие", "https://ru.wikipedia.org/wiki/Всемирное_наследие")
        ),
        Interest.FOOD to listOf(
            Article("Рецепты на каждый день", "https://eda.ru/recepty"),
            Article("Русская кухня", "https://ru.wikipedia.org/wiki/Русская_кухня"),
            Article("Макаронные изделия", "https://ru.wikipedia.org/wiki/Макаронные_изделия"),
            Article("Кофе", "https://ru.wikipedia.org/wiki/Кофе")
        )
    )

    private val EN: Map<Interest, List<Article>> = mapOf(
        Interest.TECH to listOf(
            Article("Artificial intelligence", "https://en.wikipedia.org/wiki/Artificial_intelligence"),
            Article("Android (operating system)", "https://en.wikipedia.org/wiki/Android_(operating_system)"),
            Article("Internet access", "https://en.wikipedia.org/wiki/Internet_access"),
            Article("Smartphone", "https://en.wikipedia.org/wiki/Smartphone")
        ),
        Interest.GAMES to listOf(
            Article("Video game", "https://en.wikipedia.org/wiki/Video_game"),
            Article("Esports", "https://en.wikipedia.org/wiki/Esports"),
            Article("Minecraft", "https://en.wikipedia.org/wiki/Minecraft"),
            Article("Game design", "https://en.wikipedia.org/wiki/Game_design")
        ),
        Interest.SPORT to listOf(
            Article("Association football", "https://en.wikipedia.org/wiki/Association_football"),
            Article("Olympic Games", "https://en.wikipedia.org/wiki/Olympic_Games"),
            Article("Basketball", "https://en.wikipedia.org/wiki/Basketball"),
            Article("Tennis", "https://en.wikipedia.org/wiki/Tennis")
        ),
        Interest.MOVIES to listOf(
            Article("Film", "https://en.wikipedia.org/wiki/Film"),
            Article("Academy Awards", "https://en.wikipedia.org/wiki/Academy_Awards"),
            Article("Television series", "https://en.wikipedia.org/wiki/Television_series"),
            Article("Cinema of the United States", "https://en.wikipedia.org/wiki/Cinema_of_the_United_States")
        ),
        Interest.MUSIC to listOf(
            Article("Music", "https://en.wikipedia.org/wiki/Music"),
            Article("Pop music", "https://en.wikipedia.org/wiki/Pop_music"),
            Article("Jazz", "https://en.wikipedia.org/wiki/Jazz"),
            Article("Music festival", "https://en.wikipedia.org/wiki/Music_festival")
        ),
        Interest.SCIENCE to listOf(
            Article("Science", "https://en.wikipedia.org/wiki/Science"),
            Article("Outer space", "https://en.wikipedia.org/wiki/Outer_space"),
            Article("Quantum computing", "https://en.wikipedia.org/wiki/Quantum_computing"),
            Article("Climate change", "https://en.wikipedia.org/wiki/Climate_change")
        ),
        Interest.TRAVEL to listOf(
            Article("Tourism", "https://en.wikipedia.org/wiki/Tourism"),
            Article("Golden Ring", "https://en.wikipedia.org/wiki/Golden_Ring"),
            Article("Lake Baikal", "https://en.wikipedia.org/wiki/Lake_Baikal"),
            Article("Backpacking (travel)", "https://en.wikipedia.org/wiki/Backpacking_(travel)")
        ),
        Interest.FOOD to listOf(
            Article("Russian cuisine", "https://en.wikipedia.org/wiki/Russian_cuisine"),
            Article("Pasta", "https://en.wikipedia.org/wiki/Pasta"),
            Article("Coffee", "https://en.wikipedia.org/wiki/Coffee"),
            Article("Dessert", "https://en.wikipedia.org/wiki/Dessert")
        )
    )

    private val ES: Map<Interest, List<Article>> = mapOf(
        Interest.TECH to listOf(
            Article("Inteligencia artificial", "https://es.wikipedia.org/wiki/Inteligencia_artificial"),
            Article("Android", "https://es.wikipedia.org/wiki/Android"),
            Article("Acceso a Internet", "https://es.wikipedia.org/wiki/Acceso_a_Internet"),
            Article("Teléfono inteligente", "https://es.wikipedia.org/wiki/Tel%C3%A9fono_inteligente")
        ),
        Interest.GAMES to listOf(
            Article("Videojuego", "https://es.wikipedia.org/wiki/Videojuego"),
            Article("Deporte electrónico", "https://es.wikipedia.org/wiki/Deporte_electr%C3%B3nico"),
            Article("Minecraft", "https://es.wikipedia.org/wiki/Minecraft"),
            Article("Diseño de videojuegos", "https://es.wikipedia.org/wiki/Dise%C3%B1o_de_videojuegos")
        ),
        Interest.SPORT to listOf(
            Article("Fútbol", "https://es.wikipedia.org/wiki/F%C3%BAtbol"),
            Article("Juegos Olímpicos", "https://es.wikipedia.org/wiki/Juegos_Ol%C3%ADmpicos"),
            Article("Baloncesto", "https://es.wikipedia.org/wiki/Baloncesto"),
            Article("Tenis", "https://es.wikipedia.org/wiki/Tenis")
        ),
        Interest.MOVIES to listOf(
            Article("Cine", "https://es.wikipedia.org/wiki/Cine"),
            Article("Premios Óscar", "https://es.wikipedia.org/wiki/Premios_%C3%93scar"),
            Article("Serie de televisión", "https://es.wikipedia.org/wiki/Serie_de_televisi%C3%B3n"),
            Article("Cine de Estados Unidos", "https://es.wikipedia.org/wiki/Cine_de_Estados_Unidos")
        ),
        Interest.MUSIC to listOf(
            Article("Música", "https://es.wikipedia.org/wiki/M%C3%BAsica"),
            Article("Pop", "https://es.wikipedia.org/wiki/Pop"),
            Article("Jazz", "https://es.wikipedia.org/wiki/Jazz"),
            Article("Festival de música", "https://es.wikipedia.org/wiki/Festival_de_m%C3%BAsica")
        ),
        Interest.SCIENCE to listOf(
            Article("Ciencia", "https://es.wikipedia.org/wiki/Ciencia"),
            Article("Espacio exterior", "https://es.wikipedia.org/wiki/Espacio_exterior"),
            Article("Computación cuántica", "https://es.wikipedia.org/wiki/Computaci%C3%B3n_cu%C3%A1ntica"),
            Article("Cambio climático", "https://es.wikipedia.org/wiki/Cambio_clim%C3%A1tico")
        ),
        Interest.TRAVEL to listOf(
            Article("Turismo", "https://es.wikipedia.org/wiki/Turismo"),
            Article("Anillo de Oro", "https://es.wikipedia.org/wiki/Anillo_de_Oro"),
            Article("Lago Baikal", "https://es.wikipedia.org/wiki/Lago_Baikal"),
            Article("Mochilero", "https://es.wikipedia.org/wiki/Mochilero")
        ),
        Interest.FOOD to listOf(
            Article("Gastronomía de Rusia", "https://es.wikipedia.org/wiki/Gastronom%C3%ADa_de_Rusia"),
            Article("Pasta", "https://es.wikipedia.org/wiki/Pasta"),
            Article("Café", "https://es.wikipedia.org/wiki/Caf%C3%A9"),
            Article("Postre", "https://es.wikipedia.org/wiki/Postre")
        )
    )

    private val ARTICLES: Map<String, Map<Interest, List<Article>>> = mapOf(
        "ru" to RU,
        "en" to EN,
        "es" to ES
    )
}
