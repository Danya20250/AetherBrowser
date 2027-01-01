package com.himinima.aetherbrowser

import android.content.Context
import android.content.res.Configuration
import com.himinima.aetherbrowser.data.Settings
import java.util.Locale

enum class AppLanguage(val id: String, val label: String) {
    SYSTEM("system", "Системный"),
    RUSSIAN("ru", "Русский"),
    ENGLISH("en", "English"),
    SPANISH("es", "Español")
}

/** Простой runtime-перевод интерфейса. Строки-ключи — русские оригиналы из макета. */
object Loc {
    @Volatile
    var current: String = "ru"
        private set

    fun init(context: Context) {
        current = resolve(context, Settings.appLanguage)
    }

    fun apply(context: Context, languageId: String) {
        current = resolve(context, languageId)
    }

    private fun resolve(context: Context, preference: String): String {
        if (preference == "en" || preference == "es" || preference == "ru") return preference
        val lang = Locale.getDefault().language
        return when {
            lang.startsWith("en") -> "en"
            lang.startsWith("es") -> "es"
            lang.startsWith("ru") -> "ru"
            else -> {
                val locales = context.resources.configuration.locales
                val system = if (locales.isEmpty) lang else locales.get(0).language
                when {
                    system.startsWith("en") -> "en"
                    system.startsWith("es") -> "es"
                    else -> "ru"
                }
            }
        }
    }

    fun translate(text: String): String {
        if (current == "ru" || text.isEmpty()) return text
        val map = if (current == "es") ES else EN
        map[text]?.let { return it }
        if (current == "es") EN[text]?.let { return it }
        return patternTranslate(text, current)
    }

    private fun patternTranslate(text: String, lang: String): String {
        val en = lang == "en"
        return when {
            text.startsWith("Привет, ") -> if (en) "Hello, ${text.removePrefix("Привет, ")}"
                else "Hola, ${text.removePrefix("Привет, ")}"
            text.startsWith("Поиск в ") -> if (en) "Search in ${text.removePrefix("Поиск в ")}"
                else "Buscar en ${text.removePrefix("Поиск в ")}"
            text.startsWith("Пароль сохранён: ") -> if (en) "Password saved: ${text.removePrefix("Пароль сохранён: ")}"
                else "Contraseña guardada: ${text.removePrefix("Пароль сохранён: ")}"
            text.startsWith("Пароль сохранён для ") -> if (en) "Password saved for ${text.removePrefix("Пароль сохранён для ")}"
                else "Contraseña guardada para ${text.removePrefix("Пароль сохранён для ")}"
            text.startsWith("Записи удаляются автоматически через ") && text.endsWith(" мин.") -> {
                val n = text.removePrefix("Записи удаляются автоматически через ").removeSuffix(" мин.")
                if (en) "Entries are deleted automatically after $n min." else "Las entradas se eliminan automáticamente después de $n min."
            }
            text.contains(" правил)") && text.startsWith("Встроенный фильтр uBlock") -> {
                val n = text.substringAfter("uBlock (").substringBefore(" правил)")
                if (en) "Built-in uBlock filter ($n rules)" else "Filtro uBlock integrado ($n reglas)"
            }
            text.startsWith("Файл «") && text.contains("» будет удалён") -> {
                val name = text.substringAfter("«").substringBefore("»")
                if (en) "File \"$name\" will be permanently deleted from the device."
                else "El archivo \"$name\" se eliminará permanentemente del dispositivo."
            }
            text.startsWith("Установлена версия ") -> {
                val version = text.removePrefix("Установлена версия ")
                if (en) "Installed version $version" else "Versión instalada $version"
            }
            text.startsWith("Версия ") && text.contains(" · у вас ") -> {
                val version = text.removePrefix("Версия ").substringBefore(" · у вас ")
                val current = text.substringAfter(" · у вас ")
                if (en) "Version $version · you have $current" else "Versión $version · tienes $current"
            }
            text == "Привет" -> if (en) "Hello" else "Hola"
            Regex("^\\d+ (мин|ч|дн)$").matches(text) -> {
                val n = text.substringBefore(" ")
                val unit = text.substringAfter(" ")
                if (en) when (unit) {
                    "мин" -> "$n min"
                    "ч" -> "$n h"
                    else -> "$n d"
                } else when (unit) {
                    "мин" -> "$n min"
                    "ч" -> "$n h"
                    else -> "$n d"
                }
            }
            else -> text
        }
    }
}

private val EN = mapOf(
    "Системный" to "System",
    "Русский" to "Russian",
    // Главная
    "Привет" to "Hello",
    "Инкогнито" to "Incognito",
    "Закладки" to "Bookmarks",
    "Режим ИИ" to "AI mode",
    "Google с ответами ИИ" to "Google with AI answers",
    "Голосовой ввод" to "Voice input",
    "Найти" to "Search",
    "Страница недоступна" to "Page unavailable",
    "Нет интернета" to "No internet",
    "Проверьте подключение и попробуйте снова" to "Check your connection and try again",
    "Попробовать снова" to "Try again",
    "Всё равно остаться" to "Continue anyway",
    "На главную" to "Go home",
    "Небезопасное соединение" to "Insecure connection",
    "Не удалось загрузить страницу" to "Could not load page",
    "Страница не найдена" to "Page not found",
    "Доступ запрещён" to "Access denied",
    "Ошибка сервера" to "Server error",
    "Поиск или адрес" to "Search or address",
    "Что найти?" to "What to search?",
    "Менеджер паролей" to "Password manager",
    "Скрыть" to "Hide",
    "Заполнить" to "Fill",
    // Шапка и меню
    "Загрузки" to "Downloads",
    "Вкладки" to "Tabs",
    "История" to "History",
    "Новая вкладка" to "New tab",
    "Обновить" to "Reload",
    "Обновить страницу" to "Reload page",
    "На главную" to "Home",
    "Назад" to "Back",
    "Вперёд" to "Forward",
    "Перевод страницы" to "Translate page",
    "Настройки" to "Settings",
    "Меню" to "Menu",
    "Перевод" to "Translate",
    "Домой" to "Home",
    "Инструменты" to "Tools",
    "Предыдущее" to "Previous",
    "Следующее" to "Next",
    "Закрыть поиск" to "Close search",
    "Закрыть" to "Close",
    "Закладка" to "Bookmark",
    "Поделиться" to "Share",
    "начата" to "started",
    // Действия со ссылкой
    "Действия со ссылкой" to "Link actions",
    "Действия с изображением" to "Image actions",
    "Копировать ссылку" to "Copy link",
    "Открыть в новой вкладке" to "Open in new tab",
    "Открыть здесь" to "Open here",
    "Ссылка скопирована" to "Link copied",
    "Ссылка" to "Link",
    // Загрузка
    "Скачать файл" to "Download file",
    "Имя файла" to "File name",
    "Скачать" to "Download",
    "Отмена" to "Cancel",
    // Настройки
    "Поиск" to "Search",
    "Шапка" to "Header",
    "Действие при удержании" to "Hold action",
    "Долгое нажатие на левую кнопку шапки и подсказка" to "Long press on the left header button shows the action and hint",
    "Оформление" to "Appearance",
    "Тема как в системе" to "Follow system theme",
    "Автоматически за системным оформлением" to "Automatically follow system appearance",
    "Тёмная тема" to "Dark theme",
    "Ручной выбор оформления" to "Manual appearance",
    "Тёмная тема сайтов" to "Dark theme for sites",
    "Затемнять светлые страницы, включая Google" to "Darken light pages, including Google",
    "Закладки на главной" to "Bookmarks on home",
    "Показывать закладки под приветствием" to "Show bookmarks under the greeting",
    "Тактильная отдача" to "Haptic feedback",
    "Вибрация при нажатии кнопок" to "Vibration when pressing buttons",
    "Сайты" to "Sites",
    "Режим как на ПК" to "Desktop mode",
    "Полная версия сайтов" to "Full website version",
    "Выключение ломает часть сайтов" to "Disabling breaks some sites",
    "Загружать картинки" to "Load images",
    "Выключение ускоряет загрузку" to "Disabling speeds up loading",
    "Приватность" to "Privacy",
    "Блокировка рекламы" to "Ad blocking",
    "Сохранять историю" to "Save history",
    "Выключено — история не пишется вовсе" to "Off — history is not recorded at all",
    "Жизнь истории" to "History lifetime",
    "Автоудаление записей" to "Auto-delete entries",
    "Жизнь вкладок" to "Tabs lifetime",
    "Вкладки закрываются автоматически" to "Tabs close automatically",
    "Никогда" to "Never",
    "Язык перевода" to "Translation language",
    "По умолчанию для страниц" to "Default for pages",
    "Данные" to "Data",
    "Браузер по умолчанию" to "Default browser",
    "Сделать браузером по умолчанию" to "Set as default browser",
    "Ссылки из других приложений открываются здесь" to "Links from other apps open here",
    "Ссылки из мессенджеров и почты будут открываться в Aether" to "Links from messengers and mail will open in Aether",
    "Очистить историю, закладки и вкладки" to "Clear history, bookmarks and tabs",
    "Удалить данные?" to "Delete data?",
    "История, закладки и вкладки будут стёрты без возможности восстановления." to "History, bookmarks and tabs will be permanently erased.",
    "Удалить" to "Delete",
    "Выберите Aether Browser в списке браузеров по умолчанию" to "Choose Aether Browser in the default browser list",
    "Язык приложения" to "App language",
    "Язык" to "Language",
    "ПОИСК" to "SEARCH",
    "ШАПКА" to "HEADER",
    "ОФОРМЛЕНИЕ" to "APPEARANCE",
    "САЙТЫ" to "SITES",
    "ПРИВАТНОСТЬ" to "PRIVACY",
    "ПЕРЕВОД" to "TRANSLATION",
    "ЯЗЫК" to "LANGUAGE",
    "ДАННЫЕ" to "DATA",
    "Масштаб страниц" to "Page zoom",
    "Как сайты отображаются в браузере" to "How pages are displayed",
    "очищается каждый час" to "cleared hourly",
    "сбрасываются раз в сутки" to "reset daily",
    // Обновления
    "Обновления" to "Updates",
    "ОБНОВЛЕНИЯ" to "UPDATES",
    "Выключено" to "Off",
    "Раз в день" to "Once a day",
    "Раз в неделю" to "Once a week",
    "Проверить обновления" to "Check for updates",
    "Проверяю…" to "Checking…",
    "У вас последняя версия" to "You have the latest version",
    "Не удалось проверить обновления" to "Could not check for updates",
    "Доступно обновление" to "Update available",
    "Что нового" to "What's new",
    "Позже" to "Later",
    // Интересы и популярные запросы
    "Технологии" to "Technology",
    "Игры" to "Games",
    "Спорт" to "Sports",
    "Кино и сериалы" to "Movies & TV",
    "Музыка" to "Music",
    "Наука" to "Science",
    "Путешествия" to "Travel",
    "Еда" to "Food",
    "Что тебе интересно?" to "What are you interested in?",
    "Выбери темы — будем показывать популярные запросы каждый день" to "Pick topics — we'll show popular queries every day",
    "Выбери темы — будем показывать заголовки статей каждый день" to "Pick topics — we'll show article headlines every day",
    "Готово" to "Done",
    // Onboarding
    "Пропустить" to "Skip",
    "Дальше" to "Next",
    "Сохранить имя" to "Save name",
    "Начать" to "Start",
    "Добро пожаловать" to "Welcome",
    "Быстрый браузер, который уважает твоё время и приватность" to "A fast browser that respects your time and privacy",
    "Без рекламы" to "No ads",
    "Чистые страницы" to "Clean pages",
    "Без истории и следов" to "No history or traces",
    "Автоочистка" to "Auto cleanup",
    "История исчезает сама" to "History disappears on its own",
    "Свой поиск" to "Your search",
    "Google, Яндекс, DDG" to "Google, Yandex, DDG",
    "Настроить всё можно в любой момент" to "Everything can be changed anytime",
    "Как тебя зовут?" to "What's your name?",
    "Имя появится на главной странице" to "Your name will appear on the home page",
    "Твоё имя" to "Your name",
    "Можно пропустить — имя всегда можно ввести позже" to "You can skip — you can enter your name later",
    "Всё готово!" to "All set!",
    "Приватность и быстрый поиск уже настроены.\nОстальное можно изменить в настройках." to "Privacy and fast search are ready.\nYou can change the rest in Settings.",
    "Подсказка: маскота можно тянуть пальцем" to "Tip: you can drag the mascot with your finger",
    // Списки
    "Записи удаляются автоматически через 60 мин." to "Entries are deleted automatically after 60 min.",
    "История пуста" to "History is empty",
    "Всё, что было раньше, уже удалено по таймеру." to "Everything older has already been deleted by the timer.",
    "Нет закладок" to "No bookmarks",
    "Нажмите на значок закладки рядом с адресной строкой, чтобы сохранить страницу." to "Tap the bookmark icon next to the address bar to save a page.",
    // Прочее
    "Я" to "Y",
    "Аудио" to "Audio",
    "Пауза" to "Pause",
    "Играть" to "Play",
    "Очистить" to "Clear"
)

private val ES = mapOf(
    "Системный" to "Sistema",
    "Русский" to "Ruso",
    "Привет" to "Hola",
    "Инкогнито" to "Incógnito",
    "Закладки" to "Marcadores",
    "Режим ИИ" to "Modo IA",
    "Google с ответами ИИ" to "Google con respuestas de IA",
    "Голосовой ввод" to "Entrada de voz",
    "Найти" to "Buscar",
    "Страница недоступна" to "Página no disponible",
    "Нет интернета" to "Sin internet",
    "Проверьте подключение и попробуйте снова" to "Comprueba la conexión e inténtalo de nuevo",
    "Попробовать снова" to "Reintentar",
    "Всё равно остаться" to "Continuar de todos modos",
    "На главную" to "Ir al inicio",
    "Небезопасное соединение" to "Conexión no segura",
    "Не удалось загрузить страницу" to "No se pudo cargar la página",
    "Страница не найдена" to "Página no encontrada",
    "Доступ запрещён" to "Acceso denegado",
    "Ошибка сервера" to "Error del servidor",
    "Поиск или адрес" to "Buscar o dirección",
    "Что найти?" to "¿Qué buscar?",
    "Менеджер паролей" to "Gestor de contraseñas",
    "Скрыть" to "Ocultar",
    "Заполнить" to "Rellenar",
    "Загрузки" to "Descargas",
    "Вкладки" to "Pestañas",
    "История" to "Historial",
    "Новая вкладка" to "Nueva pestaña",
    "Обновить" to "Actualizar",
    "Обновить страницу" to "Actualizar página",
    "На главную" to "Inicio",
    "Назад" to "Atrás",
    "Вперёд" to "Adelante",
    "Перевод страницы" to "Traducir página",
    "Настройки" to "Ajustes",
    "Меню" to "Menú",
    "Перевод" to "Traducir",
    "Домой" to "Inicio",
    "Инструменты" to "Herramientas",
    "Предыдущее" to "Anterior",
    "Следующее" to "Siguiente",
    "Закрыть поиск" to "Cerrar búsqueda",
    "Закрыть" to "Cerrar",
    "Закладка" to "Marcador",
    "Поделиться" to "Compartir",
    "начата" to "iniciada",
    "Действия со ссылкой" to "Acciones del enlace",
    "Действия с изображением" to "Acciones de la imagen",
    "Копировать ссылку" to "Copiar enlace",
    "Открыть в новой вкладке" to "Abrir en nueva pestaña",
    "Открыть здесь" to "Abrir aquí",
    "Ссылка скопирована" to "Enlace copiado",
    "Ссылка" to "Enlace",
    "Скачать файл" to "Descargar archivo",
    "Имя файла" to "Nombre del archivo",
    "Скачать" to "Descargar",
    "Отмена" to "Cancelar",
    "Поиск" to "Buscar",
    "Шапка" to "Encabezado",
    "Действие при удержании" to "Acción al mantener",
    "Долгое нажатие на левую кнопку шапки и подсказка" to "Mantener pulsado el botón izquierdo muestra la acción y la pista",
    "Оформление" to "Apariencia",
    "Тема как в системе" to "Tema del sistema",
    "Автоматически за системным оформлением" to "Seguir automáticamente la apariencia del sistema",
    "Тёмная тема" to "Tema oscuro",
    "Ручной выбор оформления" to "Elegir apariencia manualmente",
    "Тёмная тема сайтов" to "Tema oscuro para sitios",
    "Затемнять светлые страницы, включая Google" to "Oscurecer páginas claras, incluido Google",
    "Закладки на главной" to "Marcadores en inicio",
    "Показывать закладки под приветствием" to "Mostrar marcadores bajo el saludo",
    "Тактильная отдача" to "Vibración táctil",
    "Вибрация при нажатии кнопок" to "Vibrar al pulsar botones",
    "Сайты" to "Sitios",
    "Режим как на ПК" to "Modo escritorio",
    "Полная версия сайтов" to "Versión completa de sitios",
    "Выключение ломает часть сайтов" to "Desactivarlo rompe algunos sitios",
    "Загружать картинки" to "Cargar imágenes",
    "Выключение ускоряет загрузку" to "Desactivarlo acelera la carga",
    "Приватность" to "Privacidad",
    "Блокировка рекламы" to "Bloqueo de anuncios",
    "Сохранять историю" to "Guardar historial",
    "Выключено — история не пишется вовсе" to "Desactivado: el historial no se guarda",
    "Жизнь истории" to "Duración del historial",
    "Автоудаление записей" to "Eliminar entradas automáticamente",
    "Жизнь вкладок" to "Duración de pestañas",
    "Вкладки закрываются автоматически" to "Las pestañas se cierran automáticamente",
    "Никогда" to "Nunca",
    "Язык перевода" to "Idioma de traducción",
    "По умолчанию для страниц" to "Predeterminado para páginas",
    "Данные" to "Datos",
    "Браузер по умолчанию" to "Navegador predeterminado",
    "Сделать браузером по умолчанию" to "Establecer como predeterminado",
    "Ссылки из других приложений открываются здесь" to "Los enlaces de otras apps se abren aquí",
    "Ссылки из мессенджеров и почты будут открываться в Aether" to "Los enlaces de mensajería y correo se abrirán en Aether",
    "Очистить историю, закладки и вкладки" to "Borrar historial, marcadores y pestañas",
    "Удалить данные?" to "¿Borrar datos?",
    "История, закладки и вкладки будут стёрты без возможности восстановления." to "El historial, los marcadores y las pestañas se borrarán sin posibilidad de recuperación.",
    "Удалить" to "Borrar",
    "Выберите Aether Browser в списке браузеров по умолчанию" to "Elige Aether Browser en la lista de navegadores predeterminados",
    "Язык приложения" to "Idioma de la aplicación",
    "Язык" to "Idioma",
    "ПОИСК" to "BUSCAR",
    "ШАПКА" to "ENCABEZADO",
    "ОФОРМЛЕНИЕ" to "APARIENCIA",
    "САЙТЫ" to "SITIOS",
    "ПРИВАТНОСТЬ" to "PRIVACIDAD",
    "ПЕРЕВОД" to "TRADUCCIÓN",
    "ЯЗЫК" to "IDIOMA",
    "ДАННЫЕ" to "DATOS",
    "Масштаб страниц" to "Zoom de páginas",
    "Как сайты отображаются в браузере" to "Cómo se muestran las páginas",
    "очищается каждый час" to "se borra cada hora",
    "сбрасываются раз в сутки" to "se reinician una vez al día",
    "Обновления" to "Actualizaciones",
    "ОБНОВЛЕНИЯ" to "ACTUALIZACIONES",
    "Выключено" to "Desactivado",
    "Раз в день" to "Una vez al día",
    "Раз в неделю" to "Una vez a la semana",
    "Проверить обновления" to "Buscar actualizaciones",
    "Проверяю…" to "Comprobando…",
    "У вас последняя версия" to "Tienes la última versión",
    "Не удалось проверить обновления" to "No se pudieron buscar actualizaciones",
    "Доступно обновление" to "Actualización disponible",
    "Что нового" to "Novedades",
    "Позже" to "Más tarde",
    // Интересы и популярные запросы
    "Технологии" to "Tecnología",
    "Игры" to "Juegos",
    "Спорт" to "Deportes",
    "Кино и сериалы" to "Cine y series",
    "Музыка" to "Música",
    "Наука" to "Ciencia",
    "Путешествия" to "Viajes",
    "Еда" to "Comida",
    "Что тебе интересно?" to "¿Qué te interesa?",
    "Выбери темы — будем показывать популярные запросы каждый день" to "Elige temas — mostraremos búsquedas populares cada día",
    "Выбери темы — будем показывать заголовки статей каждый день" to "Elige temas — mostraremos titulares de artículos cada día",
    "Готово" to "Listo",
    "Пропустить" to "Omitir",
    "Дальше" to "Siguiente",
    "Сохранить имя" to "Guardar nombre",
    "Начать" to "Empezar",
    "Добро пожаловать" to "Bienvenido",
    "Быстрый браузер, который уважает твоё время и приватность" to "Un navegador rápido que respeta tu tiempo y privacidad",
    "Без рекламы" to "Sin anuncios",
    "Чистые страницы" to "Páginas limpias",
    "Без истории и следов" to "Sin historial ni rastros",
    "Автоочистка" to "Limpieza automática",
    "История исчезает сама" to "El historial desaparece solo",
    "Свой поиск" to "Tu buscador",
    "Google, Яндекс, DDG" to "Google, Yandex, DDG",
    "Настроить всё можно в любой момент" to "Todo se puede cambiar en cualquier momento",
    "Как тебя зовут?" to "¿Cómo te llamas?",
    "Имя появится на главной странице" to "Tu nombre aparecerá en la página de inicio",
    "Твоё имя" to "Tu nombre",
    "Можно пропустить — имя всегда можно ввести позже" to "Puedes omitirlo: el nombre se puede introducir después",
    "Всё готово!" to "¡Todo listo!",
    "Приватность и быстрый поиск уже настроены.\nОстальное можно изменить в настройках." to "La privacidad y la búsqueda rápida ya están listas.\nEl resto se puede cambiar en Ajustes.",
    "Подсказка: маскота можно тянуть пальцем" to "Consejo: puedes arrastrar la mascota con el dedo",
    "История пуста" to "El historial está vacío",
    "Всё, что было раньше, уже удалено по таймеру." to "Todo lo anterior ya se eliminó por temporizador.",
    "Нет закладок" to "No hay marcadores",
    "Нажмите на значок закладки рядом с адресной строкой, чтобы сохранить страницу." to "Pulsa el icono de marcador junto a la barra de direcciones para guardar la página.",
    "Я" to "Y",
    "Аудио" to "Audio",
    "Пауза" to "Pausa",
    "Играть" to "Reproducir",
    "Очистить" to "Borrar"
)
