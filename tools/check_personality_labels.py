#!/usr/bin/env python3
"""Check compact Russian UI personality labels. Run from any directory.

python3 tools/check_personality_labels.py
python3 tools/check_personality_labels.py --strict
python3 tools/check_personality_labels.py --font /path/to/Roboto-Medium.ttf

Reference labels are conservative fallbacks for keys absent from the bundled
Russian XML (Telegram also supplies strings remotely). This is a lint, not a
layout test: padding, icons, screen width and actual font scale vary by view.
"""
import argparse
from collections import Counter
import json
from pathlib import Path
import re
import sys
import unicodedata
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "TMessagesProj/src/main/java/org/telegram/messenger/OriGramPersonality.java"
RU = ROOT / "TMessagesProj/src/main/res/values-ru/strings.xml"
MODES = ("Ублюдок", "Няшка", "Пикми", "Скуф", "Бюрократ", "Аристократ", "Кот", "Философ")

# Only action labels, tabs, and compact settings controls; not prose or hints.
# Native reference labels are used if the key is not available in local XML.
NATIVE = {
    "Done": "Готово", "Save": "Сохранить", "Cancel": "Отмена", "Close": "Закрыть",
    "Edit": "Изменить", "Send": "Отправить", "Copy": "Копировать", "Delete": "Удалить",
    "Forward": "Переслать", "Retry": "Повторить", "Stop": "Стоп", "Reset": "Сбросить",
    "Open": "Открыть", "OK": "ОК", "Continue": "Продолжить", "Back": "Назад",
    "Next": "Далее", "Apply": "Применить", "Search": "Поиск", "Contacts": "Контакты",
    "Poll": "Опрос", "Chats": "Чаты", "Files": "Файлы", "Music": "Музыка",
    "Voice": "Голосовые", "Reply": "Ответить",
    "AttachMusic": "Музыка", "AttachPhoto": "Фото", "AttachVideo": "Видео",
    "AttachGif": "GIF", "AttachLocation": "Геопозиция", "AttachLiveLocation": "Трансляция геопозиции",
    "AttachContact": "Контакт", "AttachArticle": "Статья", "AttachDocument": "Файл",
    "AttachSticker": "Стикер", "AttachAudio": "Голосовое", "AttachRound": "Видеосообщение",
    "AttachMenu": "Прикрепить", "Todo": "Список дел", "TodoEditTasksButton": "СОХРАНИТЬ",
    "TodoAddTasksButton": "ДОБАВИТЬ", "TodoCheck": "Выполнено", "TodoUncheck": "Не выполнено",
    "PollSubmitVotesNoCaps": "Проголосовать", "PollViewResultsNoCaps": "Посмотреть результаты",
    "PollButtonSave": "Сохранить", "FilterContacts": "Контакты", "FilterNonContacts": "Не контакты",
    "FilterGroups": "Группы", "FilterChannels": "Каналы", "FilterBots": "Боты",
    "FilterMuted": "Без звука", "FilterRead": "Прочитанные", "FilterArchived": "Архивированные",
    "FilterInclude": "Добавленные чаты", "FilterExclude": "Исключённые чаты",
    "FilterAddChats": "Добавить чаты", "FilterRemoveChats": "Удалить чаты",
    "FilterShowUnread": "Показать непрочитанные", "FilterShowAllChats": "Показать все чаты",
    "FilterEdit": "Изменить папку", "FilterChoose": "Выбрать папку", "FilterShare": "Поделиться папкой",
    "PinMessage": "Закрепить", "UnpinMessage": "Открепить",
    "MarkAsUnread": "Отметить непрочитанным", "MarkAsRead": "Отметить прочитанным",
    "CopyLink": "Копировать ссылку", "ShareLink": "Поделиться ссылкой", "DeleteChat": "Удалить чат",
    "Undo": "Отменить", "Unarchive": "Вернуть из архива", "Archive": "Архив",
    "Mute": "Без звука", "Unmute": "Включить звук", "Call": "Позвонить", "VideoCall": "Видеозвонок",
    "BlockUser": "Заблокировать", "AddContact": "Добавить контакт", "EditContact": "Изменить контакт",
    "SharedFilesTab2": "Файлы", "SharedMediaTab2": "Медиа", "Gift2TabAll": "Все",
    "Gift2TabInStock": "В наличии", "Gift2TabLimited": "Лимитированные", "Gift2TabMine": "Мои",
    "Gift2TabCollectibles": "Коллекционные", "Gift2TabResale": "Перепродажа",
    "StarsTransactionsAll": "Все", "StarsTransactionsIncoming": "Входящие",
    "StarsTransactionsOutgoing": "Исходящие",
    "Settings": "Настройки",
    "Calls": "Звонки",
    "NewGroup": "Новая группа",
    "NewChannel": "Новый канал",
    "SavedMessages": "Избранное",
    "Emoji": "Эмодзи",
    "Gallery": "Галерея",
    "Recent": "Недавние",
    "Spoiler": "Спойлер",
    "Theme": "Тема",
    "Devices": "Устройства",
    "Sound": "Звук",
    "Vibrate": "Вибрация",
    "Default": "По умолчанию",
    "Language": "Язык",
    "AddAccount": "Добавить аккаунт",
    "MyProfile": "Мой профиль",
    "SelectAll": "Выбрать всё",
    "OpenLink": "Открыть ссылку",
    "Start": "Начать",
    "AttachMediaPreviewButton": "Предпросмотр",
    "Story": "История",
    "StoryDraft": "Черновик",
    "StorySaveDraft": "Сохранить черновик",
    "StoryDeleteDraft": "Удалить черновик",
    "StoryPrivacyButtonPost": "Опубликовать",
    "StoryPrivacyButtonSave": "Сохранить",
    "StoryPrivacyOptionEveryone": "Все",
    "StoryPrivacyOptionContacts": "Мои контакты",
    "StoryPrivacyOptionCloseFriends": "Близкие друзья",
    "StoryPrivacyOptionSelectedContacts": "Выбранные контакты",
    "TranslateMessage": "Перевести",
    "TranslateCopy": "Копировать перевод",
    "Reactions": "Реакции",
    "Topics": "Темы",
    "FilterNew": "Новая папка",
    "FilterReorder": "Изменить порядок",
    "FilterMuteAll": "Выключить звук во всех чатах",
    "FilterUnmuteAll": "Включить звук во всех чатах",
    "FilterAlwaysShow": "Всегда показывать",
    "FilterNeverShow": "Никогда не показывать",
    "PhotoEditorDraw": "Рисование",
    "PhotoEditorSticker": "Стикер",
    "PhotoEditorText": "Текст",
    "PhotoEditorClearAll": "Очистить всё",
    "VideoSpeedVeryFast": "Очень быстро",
    "VideoSpeedFast": "Быстро",
    "VideoSpeedCustom": "Своя скорость: %s",
    "VideoSpeedNormal": "Обычная",
    "VideoSpeedSlow": "Медленно",
    "VideoSpeedVerySlow": "Очень медленно",
    "VoipEndCall": "Завершить",
    "VoipAnswerCall": "Ответить",
    "VoipDeclineCall": "Отклонить",
    "CallBack": "Перезвонить",
    "CallAgain": "Позвонить снова",
    "VoipUnmute": "Вкл. микрофон",
    "VoipMute": "Выкл. микрофон",
    "VoipStartVideo": "Вкл. видео",
    "VoipStopVideo": "Выкл. видео",
    "VoipFlip": "Повернуть",
    "NotificationsOn": "Включены",
    "NotificationsOff": "Выключены",
    "NoSound": "Без звука",
    "NotificationsTurnOn": "Включить",
    "NotificationsTurnOff": "Выключить",
    "BotStart": "ЗАПУСТИТЬ",
    "BotRestart": "Перезапустить",
    "BotHelp": "Помощь",
    "BotSettings": "Настройки",
    "ChannelPublic": "Публичный канал",
    "ChannelPrivate": "Частный канал",
    "ChannelJoinNoCaps": "Подписаться",
    "GroupJoinNoCaps": "Вступить",
    "ChannelMembers": "Участники",
    "ChannelSubscribers": "Подписчики",
    "ChannelBots": "Боты",
    "ChannelAdministrators": "Администраторы",
    "ChannelCreator": "Создатель",
    "ChannelAdministrator": "Администратор",
    "ChannelAdmin": "Админ",
    "ChannelPermissions": "Разрешения",
    "ChannelAddException": "Добавить исключение",
    "ChannelInviteViaLink": "Пригласить по ссылке",
    "ChannelAddAdmin": "Добавить администратора",
    "ChannelRemoveUserAdmin": "Удалить администратора",
    "ChannelHideMembers": "Скрыть участников",
    "ChatHistoryVisible": "Видна",
    "ChatHistoryHidden": "Скрыта",
    "ProfileJoinChannel": "Подписаться",
    "ProfileJoinGroup": "Вступить",
    "LinkedChannel": "Связанный канал",
    "PrivacySettings": "Конфиденциальность и безопасность",
    "PrivacyTitle": "Конфиденциальность",
    "PrivacyMessages": "Сообщения",
    "PrivacyVoiceMessages": "Голосовые сообщения",
    "PrivacyProfilePhoto": "Фото профиля",
    "PrivacyBio": "О себе",
    "PrivacyMusic": "Музыка",
    "PrivacyPhone": "Номер телефона",
    "PrivacyForwards": "Пересылка сообщений",
    "PrivacyForwardsEverybody": "Ссылка на аккаунт",
    "PrivacyForwardsContacts": "Ссылка, если разрешено настройками ниже",
    "PrivacyForwardsNobody": "Без ссылки на аккаунт",
    "PrivacyInvites": "Приглашения",
    "PrivacyAddAnException": "Добавить исключение",
    "PrivacyExceptions": "Исключения",
    "SessionsTitle": "Активные сеансы",
    "TerminateSession": "Завершить сеанс",
    "TerminateAllSessions": "Завершить все другие сеансы",
    "Passcode": "Код-пароль",
    "PasscodeSwitchToPassword": "Перейти на пароль",
    "PasscodeSwitchToPIN": "Перейти на PIN",
    "TwoStepVerification": "Облачный пароль",
    "TwoStepVerificationSetPassword": "Задать пароль",
    "TwoStepVerificationShowPassword": "Показать пароль",
    "PrivacyBirthday": "Дата рождения",
    "PrivacyGifts": "Подарки",
    "PrivacyGiftsShowIcon": "Значок подарков в чатах",
    "PrivacyGiftsTypeUnlimited": "Неограниченные",
    "PrivacyGiftsTypeLimited": "Ограниченные",
    "PrivacyGiftsTypeUnique": "Уникальные",
    "PrivacyGiftsTypeFromChannels": "От каналов",
    "PrivacyGiftsTypePremium": "Подписка Premium",
    "EditAdmin": "Права администратора",
    "EditAdminRank": "Должность",
    "EditAdminWhatCanDo": "Что может администратор",
    "EditAdminChangeChannelInfo": "Изменять профиль канала",
    "EditAdminChangeGroupInfo": "Изменять профиль группы",
    "EditAdminPostMessages": "Публиковать сообщения",
    "EditAdminEditMessages": "Редактировать чужие сообщения",
    "EditAdminDeleteMessages": "Удалять чужие сообщения",
    "EditAdminPostStories": "Публиковать истории",
    "EditAdminEditStories": "Редактировать истории",
    "EditAdminDeleteStories": "Удалять истории",
    "EditAdminAddAdmins": "Назначать администраторов",
    "EditAdminSendAnonymously": "Анонимность",
    "EditAdminRemoveAdmin": "Удалить администратора",
    "EditAdminBanUsers": "Блокировать участников",
    "EditAdminAddUsers": "Добавлять участников",
    "EditAdminAddUsersViaLink": "Приглашать по ссылке",
    "EditAdminPinMessages": "Закреплять сообщения",
    "Statistics": "Статистика",
    "StatisticsAndBoosts": "Статистика и бусты",
    "StatisticOverview": "Обзор",
    "StatisticViews": "Просмотры",
    "GiftPremium": "Подарить Premium",
    "GiftPremiumUseGiftBtn": "Активировать подарок",
    "GiftPremiumChooseRecipientsBtn": "Выбрать получателей",
    "GiftPremiumProceedBtn": "Далее",
    "PremiumTierAnnual": "На год",
    "PremiumTierSemiannual": "На полгода",
    "PremiumTierMonthly": "На месяц",
    "PremiumMore": "Ещё",
    "StarsBalance": "Баланс звёзд",
    "StarsSubscriptionCancel": "Отменить подписку",
    "StarsSubscriptionRenew": "Продлить подписку",
    "Gift2Hide": "Скрыть имя",
    "Gift2AuctionJoin": "Участвовать",
    "Gift2AuctionPlaceABid": "Сделать ставку",
    "Gift2AuctionPlaceACustomBid": "Своя ставка",
    "Gift2AuctionYourBid": "моя ставка",
    "Gift2TransferMine": "Передать",
    "Gift2ProfileMakeVisible": "Показать в профиле",
    "Gift2ProfileMakeInvisible": "Скрыть из профиля",
    "Gift2ConvertTitle": "Обменять подарок на звёзды",
    "AutoDownloadMedia": "Автозагрузка медиа",
    "AutoDownloadOnAllChats": "Во всех чатах",
    "AutoDownloadOff": "Выключено",
    "AutoDownloadContacts": "Контакты",
    "AutoDownloadChannels": "Каналы",
    "AutoDownloadLow": "Низкая",
    "AutoDownloadMedium": "Средняя",
    "AutoDownloadHigh": "Высокая",
    "AutoDownloadCustom": "Свои настройки",
    "AutoDownloadPm": "Личные чаты",
    "AutoDownloadGroups": "Группы",
    "AutoDownloadPhotos": "Фото",
    "AutoDownloadVideos": "Видео",
    "AutoDownloadFiles": "Файлы",
    "AutoDownloadStories": "Истории",
    "AutoDownloadOn": "Включено",
    "ClearSelectedCache": "Очистить выбранное",
    "ClearMediaCache": "Очистить кэш",
    "CacheClear": "Очистить",
    "NetworkUsage": "Использование сети",
    "StoragePath": "Путь хранения",
    "NetworkUsageAllTab": "Все",
    "NetworkUsageMobileTab": "Мобильный",
    "NetworkUsageRoamingTab": "Роуминг",
    "DownloadsTabs": "Загрузки",
    "DownloadedFiles": "Скачанные файлы",
    "ClearDownloadsList": "Очистить список загрузок",
    "CacheOtherChats": "Другие чаты",
    "CacheChannels": "Каналы",
    "CacheStories": "Истории",
    "ClearSearchRemove": "Удалить",
    "Proxy": "Прокси",
    "ProxySettings": "Настройки прокси",
    "ProxyConnections": "Подключения",
    "ProxyDetails": "Данные прокси",
    "ProxyBottomSheetCheckStatus": "**Проверить состояние**",
    "Notifications": "Уведомления",
    "NotificationsAndSounds": "Уведомления и звуки",
    "NotificationsPrivateChats": "Личные чаты",
    "NotificationsGroups": "Группы",
    "NotificationsChannels": "Каналы",
    "NotificationsStories": "Истории",
    "NotificationsReactions": "Реакции",
    "NotificationsSound": "Звук",
    "NotificationsCustomize": "Настроить",
    "NotificationsCustom": "Свои настройки",
    "NotificationsImportance": "Важность",
    "NotificationsPriorityLow": "Низкая",
    "NotificationsPriorityMedium": "Средняя",
    "NotificationsPriorityHigh": "Высокая",
    "NotificationsPriorityUrgent": "Срочная",
    "NotificationsOther": "Другие",
    "NotificationsDefault": "По умолчанию",
    "NotificationsInAppDefault": "По умолчанию в приложении",
    "NotificationsNewException": "Новое исключение",
    "NotificationsDeleteAllException": "Удалить все исключения",
    "NotificationsStoryMute": "Отключить уведомления",
    "NotificationsStoryUnmute": "Включить уведомления",
    "NotificationsPermissionContinue": "Продолжить",
    "NotificationsPermissionSettings": "Открыть настройки",
    "NotificationsExceptions": "Исключения",
    "NotificationsAddAnException": "Добавить исключение",
    "StickersName": "Стикеры",
    "StickersSettings": "Настройки стикеров",
    "EditSticker": "Изменить стикер",
    "EditStickers": "Изменить стикеры",
    "DeleteSticker": "Удалить стикер",
    "EditStickerPack": "Изменить набор",
    "DeleteFromFavorites": "Удалить из избранного",
    "DeleteFromRecent": "Удалить из недавних",
    "StickersCreateNewSticker": "Создать стикер",
    "StickersReplaceSticker": "Заменить стикер",
    "StickersShare": "Поделиться",
    "StickersCopy": "Копировать ссылку",
    "StickersReorder": "Изменить порядок",
    "ArchivedStickers": "Архив стикеров",
    "ArchivedMasks": "Архив масок",
    "StickersAddAnExistingSticker": "Добавить готовый стикер",
    "StickersHide": "Архивировать",
    "StickersRemove": "Удалить",
    "EmojiSuggestions": "Подсказки эмодзи",
    "SaveToGIFs": "Сохранить в GIF",
    "SaveToMusic": "Сохранить в музыку",
    "SaveToGallery": "Сохранить в галерею",
    "SaveToDownloads": "Сохранить в загрузки",
    "VideoPlayerSpeed": "Скорость",
    "VideoPlayerLoop": "Повтор",
    "SendAsFile": "Отправить как файл",
    "SendAsFiles": "Отправить файлами",
    "SendWithoutCompression": "Отправить без сжатия",
    "StorageUsage": "Использование памяти",
    "DataSettings": "Данные и память",
    "DataUsage": "Данные и память",
    "SelectChat": "Выбрать чат",
    "SelectChats": "Выбрать чаты",
    "SearchMessages": "Поиск сообщений",
    "SearchChats": "Поиск чатов",
    "SearchContacts": "Поиск контактов",
    "SearchPeopleByUsername": "Поиск по имени пользователя",
    "SearchTopics": "Поиск тем",
    "ForwardTo": "Переслать в",
    "PinToTop": "Закрепить",
    "UnpinFromTop": "Открепить",
    "PinInTheList": "Закрепить в списке",
    "DeleteChatUser": "Удалить чат",
    "MuteFor1h": "На 1 час",
    "ChoosePhoto": "Выбрать фото",
    "AddPhoto": "Добавить фото",
    "AddToContacts": "Добавить в контакты",
    "ShareFile": "Поделиться",
    "JumpToDate": "Перейти к дате",
    "SendAnonymously": "Отправить анонимно",
    "InviteFriends": "Пригласить друзей",
    "SharedMedia": "Общие медиа",
    "AddMember": "Добавить участника",
    "Username": "Имя пользователя",
    "None": "Нет",
    "ChatSettings": "Настройки чатов",
    "SettingsHelp": "Помощь",
    "ChatBackground": "Обои чата",
    "SecretChat": "Секретный чат",
    "NewSecretChat": "Новый секретный чат",
    "ClearHistory": "Очистить историю",
    "MuteNotifications": "Отключить уведомления",
    "UnmuteNotifications": "Включить уведомления",
    "SelectContact": "Выбрать контакт",
    "SelectFile": "Выбрать файл",
    "SendMessage": "Отправить сообщение",
    "SendWithoutSound": "Отправить без звука",
    "ScheduleMessage": "Отложить отправку",
    "EditMessage": "Редактировать сообщение",
    "AnonymousForward": "Скрыть имя отправителя",
    "ShareSendTo": "Отправить в",
    "ShareSendPhoto": "Отправить фото",
    "ShareSendVideo": "Отправить видео",
    "EditCaption": "Изменить подпись",
    "EditMessageEditPhoto": "Редактировать фото",
    "EditMessageEditVideo": "Редактировать видео",
    "EditMessageReplacePhoto": "Заменить фото",
    "EditMessageReplaceVideo": "Заменить видео",
    "EditMessageReplaceGif": "Заменить медиа",
    "EditMessageReplaceFile": "Заменить файл",
    "EditMessageReplaceAudio": "Заменить аудио",
    "CopyMail": "Копировать почту",
    "CopyHashtag": "Копировать хэштег",
    "CopyNumber": "Копировать номер",
    "ShareLinks": "Поделиться ссылками",
    "SharedContent": "Общие материалы",
    "SharedLinks": "Ссылки",
    "EditThemeTitle": "Редактор темы",
    "ShareTheme": "Поделиться темой",
    "EditThemeColors": "Изменить цвета",
    "ThemeResetToDefaults": "Сбросить тему",
    "UserBio": "О себе",
    "ProfileColorEdit": "Цвет профиля",
    "MessageScheduleSend": "Отправить сейчас",
    "MessageSuggestionPublishNow": "Опубликовать сейчас",
    "MessageScheduleEditTime": "Изменить время",
    "MessageScheduledUntilOnline": "Отправить, когда будет в сети",
    "LinkPreview": "Предпросмотр ссылки",
    "CopyEmojiPreview": "Копировать эмодзи",
    "Quote": "Цитата",
    "InstantView": "БЫСТРЫЙ ПРОСМОТР",
    "ChatGallery": "Галерея",
    "ChatLocation": "Геопозиция",
    "ChatSticker": "Стикер",
    "ChatLink": "Ссылка",
    "ChatEmoji": "Эмодзи",
    "ChatDocument": "Файл",
    "PollSelectOption": "Выберите вариант",
    "PollCollapse": "Свернуть",
    "PollExpand": "Развернуть",
    "PollViewVotes": "Посмотреть голоса",
    "QuizPoll": "Викторина",
    "PhotoEditorZoomOut": "Уменьшить",
    "PhotoEditorTypefaceCondensed": "Узкий",
    "PhotoEditorTypefaceItalic": "Курсив",
    "PhotoEditorTypefaceSerif": "С засечками",
    "ContactJob": "Работа",
    "ContactJobTitle": "Должность",
    "ContactBirthday": "День рождения",
    "ContactNote": "Заметка",
    "ContactUrl": "Сайт",
    "ChatSetNewPhoto": "Установить новое фото",
    "ChatSetPhotoOrVideo": "Установить фото или видео",
    "BotShare": "Поделиться",
    "BotUnblock": "РАЗБЛОКИРОВАТЬ",
    "BotUnblockNoCaps": "Разблокировать",
    "BotAddToMenu": "Добавить в меню",
    "BotRemoveFromMenuTitle": "Удалить из меню",
    "BotWebViewSettings": "Настройки",
    "BotWebViewOpenBot": "Открыть бота",
}
CLIENT = {
    "update": "Обновить", "all_versions": "Все версии", "hide": "Скрыть",
    "try_again": "Повторить", "check_updates": "Проверить обновления", "fun": "Рофлы",
    "behavior": "Логика", "tools": "Инструменты", "interface": "Интерфейс",
    "navigation": "Навигация", "media": "Медиа", "albums": "Альбомы",
    "alerts": "Оповещения", "sounds": "Звуки", "data_storage": "Данные и память",
    "performance": "Производительность", "weather_effects": "Погодные эффекты",
    "effects_common": "Общие настройки", "effects_display": "Отображение",
    "effects_physics": "Физика", "effects_interaction": "Взаимодействие",
    "effects_accumulation": "Накопление", "effects_feedback": "Звук и вибрация",
    "monochrome": "Монохромные",
    "colored": "Цветные",
    "power_saving": "Энергосбережение",
    "icon_colors": "Цвет иконок",
    "details": "Детали",
    "section_interface": "Интерфейс",
    "section_system": "Система",
    "security": "Безопасность",
    "section_subscription": "Подписка",
    "business": "Бизнес",
    "free_features": "Premium функции без Premium",
    "section_extras": "Дополнительно",
    "section_app": "OriGram",
    "blocked": "В ЧС: %1$s",
    "weather_snow": "Снег",
    "weather_rain": "Дождь",
    "weather_storm": "Гроза",
    "weather_frost": "Мороз",
    "weather_leaves": "Листопад",
    "weather_fog": "Туман",
    "snow_low": "Слабая",
    "snow_medium": "Средняя",
    "snow_high": "Сильная",
    "decor_avatars": "Аватарки",
    "decor_top": "Сверху",
    "decor_around": "Вокруг",
    "decor_below_snow": "Под снегом",
    "decor_above_snow": "Над снегом",
    "decor_below_hat": "Под шапкой",
    "decor_above_hat": "Над шапкой",
    "pine_everywhere": "Везде",
    "pine_capsules": "Капсулы",
    "pine_round": "Круглые",
    "garland_warm": "Тёплая",
    "garland_accent": "Акцентная",
    "garland_multicolor": "Разноцветная",
    "garland_cold": "Холодная",
    "garland_pastel": "Пастельная",
    "garland_christmas": "Новогодняя",
    "fog_neutral": "Нейтральный",
    "fog_cold": "Холодный",
    "fog_warm": "Тёплый",
    "leaf_maple": "Клён",
    "leaf_oak": "Дуб",
    "leaf_birch": "Берёза",
    "leaf_ginkgo": "Гинкго",
    "leaf_sakura": "Сакура",
    "leaf_willow": "Ива",
    "leaf_autumn": "Осень",
    "leaf_spring": "Весна",
    "leaf_summer": "Лето",
    "leaf_mixed": "Смешанные",
    "storm_rare": "Редко",
    "storm_normal": "Обычно",
    "storm_frequent": "Часто",
    "storm_dynamic": "Динамически",
    "flood_action_none": "Ничего",
    "flood_action_spill": "Выплеснуть часть",
    "flood_action_drain": "Слить воду",
    "flood_action_toggle_rain": "Переключить дождь",
    "snow_type_circles": "Круги",
    "snow_type_flakes": "Снежинки",
    "snow_type_fireflies": "Светлячки",
    "storm_scorch_classic": "Классический",
    "storm_scorch_warm": "Тёплый",
    "storm_scorch_cold": "Холодный",
    "storm_scorch_ash": "Пепельный",
    "storm_scorch_oil": "Масляный",
    "frost_break_tap": "Только касанием",
    "frost_break_drag": "Касанием и движением",
    "icon_sky": "Небо",
    "icon_shadow": "Тень",
    "icon_retro": "Ретро",
    "icon_vintage": "Винтаж",
    "icon_paper": "Бумага",
    "icon_kraft": "Крафт",
    "icon_dark": "Тёмная",
    "icon_light": "Светлая",
    "icon_custom": "Своя",
    "system_icon": "Системная иконка",
    "map_style_auto": "По теме приложения",
    "auto_theme_geo": "По геопозиции",
    "auto_theme_geo_manual": "Указать место вручную",
    "choose_location": "Выбор места",
    "choose_media": "Выбор медиа",
    "all_gifs": "Все GIF",
    "gallery_cache_off": "Выключено",
    "gallery_cache_unlimited": "Без ограничений",
    "gallery_cache_clear": "Очистить кэш",
    "effects_reset": "Сброс",
    "effects_reset_all": "Сбросить всё",
    "effects_reset_tab": "Сбросить вкладку",
    "effects_reset_one": "Сброс нажатием",
}
QUOTED = re.compile(r'"(?:\\.|[^"\\])*"')

def strings(line):
    return [json.loads(m.group()) for m in QUOTED.finditer(line)]

def parse(source):
    entries = {}
    extras = {}
    for line in source.splitlines():
        line = line.strip()
        if line.startswith("add(R.string."):
            key, *variants = strings(line)
            entries["NATIVE", key] = variants
        elif line.startswith('CLIENT.put("'):
            key, *variants = strings(line)
            entries["CLIENT", key] = variants
        elif line.startswith(("BUREAUCRAT.put(", "EXTRA_PERSONALITIES.put(")):
            match = re.match(r'(BUREAUCRAT|EXTRA_PERSONALITIES)\.put\((NATIVE|CLIENT)\.get\(', line)
            if match:
                key, *variants = strings(line)
                extras[match[1], match[2], key] = variants
    return entries, extras

def approximate_width(value):
    # Rough relative glyph advance in em units; wider Cyrillic letters cost more.
    result = 0.0
    for ch in value:
        if unicodedata.combining(ch):
            continue
        if ch.isspace():
            result += .28
        elif ch in "жшщмюЖШЩМЮЫФД":
            result += .88
        elif ch in "гтзсfirtlI.,!:'":
            result += .36
        elif unicodedata.east_asian_width(ch) in ("W", "F"):
            result += 1
        else:
            result += .64 if ch.isupper() else .54
    return result

def placeholders(value):
    # Compare Android/Java printf placeholders without counting literal %%. 
    return Counter(re.findall(r'%(?:\d+\$)?[sdif]', value.replace('%%', '')))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--strict", action="store_true", help="Exit 1 if any warning is found.")
    parser.add_argument("--font", help="Optional actual font file; requires Pillow.")
    args = parser.parse_args()
    width = approximate_width
    if args.font:
        from PIL import ImageFont
        font = ImageFont.truetype(args.font, 100)
        width = lambda value: font.getlength(value) / 100
    entries, extras = parse(JAVA.read_text(encoding="utf-8"))
    russian = {}
    if RU.exists():
        for element in ET.parse(RU).getroot().findall("string"):
            russian[element.get("name")] = "".join(element.itertext()).strip()
    checked = warnings = 0
    for kind, references in (("NATIVE", NATIVE), ("CLIENT", CLIENT)):
        for key, fallback in references.items():
            reference = (russian.get(key) if kind == "NATIVE" else None) or fallback
            primary = entries.get((kind, key), [])
            bureau = extras.get(("BUREAUCRAT", kind, key), [])
            more = extras.get(("EXTRA_PERSONALITIES", kind, key), [])
            variants = (primary[:4] + [None] * 4)[:4]
            variants += (primary[4:5] or bureau[:1] or [None])
            variants += (more + [None] * 3)[:3]
            limit = max(width(reference) * 1.20, width(reference) + .85)
            for mode, value in zip(MODES, variants):
                checked += 1
                problems = []
                if not value:
                    problems.append("missing translation")
                else:
                    if "\n" in value or "\r" in value:
                        problems.append("line break")
                    if "…" in value or "..." in value:
                        problems.append("ellipsis")
                    if placeholders(value) != placeholders(reference):
                        problems.append("format placeholder mismatch")
                    if width(value) > limit:
                        problems.append(f"width {width(value) / max(width(reference), .01):.0%}")
                if problems:
                    warnings += 1
                    print(f"{kind}/{key} [{mode}]: {', '.join(problems)}; {value!r} (ref {reference!r})")
    print(f"Checked {checked} variants across {len(NATIVE) + len(CLIENT)} keys; {warnings} warnings.")
    return int(args.strict and warnings > 0)

if __name__ == "__main__":
    sys.exit(main())
