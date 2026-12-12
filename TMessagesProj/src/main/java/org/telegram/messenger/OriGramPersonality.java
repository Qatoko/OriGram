package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.SparseArray;
import java.util.HashMap;
import java.util.Locale;

/** Opt-in Russian UI personalities. A missing key always uses normal localization. */
public final class OriGramPersonality {
    private static final String[] NAMES = {"Обычный русский", "Ублюдок", "Няшка", "Пикми", "Скуф"};
    private static final HashMap<String, String[]> NATIVE = new HashMap<>();
    private static final SparseArray<String[]> NATIVE_IDS = new SparseArray<>();
    private static final HashMap<String, String[]> CLIENT = new HashMap<>();
    private static volatile int mode = -1;
    private static final String PREF = "personality";
    private OriGramPersonality() {}

    static {
        add(R.string.SavedMessages, "SavedMessages", "Склад хуйни", "Сокровищница ♡", "Наш тайничок", "Заначка");
        add(R.string.Contacts, "Contacts", "Список подозреваемых", "Дружочки", "Твои другие люди", "Знакомые");
        add(R.string.NewGroup, "NewGroup", "Собрать шайку", "Собрать дружочков", "А можно я тоже с вами?", "Собрать мужиков");
        add(R.string.NoResult, "NoResult", "Хуй там плавал", "Ничего не нашлось :с", "Я правда искала…", "Пусто, ё-моё");
        add(R.string.WaitingForNetwork, "WaitingForNetwork", "Интернет сдох", "Ждём интернетик…", "Интернет меня игнорит…", "Связи нет");
        add(R.string.Connecting, "Connecting", "Ща, блять…", "Соединяемся ♡", "Я почти подключилась…", "Щас подцепимся");
        add(R.string.Updating, "Updating", "Шевелю серверы", "Обновляшечки…", "Стараюсь ради тебя…", "Обновляется, ёпта");
        add(R.string.Archive, "Archive", "Свалка переписок", "Коробочка воспоминаний", "Те, кого ты бросил", "На антресоль");
        add(R.string.ArchivedChats, "ArchivedChats", "Свалка переписок", "Коробочка воспоминаний", "Те, кого ты бросил", "Антресоль");
        add(R.string.SelectChat, "SelectChat", "Выбери чат, гений", "Выбери чатик", "Кому это ты пишешь?", "Выбери, с кем болтать");
        add(R.string.SelectChats, "SelectChats", "Выбери чаты", "Выбери чатики", "Их несколько?..", "Выбери переписки");
        add(R.string.SearchMessages, "SearchMessages", "Перерыть сообщения", "Ищем буковки", "Что ты там ищешь?", "Поиск по переписке");
        add(R.string.Search, "Search", "Раскопки", "Поискушки", "Что ищешь, м?", "Поиск");
        add(R.string.MarkAsUnread, "MarkAsUnread", "Сделать вид, что не читал", "Оставить на потом", "Не заметил, да?..", "Не прочитано");
        add(R.string.MarkAsRead, "MarkAsRead", "Сделать вид, что всё прочитал", "Отметить прочитанным ♡", "Ну хоть прочитал…", "Прочитано");
        add(R.string.SendMessage, "SendMessage", "Отправить эту хуйню", "Послать сообщение ♡", "Напиши же…", "Кинуть сообщение");
        add(R.string.NewChannel, "NewChannel", "Открыть рупор", "Свой уютный канал", "Будешь популярным без меня?", "Завести канал");
        add(R.string.Poll, "Poll", "Народный допрос", "Голосовалочка", "А ты за меня проголосуешь?", "Опрос мужиков");
        add(R.string.SelectFile, "SelectFile", "Выбери барахло", "Выбери файлик", "Что мне принести?", "Выбери файл");
        add(R.string.UnknownError, "UnknownError", "Какая-то херня", "Ой, что-то пошло не так", "Это не я, честно…", "Хрен пойми что");
        add(R.string.Typing, "Typing", "Высерает мысль…", "Пишет буковки…", "Кому-то пишет…", "Строчит…");
        add(R.string.RecordingAudio, "RecordingAudio", "Записывает подкаст…", "Записывает голосочек…", "Записывает голосовое…", "Наговаривает…");
        add(R.string.SendingAudio, "SendingAudio", "Тащит аудио…", "Отправляет аудио ♡", "Отправляет аудио…", "Кидает аудио…");
        add(R.string.SendingPhoto, "SendingPhoto", "Тащит фотку…", "Отправляет фоточку…", "Отправляет фото…", "Кидает фотку…");
        add(R.string.SendingFile, "SendingFile", "Тащит барахло…", "Отправляет файлик…", "Отправляет файл…", "Кидает файл…");
        add(R.string.NoMessages, "NoMessages", "Тишина, аж охуеть", "Здесь пока тихонько ♡", "Никто ещё не написал…", "Тишина пока");
        add(R.string.EditMessage, "EditMessage", "Переписать свой высер", "Поправить сообщение", "Передумал, да?", "Поправить сообщение");
        add(R.string.TextCopied, "TextCopied", "Текст спизжен в буфер", "Текст скопирован ♡", "Я сохранила текст для тебя", "Текст в буфере");
        add(R.string.SendWithoutSound, "SendWithoutSound", "Отправить без палева", "Отправить тихонечко", "Отправлю тихо, не помешаю", "Кинуть без звука");
        add(R.string.ScheduleMessage, "ScheduleMessage", "Отложить отправку", "Отправить попозже ♡", "Напишем потом?..", "Отложить сообщение");
        add(R.string.MessageCopied, "MessageCopied", "Сообщение спизжено в буфер", "Сообщение скопировано ♡", "Скопировала для тебя", "Сообщение в буфере");
        add(R.string.Reply, "Reply", "Ответить, раз уж спросили", "Ответить ♡", "Ответь же…", "Ответить");
        add(R.string.SelectContact, "SelectContact", "Выбери бедолагу", "Выбери дружочка", "Кого выбираешь?..", "Выбери знакомого");
        add(R.string.NoContacts, "NoContacts", "Никого, блять", "Пока нет дружочков", "Зато у тебя есть я…", "Нет контактов");
        add(R.string.Online, "Online", "В интернете сидит", "В сети ♡", "В сети, а мне не пишет…", "На связи");
        add(R.string.LinkCopied, "LinkCopied", "Ссылку спиздили в буфер", "Ссылочка скопирована ♡", "Сохранила ссылку для тебя", "Ссылка в буфере");
        add(R.string.CopyLink, "CopyLink", "Спиздить ссылку", "Копировать ссылочку", "Скопировать тебе ссылку?", "Скопировать ссылку");
        add(R.string.Notifications, "Notifications", "Дёргалки", "Оповещалочки", "Напоминания обо мне", "Оповещения");
        add(R.string.AddContact, "AddContact", "Записать в списочек", "Добавить дружочка", "Ещё один контакт…", "Записать контакт");
        add(R.string.NoStickers, "NoStickers", "Стикеров нихуя", "Пока нет стикерочков", "Даже стикеров нет…", "Стикеров нет");
        add(R.string.NoGIFs, "NoGIFs", "Гифок нихуя", "Пока нет гифочек", "Гифок пока нет…", "Гифок нет");
        add(R.string.Emoji, "Emoji", "Рожи", "Эмодзики", "Мои эмоции", "Смайлы");
        add(R.string.ClearCache, "ClearCache", "Выкинуть кэш нахуй", "Почистить кэшик", "Освободить место для нас?", "Вымести кэш");
        add(R.string.Gallery, "Gallery", "Фотохлам", "Фотоальбомчик", "Твои фоточки", "Фотоархив");
        add(R.string.NoPhotos, "NoPhotos", "Ни одной сраной фотки", "Фоточек пока нет", "Ни одной фоточки…", "Нет фоток");
        add(R.string.SendingVideo, "SendingVideo", "Тащит кино…", "Отправляет видосик…", "Отправляет видео…", "Кидает видос…");
        add(R.string.Done, "Done", "Готово, отъебись", "Готовенько ♡", "Я всё сделала для тебя", "Готово");
        add(R.string.Save, "Save", "Сохранить эту хрень", "Сохранить ♡", "Оставь это, ладно?", "Сохранить");
        add(R.string.Cancel, "Cancel", "Отмена, ну нахуй", "Отменить", "Передумал?.. Отмена", "Отмена");
        add(R.string.Close, "Close", "Закрыть нахуй", "Закрыть аккуратненько", "Закрыть…", "Закрыть");
        add(R.string.Edit, "Edit", "Поправить косяки", "Подправить ♡", "Хочешь изменить?", "Поправить");
        add(R.string.Send, "Send", "Отправить нахуй", "Отправить ♡", "Отправь же…", "Кинуть");
        add(R.string.Copy, "Copy", "Спиздить в буфер", "Скопировать ♡", "Скопировать тебе?", "Скопировать");
        add(R.string.Delete, "Delete", "Удалить нахуй", "Удалить", "Удалить…", "Удалить");
        add(R.string.Forward, "Forward", "Переслать хрень", "Поделиться дальше ♡", "Переслать кому-то ещё?", "Переслать");
        add(R.string.Retry, "Retry", "Ещё раз, блять", "Попробуем ещё раз ♡", "Дай второй шанс", "Ещё попытка");
        add(R.string.Stop, "Stop", "Стоп, блять", "Остановить", "Остановиться?..", "Стоп");
        add(R.string.Loading, "Loading", "Тащу, не ори…", "Несу-несу!", "Я стараюсь…", "Грузится, ёпта");
        add(R.string.Mute, "Mute", "Заткнуть уведомления", "Сделать тихонечко", "Я не буду мешать…", "Не трезвонить");
        add(R.string.Unmute, "Unmute", "Разрешить орать", "Включить звуки ♡", "Могу снова говорить?", "Пусть звонит");
        add(R.string.AllChats, "AllChats", "Весь этот цирк", "Все чатики", "Все твои переписки…", "Все переписки");
        add(R.string.Chats, "Chats", "Цирк", "Чатики", "Твои чаты", "Переписки");
        add(R.string.Files, "Files", "Барахло", "Файлики", "Твои файлики", "Файлы");
        add(R.string.Music, "Music", "Музло", "Музычка", "Твои песенки", "Музон");
        add(R.string.Voice, "Voice", "Голосовухи", "Голосочки", "Твой голос…", "Голосовые");
        add(R.string.MessageSent, "MessageSent", "Долетело, охуеть", "Сообщеньице отправлено ♡", "Отправила для тебя", "Долетело");
        CLIENT.put("fun", new String[]{"Рофлянка", "Веселушки", "Наши развлечения", "Приколюхи"});
        CLIENT.put("behavior", new String[]{"Логика, блять", "Поведение", "Как мне себя вести?", "Порядки"});
        CLIENT.put("tools", new String[]{"Хозяйство", "Инструментики", "Чем тебе помочь?", "Ящик инструментов"});
        CLIENT.put("interface", new String[]{"Морда приложения", "Личико приложения", "Как мне выглядеть?", "Внешний вид"});
        CLIENT.put("navigation", new String[]{"Куда прёшь", "Путешествия", "Куда мы пойдём?", "Навигация"});
        CLIENT.put("media", new String[]{"Медиахлам", "Медиашечки", "Твои медиа", "Медиа"});
        CLIENT.put("playlist", new String[]{"Музло по списку", "Плейлистик", "Наш плейлист", "Музон"});
        CLIENT.put("albums", new String[]{"Фотоархив улик", "Альбомчики", "Твои воспоминания", "Альбомы"});
        CLIENT.put("alerts", new String[]{"Дёргалки", "Оповещалочки", "Напоминания обо мне", "Оповещения"});
        CLIENT.put("sounds", new String[]{"Шумелки", "Звучки", "Мой голосочек", "Звуки"});
        CLIENT.put("data_storage", new String[]{"Где вся хуйня лежит", "Данные и местечко", "Место для нас", "Память"});
        CLIENT.put("performance", new String[]{"Чтоб не тормозило", "Быстренько", "Чтобы я не отставала", "Быстродействие"});
        CLIENT.put("power_saving", new String[]{"Режим выживания", "Берегите батарейку ♡", "Я буду меньше кушать заряд", "Экономия заряда"});
        CLIENT.put("details", new String[]{"Ебучие тонкости", "Мелочушки", "Мои особенности", "Мелочи"});
        CLIENT.put("icon_colors", new String[]{"Раскраска рож", "Цветочки иконок", "Какой цвет мне идёт?", "Цвет иконок"});
        CLIENT.put("monochrome", new String[]{"Без цветастой хуйни", "Одноцветненько", "Сдержанно, как ты любишь", "Без раскраски"});
        CLIENT.put("colored", new String[]{"Цветасто", "Разноцветненько", "Красиво для тебя", "В цвете"});
        CLIENT.put("new_contacts", new String[]{"Свежие бедолаги", "Новые дружочки", "У тебя новые знакомые?..", "Новые знакомые"});
        CLIENT.put("coming_soon", new String[]{"Тут ещё нихуя нет", "Ещё чуть-чуть подождём ♡", "Я ещё не готова…", "Ещё в работе"});
        CLIENT.put("remember_folder_scroll", new String[]{"Помнить, где ты застрял", "Запомнить местечко в папке", "Я запомню, где ты был", "Помнить место в папке"});
        CLIENT.put("optimization", new String[]{"Не лагай, сука", "Ускорялочки", "Постараюсь быть быстрее", "Оптимизация"});
        CLIENT.put("recording", new String[]{"Записывать болтовню", "Записочки", "Записать твой голос", "Запись"});
        CLIENT.put("weather_effects", new String[]{"МЧС на минималках", "Погодка ♡", "Наша атмосфера", "Прогноз погоды"});
        CLIENT.put("effects_title", new String[]{"Стихийное бедствие", "Волшебные эффектики", "Смотри, как я стараюсь", "Погодные приколы"});
        CLIENT.put("effects_common", new String[]{"Общие ебаные настройки", "Общие настроечки", "Как тебе угодно", "Общие настройки"});
        CLIENT.put("effects_preview", new String[]{"Полюбуйся пиздецом", "Посмотри, как мило ♡", "Тебе нравится?..", "Глянуть"});
        CLIENT.put("effects_preview_hint", new String[]{"Потыкай пальцем", "Погладь экранчик", "Коснись меня…", "Тыкни пальцем"});
        CLIENT.put("effects_preview_lightning", new String[]{"Ёбни молнией", "Вызови молнию ⚡", "Хочешь вспышку?", "Тыкни для молнии"});
        CLIENT.put("effects_display", new String[]{"Что за хуйня на экране", "Красивости", "Как мне выглядеть?", "Внешний вид"});
        CLIENT.put("effects_physics", new String[]{"Ебаная физика", "Физические чудеса", "Законы нашей вселенной", "Физика"});
        CLIENT.put("effects_interaction", new String[]{"Тыкай куда хочешь", "Касания ♡", "Твои прикосновения", "Взаимодействие"});
        CLIENT.put("effects_accumulation", new String[]{"Накопление бардака", "Копим красоту", "Сохраняю для тебя", "Накопление"});
        CLIENT.put("effects_feedback", new String[]{"Шум и трясучка", "Звучки и вибрации", "Чтобы ты меня почувствовал", "Звуки и вибрация"});
        CLIENT.put("weather_snow", new String[]{"Снег нахуй", "Снежок ♡", "Снежок для нас", "Снегопад"});
        CLIENT.put("weather_rain", new String[]{"Ливень, блять", "Дождичек", "Дождик для двоих", "Дождь"});
        CLIENT.put("weather_storm", new String[]{"Ебашит гроза", "Грозушка", "Не бойся, я рядом", "Гроза"});
        CLIENT.put("weather_frost", new String[]{"Мороз по яйцам", "Морозец", "Мне холодно…", "Мороз"});
        CLIENT.put("weather_leaves", new String[]{"Лиственный пиздец", "Листочки", "Наш осенний вайб", "Листопад"});
        CLIENT.put("weather_fog", new String[]{"Нихуя не видно", "Туманчик", "Туман такой загадочный…", "Туман"});
        CLIENT.put("snow_fall", new String[]{"Сыпать снегом", "Падают снежинки", "Снег для тебя", "Пускай сыплет"});
        CLIENT.put("snow_caps", new String[]{"Сугробы на кнопках", "Снежные шапочки", "Украшу кнопочки", "Наметает на кнопках"});
        CLIENT.put("snow_intensity", new String[]{"Сколько снега ебашит", "Сколько снежинок", "Сколько снега хочешь?", "Сила снегопада"});
        CLIENT.put("snow_fall_speed", new String[]{"Как быстро сыплет", "Скорость снежинок", "Как быстро падает снег?", "Скорость снега"});
        CLIENT.put("snow_shake_caps", new String[]{"Стряхнуть эту хрень", "Стряхнуть снежок", "Стряхни снежинки", "Отряхнуть снег"});
        CLIENT.put("snow_avatar_hats", new String[]{"Шапки на головы", "Новогодние шапочки ♡", "Наряжу аватарки", "Шапки"});
        CLIENT.put("snow_avatar_mounds", new String[]{"Сугробы на башках", "Снежные сугробики", "Укрою снегом", "Сугробы"});
        CLIENT.put("snow_avatar_none", new String[]{"Без этой мишуры", "Без украшений", "Как хочешь…", "Без украшений"});
        CLIENT.put("flood_title", new String[]{"Потоп нахуй", "Водичка", "У нас потоп…", "Затопление"});
        CLIENT.put("flood_enabled", new String[]{"Устроить потоп", "Дождичек и водичка", "Можно всё затопить?", "Дождь и потоп"});
        CLIENT.put("flood_rain_enabled", new String[]{"Лей, сука", "Пусть капает ♡", "Пусть дождик идёт", "Пускай льёт"});
        CLIENT.put("flood_accumulate", new String[]{"Копить воду, гений", "Копим водичку", "Наберу тебе водички", "Набирать воду"});
        CLIENT.put("flood_max_level", new String[]{"До какого пиздеца топим", "Максимум водички", "Сколько воды тебе нужно?", "До какого уровня лить"});
        CLIENT.put("flood_water_level", new String[]{"Уже по уши?", "Сколько водички сейчас", "Уровень воды", "Уровень воды"});
        CLIENT.put("flood_rubber_duck", new String[]{"Ебучая уточка", "Утя ♡", "Наша уточка…", "Утка"});
        CLIENT.put("weather_audio_duck", new String[]{"Кряк, блять", "Кря-кря ♡", "Уточка поёт для тебя", "Кряканье"});
        CLIENT.put("flood_glass_drops", new String[]{"Пузыри, ёпта", "Пузырёчки", "Пузырьки для тебя", "Пузыри"});
        CLIENT.put("flood_refraction", new String[]{"Водяное кривое зеркало", "Волшебное преломление", "Смотри сквозь водичку", "Преломление воды"});
        CLIENT.put("storm_bolts", new String[]{"Ебашить молниями", "Молнии ⚡", "Мои вспышки", "Молнии"});
        CLIENT.put("storm_frequency", new String[]{"Как часто ебашит", "Частота молний", "Как часто вспыхивать?", "Частота молний"});
        CLIENT.put("storm_brightness", new String[]{"Как сильно слепит", "Яркость вспышечек", "Насколько ярко?", "Яркость молний"});
        CLIENT.put("frost_duration", new String[]{"Когда всё замёрзнет нахуй", "Время замерзания", "Как быстро я замёрзну?", "Время замерзания"});
        CLIENT.put("frost_reset", new String[]{"Убрать лёд нахуй", "Растопить ледок", "Согрей экранчик…", "Очистить лёд"});
        CLIENT.put("leaf_density", new String[]{"Сколько листвы насыпать", "Много листочков?", "Сколько листьев хочешь?", "Интенсивность"});
        CLIENT.put("leaf_size", new String[]{"Размер этой листвы", "Размер листочков", "Размер листьев для тебя", "Размер листьев"});
        CLIENT.put("fog_density", new String[]{"Насколько нихуя не видно", "Густота туманчика", "Густота нашего тумана", "Густота тумана"});
        CLIENT.put("garland_enabled", new String[]{"Светящиеся приблуды", "Гирляндочки", "Украсить для тебя?", "Гирлянды"});
        CLIENT.put("pine_enabled", new String[]{"Хвоя, блять", "Ёлочные веточки", "Наряжусь для тебя", "Хвоя"});
        CLIENT.put("update_title", new String[]{"Очередной высер OriGram", "Обновляшки OriGram", "Я стала лучше для тебя", "Обновление OriGram"});
        CLIENT.put("update_downloading", new String[]{"Тащу обнову…", "Несу обновочку ♡", "Скачиваю ради тебя…", "Качается обнова…"});
        CLIENT.put("update_ready", new String[]{"Обнова готова, ебать", "Обновочка готова ♡", "Я готова стать лучше", "Обнова готова"});
        CLIENT.put("apk_searching", new String[]{"Роюсь в сборках…", "Ищу сборочку…", "Я ищу для тебя…", "Ищу сборку…"});
        CLIENT.put("apk_downloading", new String[]{"Качаю эту бандуру…", "Качаю APK-шечку…", "Скачиваю APK…", "Качаю APK…"});
        CLIENT.put("versions_soon", new String[]{"Версии ещё не завезли", "Скоро появятся версии ♡", "Я пока не умею…", "Версии ещё в работе"});
        CLIENT.put("hide", new String[]{"С глаз долой", "Спрятать", "Не хочешь смотреть?..", "Скрыть"});
        CLIENT.put("busy", new String[]{"Сперва докачай прошлую хуйню", "Сначала докачаем ♡", "Дай закончить загрузку…", "Сперва докачай"});
        CLIENT.put("try_again", new String[]{"Давай ещё раз, блять", "Попробуем ещё раз ♡", "Дай мне второй шанс…", "Попробуй ещё"});
        CLIENT.put("unchecked", new String[]{"Ещё нихуя не проверено", "Ещё не проверяли ♡", "Я ещё не посмотрела…", "Не проверяли"});
        CLIENT.put("updates_not_found", new String[]{"Нихуя нового", "Новенького пока нет ♡", "Я пока такая же…", "Всё по-старому"});
        CLIENT.put("update", new String[]{"Обновить эту хрень", "Обновиться ♡", "Обнови меня…", "Обновить"});
        CLIENT.put("version_changes", new String[]{"Что нахуевертил Самир", "Что стало лучше ♡", "Что я изменила ради тебя", "Что поменялось"});
        CLIENT.put("update_available", new String[]{"Самир опять что-то нахерачил", "Вышла обновочка!", "Я стала ещё лучше…", "Обнова подъехала"});
        CLIENT.put("update_checking", new String[]{"Ща гляну, чего там…", "Ищу новенькое…", "Проверяю для тебя…", "Проверяем обновы…"});
        CLIENT.put("update_current", new String[]{"Нихуя нового", "Ты на свеженькой версии ♡", "Я уже самая новая…", "Работает — не трогай"});
        CLIENT.put("all_versions", new String[]{"Архив высеров", "Все обновочки", "Все мои версии", "Все обновы"});
        CLIENT.put("check_updates", new String[]{"Проверить, че Самир навалял", "Проверить обновочки", "Посмотри, стала ли я лучше", "Проверить обновы"});
        CLIENT.put("update_check_failed", new String[]{"Нихуя не нашлось. Попробуй ещё раз", "Не вышло, попробуем ещё раз ♡", "Не смогла… Дашь ещё шанс?", "Не нашёл обнов. Повтори"});
        CLIENT.put("gallery_cache_title", new String[]{"Склад миниатюр", "Кэшик галереи", "Память о твоих фото", "Кэш фоток"});
        CLIENT.put("gallery_cache_off", new String[]{"Вырублено нахуй", "Выключено", "Выключено…", "Выключено"});
        CLIENT.put("gallery_cache_unlimited", new String[]{"До последнего байта", "Без ограничений ♡", "Сколько захочешь", "Без лимита"});
        CLIENT.put("gallery_cache_clear", new String[]{"Вымести кэш нахуй", "Почистить кэшик", "Освободим место?", "Вымести кэш"});
        CLIENT.put("gallery_cache_status_waiting", new String[]{"Жду данные, блять", "Ждём фоточки", "Жду твои фото…", "Жду данные"});
        CLIENT.put("gallery_cache_status_preparing", new String[]{"Готовлю барахло…", "Готовлю миниатюрки…", "Готовлю фоточки для тебя…", "Готовлю миниатюры…"});
        CLIENT.put("gallery_cache_status_complete", new String[]{"Миниатюры готовы, ебать", "Миниатюрки готовы ♡", "Я всё подготовила…", "Кэш готов"});
        CLIENT.put("gallery_cache_status_limit", new String[]{"Кэш набит до жопы", "Кэшик заполнен", "Больше не влезает…", "Кэш полный"});
        CLIENT.put("gallery_cache_status_cleared", new String[]{"Кэш выметен нахуй", "Кэшик чистенький ♡", "Освободила тебе место", "Кэш выметен"});
        CLIENT.put("gallery_cache_status_error", new String[]{"Кэширование пошло по пизде", "Ой, кэш не подготовился", "Не смогла подготовить кэш…", "Кэш не подготовился"});
    }
    private static void add(int res, String key, String... variants) {
        NATIVE.put(key, variants);
        NATIVE_IDS.put(res, variants);
    }
    public static boolean isRussian(LocaleController.LocaleInfo info, Locale locale) {
        if (info != null && info.shortName != null) {
            String name = info.shortName.toLowerCase(Locale.ROOT).replace('-', '_');
            return name.equals("ru") || name.startsWith("ru_");
        }
        return locale != null && "ru".equals(locale.getLanguage());
    }
    public static boolean isRussian() {
        LocaleController controller = LocaleController.getInstance();
        return isRussian(controller.getCurrentLocaleInfo(), controller.getCurrentLocale());
    }
    private static SharedPreferences prefs() {
        Context context = ApplicationLoader.applicationContext;
        return context == null ? null : context.getSharedPreferences("origram_personality", Context.MODE_PRIVATE);
    }
    public static int getMode() {
        int value = mode;
        if (value >= 0) return value;
        SharedPreferences prefs = prefs();
        if (prefs == null) return 0;
        value = prefs.getInt(PREF, 0);
        mode = value >= 0 && value < NAMES.length ? value : 0;
        return mode;
    }
    public static void setMode(int value) {
        if (value < 0 || value >= NAMES.length) return;
        SharedPreferences prefs = prefs();
        if (prefs == null) return;
        mode = value;
        prefs.edit().putInt(PREF, value).apply();
    }
    public static String[] names() { return NAMES.clone(); }
    public static String name(int value) { return NAMES[value >= 0 && value < NAMES.length ? value : 0]; }
    private static String variant(String[] values, int value) {
        return values == null || value <= 0 || value > values.length ? null : values[value - 1];
    }
    static String nativeText(String key, int res, LocaleController.LocaleInfo info, Locale locale) {
        int value = getMode();
        if (value == 0 || !isRussian(info, locale)) return null;
        return variant(res == 0 ? NATIVE.get(key) : NATIVE_IDS.get(res), value);
    }
    static String clientText(String key, String language) {
        return "ru".equals(language) ? variant(CLIENT.get(key), getMode()) : null;
    }
    public static String preview(int value) {
        if (value == 0) return "Избранное\nОбновления не найдены\nПогодные эффекты";
        return variant(NATIVE.get("SavedMessages"), value) + "\n"
            + variant(CLIENT.get("updates_not_found"), value) + "\n"
            + variant(CLIENT.get("weather_effects"), value);
    }
}
