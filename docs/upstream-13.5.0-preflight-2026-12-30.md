# Подготовка перехода на Telegram Android 13.5.0 (7494)

30.12.2026. Состояние до интеграции, не отчёт о выполненном merge или сборке.

- Официальный репозиторий: [TelegramMessenger/Telegram-Android](https://github.com/TelegramMessenger/Telegram-Android).
- Общий предок и прежняя база 13.4.6 (7421): [4a0740d](https://github.com/TelegramMessenger/Telegram-Android/commit/4a0740dc2a41e53bbb563eee9dafdcf3999bb8d7).
- Новый upstream: [6121048](https://github.com/TelegramMessenger/Telegram-Android/commit/6121048fa20114a8a44534ffad0758a5587be63d), 30.12.2026 05:38:40 UTC. По API compare это один коммит после прежней базы; в gradle.properties указаны 13.5.0 и 7494.
- Проверенный OriGram: 0.3.36, [39e1664](https://github.com/Qatoko/OriGram/commit/39e16642cb1ff237ca4a997cce49ced45270d5f5), 2760 коммитов после общего предка по API compare.

## Инвентаризация

Три полных рекурсивных дерева Git API (truncated=false), без каталогов, сравнение mode+SHA для каждого пути. Деревья: база 76c351fe530ae4394af4dbc2446322e2d4afe268, upstream 3b40cf0cb067a302e3d6908dabb46fb5c777d2a6, OriGram fba6258e76492090d8cd55bd1437a01a3596cd93.

| Категория | Пути |
|---|---:|
| Изменены upstream (включая добавление/удаление) | 1268 |
| Добавлены upstream | 212 |
| Удалены upstream | 89 |
| Изменены существующие upstream | 967 |
| Изменены только upstream | 1097 |
| Изменены только OriGram | 4527 |
| Изменены обеими сторонами, итог различается | 171 |
| Одинаковые изменения | 0 |

Это пересечения путей, а не количество конфликтов Git: изменения в разных участках одного файла могут слиться автоматически. Переименования здесь считаются удалением и добавлением; бинарные ресурсы и gitlinks учитываются как отдельные пути. REST compare возвращает только первые 300 файлов; использован полный обход деревьев, а не ограниченный список.

### Изменённые gitlinks

- `TMessagesProj/jni/mtproto-engine`: 0ba93d87ea300178ad8d2c0f6acdf636163d0000 → 078496fc16bb32c0a3270b6f9832ff7442c8a572; OriGram: 0ba93d87ea300178ad8d2c0f6acdf636163d0000
- `TMessagesProj/jni/tgcalls`: acbf59f0b6108af3afff0d64c7125ac25a27884a → ae05179aa96988d19241faa865105ed56ffae488; OriGram: acbf59f0b6108af3afff0d64c7125ac25a27884a
- `TMessagesProj/jni/third_party/boost-regex`: 4cbcd3078e6ae10d05124379623a1bf03fcb9350 → —; OriGram: 4cbcd3078e6ae10d05124379623a1bf03fcb9350
- `TMessagesProj/jni/third_party/ffmpeg`: 74e4393595cf2b5857f0da925c4e0dd74ea306e5 → 97bfcd7fe358ea076d7a52b2dcd623df140bcfb6; OriGram: 74e4393595cf2b5857f0da925c4e0dd74ea306e5
- `TMessagesProj/jni/third_party/libprisma`: 94640c63c20eacdf70e37e23198d9ab53c802ebd → 4ecbce04572bfdb8245d353416b997ddb4447960; OriGram: 94640c63c20eacdf70e37e23198d9ab53c802ebd
- `TMessagesProj/jni/tinyasr`: 70dc7786290e6481693242ab9f296b6e446576e1 → e20edf8ddb7e5b29e5565ad5bbf35b15285e59f0; OriGram: 70dc7786290e6481693242ab9f296b6e446576e1
- `TMessagesProj/jni/tinylid`: 5fea3f090665ecec763589a5b1c5af43595e3e6d → —; OriGram: 5fea3f090665ecec763589a5b1c5af43595e3e6d

## Порядок интеграции

1. Синхронизировать чистый локальный master с origin/master, зафиксировать актуальные HEAD и upstream SHA; сохранить рабочие изменения пользователя. Не подменять версию базы без реального переноса исходников.
2. Выполнить локальный трёхсторонний merge с подтверждённым общим предком. Не заменять пересекающиеся файлы целиком версией одной стороны. Сохранить историю OriGram. До публикации разрешить конфликты и проверить также автоматически слитые изменения.
3. Сначала согласовать схему протокола, TLRPC, tgnet/JNI, нативные архивы и настройки модулей. Upstream compileSdk 36 и NDK 27.2.12479018 не являются указанием откатить локальные параметры OriGram; сохранить совместимую конфигурацию проекта и его пакет, подпись, Firebase и сборку Standalone. Проверить подмодули.
4. Затем контроллеры сообщений/хранилища/отправки/медиа: черновики, локальные GIF, уведомления, учёт владельца аккаунта, сохранение истории и локальных данных. Не вводить очистку хранилищ ради миграции.
5. Интегрировать ChatActivity, ChatActivityEnterView, ChatMessageCell, ThemeActivity, DialogsActivity, MainTabsActivity, ProfileActivity и общие UI-компоненты. Проверить персонализацию, обе боковые панели, жесты, капсулы, собственные иконки и нативные изменения.
6. Вернуть штатные проверки WSL/pre-commit; сборка ARM64 Standalone, unit-тесты, проверка APK и сценариев обновления поверх существующего клиента. Проверить запуск, аккаунты/переключение, сообщения и медиа, черновики, уведомления, поиск, темы форумов, профиль, звонки, клавиатуру и жесты. Только после готового переноса изменить базу в gradle.properties и увеличить ORIGRAM_VERSION; не выпускать промежуточную сборку с ложным номером базы.

## Отдельно: фильтр найденных сообщений в самой переписке

Исследованы исходники OriGram 0.3.36 и upstream 13.5.0. В обеих версиях ChatActivity имеет нативный MessagesSearchAdapter (отдельный список) и setFilterMessages/updateFilteredMessages (реальные ячейки истории для тегов «Избранного»). MediaDataController предоставляет getFoundMessageObjects(), searchEndReached(), loadMoreSearchMessages() и уведомления chatSearchResultsAvailable/Loading с classGuid.

Отдельный список — не требуемый результат. Путь тегов ближе к задаче, но его нельзя просто включить для всех чатов:
- updateFilteredMessages принудительно выставляет messageOwner.out=true и сбрасывает isOutOwnerCached; это недопустимо для входящих сообщений и общих объектов истории.
- Вспомогательный filteredMessagesDict индексируется только ID, хотя поиск может включать mergeDialogId. Нужен ключ диалог + сообщение или ограничение области первой версии.
- Текущий алгоритм дополняет альбомы другими элементами из groupedMessagesMap и изменяет общие группировки. Для режима «только совпадения» нужна изолированная проекция с заранее определённой семантикой альбомов, без мутаций исходной истории.
- saveScrollOnFilterToggle сохраняет ближайшее видимое совпадение, а при выходе может запросить контекст вокруг найденного сообщения. Для желаемого возврата к исходному месту требуется отдельный якорь до включения фильтра и проверка его восстановления.
- Не смешивать состояние фильтра с searchingFiltered для тегов, хештегами, глобальным поиском и нативным отдельным списком; при новом запросе, закрытии, смене аккаунта и поздних callback проверять область/поколение.

После интеграции 13.5.0 повторно проверить эти точки и реализовать изолированный opt-in режим сначала для одного обычного диалога без объединённой истории. Использовать серверные страницы штатного поиска, не фильтровать только загруженный участок чата. Проверки: входящее/исходящее, отсутствие совпадений, несколько страниц, удалённое/отредактированное сообщение, дубли, отмена, смена запроса и возврат к позиции, затем каналы, темы, объединённая история и альбомы. Пока рабочий поиск не изменён.

## Полный список пересекающихся путей

A — добавлен, D — удалён, M — изменён относительно общего предка. Проверять каждый путь при интеграции, даже если Git не показывает текстовый конфликт.

| Путь | Telegram | OriGram |
|---|---|---|
| `TMessagesProj/build.gradle` | M | M |
| `TMessagesProj/jni/CMakeLists.txt` | M | M |
| `TMessagesProj/jni/tgnet/ConnectionsManager.cpp` | M | M |
| `TMessagesProj/jni/tgnet/Defines.h` | M | M |
| `TMessagesProj/proguard-rules.pro` | M | M |
| `TMessagesProj/src/main/AndroidManifest.xml` | M | M |
| `TMessagesProj/src/main/java/org/telegram/messenger/AndroidUtilities.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/messenger/ApplicationLoader.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/messenger/DownloadController.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/messenger/Emoji.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/messenger/FeedReports.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/messenger/FileLoadOperation.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/messenger/FileLoader.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/messenger/FileLog.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/messenger/FileRefController.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/messenger/ImageLoader.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/messenger/ImageReceiver.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/messenger/LocaleController.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/messenger/MediaController.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/messenger/MediaDataController.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/messenger/MessageCustomParamsHelper.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/messenger/MessageObject.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/messenger/MessagesController.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/messenger/MessagesStorage.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/messenger/NotificationCenter.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/messenger/NotificationsController.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/messenger/PushListenerController.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/messenger/SendMessagesHelper.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/messenger/SharedConfig.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/messenger/TranslateController.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/messenger/UserConfig.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/messenger/browser/Browser.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/tgnet/ConnectionsManager.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/tgnet/TLRPC.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/ActionBar/ActionBarLayout.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/ActionBar/ActionBarMenuItem.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/ActionBar/ActionBarMenuSubItem.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/ActionBar/ActionBarPopupWindow.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/ActionBar/AlertDialog.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/ActionBar/BaseFragment.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/ActionBar/BottomSheet.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/ActionBar/EmojiThemes.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/ActionBar/MenuOverlayHost.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/ActionBar/SimpleActionBar.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/ActionBar/SimpleActionBarMenuOverlay.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/ActionBar/SimpleTextView.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/ActionBar/Theme.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Adapters/DialogsAdapter.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/ArticleViewer.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/AudioRecorderSettingsActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/CacheControlActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/CallLogActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Cells/AccountSelectCell.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Cells/ChatMessageCell.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Cells/ChatMessagePoll.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Cells/ChatMessageTransitionParams.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Cells/ContextLinkCell.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Cells/DialogCell.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Cells/FeedItemCell.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Cells/GroupCreateUserCell.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Cells/ProfileSearchCell.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Cells/SessionCell.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Cells/ShareDialogCell.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Cells/TextCell.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Cells/ThemePreviewMessagesCell.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Cells/ThemesHorizontalListCell.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Cells/UserCell.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Cells/WallpaperCell.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/ChatActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/ChooseChannelFragment.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/AIEditorAlert.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/AlertsCreator.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/AudioPlayerAlert.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/AvatarDrawable.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/AvatarsDrawable.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/AvatarsListDrawable.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/BackButtonMenu.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/BotProfileWidgetPage.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/ChatActivityEnterView.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/ChatAttachAlert.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/ChatAttachAlertAudioLayout.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/ChatAttachAlertContactsLayout.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/ChatAttachAlertDocumentLayout.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/ChatAttachAlertLocationLayout.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/ChatAttachAlertPhotoLayout.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/ChatAttachAlertPollLayout.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/ChatAvatarContainer.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/ChatGreetingsView.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/CrossOutDrawable.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/EmojiView.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/FilterTabsView.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/Forum/ForumUtilities.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/InstantCameraView2.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/ItemOptions.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/MediaActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/Reactions/ReactionsEffectOverlay.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/Reactions/ReactionsLayoutInBubble.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/RecyclerListView.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/ScrollSlidingTextTabStrip.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/SearchViewPager.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/ShareAlert.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/SharedMediaLayout.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/TranslateAlert2.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/TranslateButton.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/VideoPlayer.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/ViewPagerFixed.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/glass/GlassTabView.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/poll/buttons/PollButtonDrawable.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/voip/VoIPHelper.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/ContactsActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/ContentPreviewViewer.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/DataSettingsActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/DebugSettingsActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/DialogsActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Dictation/DictationController.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Dictation/SpeechSettingsActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/FilterCreateActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/FiltersSetupActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Gifts/GiftSheet.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Gifts/ProfileGiftsContainer.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/IntroActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/LaunchActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/LocationActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/LoginActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/MainTabsActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/MessageSendPreview.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/NewsActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/NotificationsCustomSettingsActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/NotificationsSettingsActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/PeerColorActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/PhotoViewer.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/PremiumPreviewFragment.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/PrivacySettingsActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/PrivacyUsersActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/ReactionsDoubleTapManageActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/RoundVideoSettingsActivity.java` | M | D |
| `TMessagesProj/src/main/java/org/telegram/ui/SelectAnimatedEmojiDialog.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/SessionsActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/SettingsActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Stars/ProfileGiftsView.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Stars/StarsIntroActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Stars/StarsReactionsSheet.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/StickersActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Stories/DialogStoriesCell.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Stories/PeerStoriesView.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Stories/ProfileStoriesView.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Stories/StoriesUtilities.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/Stories/recorder/StoryRecorder.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/TextMessageEnterTransition.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/ThemeActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/ThemePreviewActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/WallpapersListActivity.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/iv/ChatAttachAlertRichLayout.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/iv/RichEditor.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/iv/RichEditorListView.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/iv/RichTextCell.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/ui/web/WebBrowserSettings.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/utils/pip/FloatingHost.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/utils/recorder/round/RoundVideoCameraController.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/utils/recorder/round/RoundVideoCodecRecorder.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/utils/recorder/round/RoundVideoMp4Writer.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/utils/recorder/round/RoundVideoRemuxer.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/utils/recorder/round/RoundVideoSession.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/utils/settings/SharedSettings.java` | M | M |
| `TMessagesProj/src/main/java/org/telegram/utils/twidget/WidgetMedia.java` | M | M |
| `TMessagesProj/src/main/res/values/strings.xml` | M | M |
| `TMessagesProj_AppStandalone/build.gradle` | M | M |
| `build.gradle` | M | M |
| `buildSrc/src/main/kotlin/org/telegram/schemetests/plan/SchemeTestRules.kt` | M | M |
| `gradle.properties` | M | M |

Не проверено: собственно merge, число текстовых конфликтов, совместимость компиляции, бинарная сборка, устройство.
