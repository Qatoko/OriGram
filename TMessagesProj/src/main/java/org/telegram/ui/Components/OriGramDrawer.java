package org.telegram.ui.Components;

import org.telegram.tlgen.*;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.Theme;

import java.util.IdentityHashMap;

/** Main-screen navigation drawer. It never replaces the underlying tabs or fragment stack. */
public final class OriGramDrawer extends FrameLayout implements NotificationCenter.NotificationCenterDelegate {
    private final Theme.ResourcesProvider provider;
    private final boolean fromRight;
    private final int account;
    private final long accountOwner;
    private java.util.function.BiConsumer<Long, Boolean> changeReadState, changeMuteState;
    private LinearLayout destinations;
    private final java.util.Set<String> collapsedSections = new java.util.HashSet<>();
    private Runnable rebuildDestinations;
    private ItemOptions chatOptions;
    private boolean layoutChanged;
    private boolean watchDrafts, draftReadInFlight, draftReadPending, draftReadQueued;
    private long draftOwner;
    private java.util.Set<Long> localDrafts = java.util.Collections.emptySet();
    private final Runnable readDrafts = () -> {
        draftReadQueued = false;
        loadLocalDrafts();
    };
    private boolean watchChats, observingChats, touching, refreshQueued, refreshPending;
    private long lastScrollAt;
    private static final int[] CHAT_EVENTS = {NotificationCenter.updateInterfaces,
            NotificationCenter.dialogsNeedReload, NotificationCenter.dialogsUnreadCounterChanged,
            NotificationCenter.notificationsSettingsUpdated, NotificationCenter.newDraftReceived,
            NotificationCenter.oriGramDraftInventoryChanged};
    private final Runnable refreshChats = new Runnable() {
        @Override public void run() {
            refreshQueued = false;
            if (removed || closing || !isAttachedToWindow() || destinations == null || !ownerIsCurrent()) return;
            if (refreshBlocked()) return;
            long remaining = 120L - (android.os.SystemClock.uptimeMillis() - lastScrollAt);
            if (remaining > 0L) {
                scheduleChatRefresh(remaining);
                return;
            }
            refreshPending = false;
            OriGramDrawerContent.refreshChats(destinations, account, localDrafts);
        }
    };
    private float downX, downY, downProgress;
    private boolean closeTracking, closeDragging;
    private final Runnable onClosed;
    private final View scrim;
    private final ScrollView panel;
    private final LinearLayout body, profile;
    private final IdentityHashMap<View, Integer> accessibility = new IdentityHashMap<>();
    private ValueAnimator animator;
    private float progress, rawDragProgress;
    private boolean followingDrag;
    private final OriGramGestureFollow dragMotion = new OriGramGestureFollow(0f, .001f, value -> {
        progress = value;
        render();
    });
    private boolean closing, removed;
    private Runnable pendingAction;
    private java.util.function.BooleanSupplier actionGuard;

    private static int dp(float value) { return AndroidUtilities.dp(value); }

    public static int resolvePanelWidthPx(int hostWidth) {
        return resolvePanelWidthPx(hostWidth, OriGramDrawerItems.preferredWidthDp());
    }

    public static int resolvePanelWidthPx(int hostWidth, float preferredWidthDp) {
        return Math.max(0, Math.min(dp(preferredWidthDp), hostWidth - dp(48)));
    }

    private int color(int key) { return Theme.getColor(key, provider); }

    public OriGramDrawer(Context context, Theme.ResourcesProvider provider, int account, boolean fromRight, Runnable onClosed) {
        super(context);
        this.provider = provider;
        this.fromRight = fromRight;
        this.account = account;
        this.accountOwner = UserConfig.getInstance(account).getClientUserId();
        this.onClosed = onClosed;
        setClickable(true);
        setFocusable(true);
        setClipChildren(true);
        scrim = new View(context);
        scrim.setBackgroundColor(OriGramDrawerItems.scrimColor());
        scrim.setOnClickListener(v -> close());
        scrim.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(scrim, new FrameLayout.LayoutParams(-1, -1));

        panel = new ScrollView(context) {
            @Override protected void onScrollChanged(int x, int y, int oldX, int oldY) {
                super.onScrollChanged(x, y, oldX, oldY);
                if (y != oldY) {
                    lastScrollAt = android.os.SystemClock.uptimeMillis();
                    resumeChatRefresh();
                }
            }
        };
        panel.setFillViewport(true);
        panel.setVerticalScrollBarEnabled(false);
        panel.setClipToOutline(true);
        panel.setClickable(true);
        GradientDrawable surface = new GradientDrawable();
        surface.setColor(color(Theme.key_windowBackgroundWhite));
        float r = dp(OriGramDrawerItems.cornerRadiusDp());
        surface.setCornerRadii(fromRight ? new float[]{r, r, 0, 0, 0, 0, r, r}
                : new float[]{0, 0, r, r, r, r, 0, 0});
        panel.setBackground(surface);
        addView(panel, new FrameLayout.LayoutParams(dp(OriGramDrawerItems.preferredWidthDp()), -1,
                (fromRight ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP));
        body = new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(12), dp(12), dp(12), dp(12));
        panel.addView(body, new ScrollView.LayoutParams(-1, -2));

        profile = createProfileCard(context, provider, account, OriGramDrawerItems.compactProfile());
        LinearLayout.LayoutParams profileParams = new LinearLayout.LayoutParams(-1, -2);
        profileParams.bottomMargin = dp(10);
        body.addView(profile, profileParams);
        scrim.setAlpha(0f);
        panel.setTranslationX((fromRight ? 1 : -1) * dp(OriGramDrawerItems.preferredWidthDp()));
    }

    /** Same profile surface in the drawer and its settings preview; no navigation in the preview. */
    public static LinearLayout createProfileCard(Context context, Theme.ResourcesProvider provider, int account, boolean compact) {
        return new DrawerProfileCard(context, provider, account, compact);
    }

    private static final class DrawerProfileCard extends LinearLayout {
        private final Theme.ResourcesProvider provider;
        private final int account;
        private final boolean compact, decorated;
        private final LinearLayout content;
        private final BackupImageView avatar;
        private final TextView name;
        private final AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable pattern;
        private long patternId;
        private org.telegram.messenger.MessagesController.PeerColor peerColor;
        private final android.graphics.Paint surfacePaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF avatarBounds = new android.graphics.RectF();

        DrawerProfileCard(Context context, Theme.ResourcesProvider provider, int account, boolean compact) {
            super(context);
            this.provider = provider;
            this.account = account;
            this.compact = compact;
            decorated = OriGramDrawerItems.profileSurface();
            setOrientation(VERTICAL);
            setClipToOutline(true);
            setWillNotDraw(false);
            setBackground(Theme.createRoundRectDrawable(dp(20), android.graphics.Color.TRANSPARENT));
            setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override public void getOutline(View view, android.graphics.Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(20));
                }
            });
            setForeground(Theme.createSimpleSelectorRoundRectDrawable(dp(20), 0x00000000,
                    Theme.getColor(Theme.key_listSelector, provider), 0xFF000000));
            FrameLayout stack = new FrameLayout(context);
            addView(stack, new LinearLayout.LayoutParams(-1, -2));
            content = new LinearLayout(context);
            content.setOrientation(compact ? HORIZONTAL : VERTICAL);
            content.setGravity(compact ? Gravity.CENTER_VERTICAL : Gravity.CENTER_HORIZONTAL);
            content.setPadding(dp(decorated && compact ? 26 : 12),
                    dp(compact ? 14 : 18), dp(12), dp(compact ? 14 : 18));
            final TLGen_User user = UserConfig.getInstance(account).getCurrentUser();
            final AvatarDrawable placeholder = new AvatarDrawable();
            placeholder.setInfo(account, user);
            avatar = new BackupImageView(context);
            final int size = compact ? 40 : 64;
            avatar.setRoundRadius(dp(size / 2f));
            avatar.getImageReceiver().setCurrentAccount(account);
            if (user != null) avatar.setForUserOrChat(user, placeholder);
            else avatar.setImageDrawable(placeholder);
            avatar.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            content.addView(avatar, new LinearLayout.LayoutParams(dp(size), dp(size)));

            name = new TextView(context);
            name.setText(user == null ? LocaleController.getString(R.string.MainTabsProfile) : UserObject.getUserName(user));
            name.setTextSize(compact ? 16 : 17);
            name.setTypeface(AndroidUtilities.bold());
            name.setGravity(compact ? Gravity.START | Gravity.CENTER_VERTICAL : Gravity.CENTER);
            name.setMaxLines(2);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams nameParams = compact
                    ? new LinearLayout.LayoutParams(0, -2, 1f)
                    : new LinearLayout.LayoutParams(-1, -2);
            if (compact) nameParams.setMarginStart(dp(decorated ? 24 : 12));
            else nameParams.topMargin = dp(8);
            content.addView(name, nameParams);
            if (decorated && user != null) {
                org.telegram.ui.Stars.ProfileGiftsView gifts = new org.telegram.ui.Stars.ProfileGiftsView(
                        context, account, user.id, avatar, null, provider);
                gifts.setCardDecoration(compact);
                stack.addView(gifts, LayoutHelper.createFrame(-1, -1));
            }
            stack.addView(content, LayoutHelper.createFrame(-1, -2));
            pattern = new AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable(this, false, dp(20),
                    AnimatedEmojiDrawable.CACHE_TYPE_ALERT_PREVIEW_STATIC);
            updateDecoration();
        }

        private void updateDecoration() {
            final TLGen_User user = UserConfig.getInstance(account).getCurrentUser();
            peerColor = null;
            patternId = 0;
            final int base = Theme.getColor(decorated ? Theme.key_actionBarDefault : Theme.key_windowBackgroundWhite, provider);
            if (decorated && user != null) {
                final org.telegram.messenger.MessagesController mc = org.telegram.messenger.MessagesController.getInstance(account);
                final TLRPC.EmojiStatus status = mc.isSuspiciousPeer(user.id) ? null : user.emoji_status;
                peerColor = org.telegram.messenger.MessagesController.PeerColor.fromCollectible(status);
                if (peerColor == null && mc.profilePeerColors != null) {
                    peerColor = mc.profilePeerColors.getColor(UserObject.getProfileColorId(user));
                }
                patternId = status instanceof TLRPC.TL_emojiStatusCollectible
                        ? ((TLRPC.TL_emojiStatusCollectible) status).pattern_document_id : UserObject.getOnlyProfileEmojiId(user);
                pattern.set(patternId, false);
                final boolean dark = provider != null ? provider.isDark() : Theme.isCurrentThemeDark();
                final int patternColor = peerColor != null && peerColor.patternColor != 0 ? peerColor.patternColor
                        : org.telegram.ui.PeerColorActivity.adaptProfileEmojiColor(peerColor == null ? base : peerColor.getBgColor1(dark));
                pattern.setColor(patternColor);
            }
            name.setTextColor(peerColor != null ? android.graphics.Color.WHITE
                    : Theme.getColor(decorated ? Theme.key_actionBarDefaultTitle : Theme.key_windowBackgroundWhiteBlackText, provider));
            surfacePaint.setShader(null);
            invalidate();
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (decorated) {
                pattern.attach();
                updateDecoration();
            }
        }

        @Override protected void onDetachedFromWindow() {
            if (decorated) pattern.detach();
            super.onDetachedFromWindow();
        }

        @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            surfacePaint.setShader(null);
        }

        @Override protected void onDraw(android.graphics.Canvas canvas) {
            super.onDraw(canvas);
            if (!decorated || getWidth() <= 0 || getHeight() <= 0) return;
            final boolean dark = provider != null ? provider.isDark() : Theme.isCurrentThemeDark();
            if (peerColor != null) {
                if (surfacePaint.getShader() == null) {
                    surfacePaint.setShader(new android.graphics.RadialGradient(getWidth() / 2f,
                            getHeight() * .60f, Math.max(getWidth() * .65f, getHeight()),
                            new int[]{peerColor.getBgColor2(dark), peerColor.getBgColor1(dark)},
                            null, android.graphics.Shader.TileMode.CLAMP));
                }
                surfacePaint.setColor(android.graphics.Color.WHITE);
            } else {
                surfacePaint.setColor(Theme.getColor(Theme.key_actionBarDefault, provider));
            }
            canvas.drawRect(0, 0, getWidth(), getHeight(), surfacePaint);
            if (patternId != 0 && patternId != -1 && avatar.getWidth() > 0) {
                avatarBounds.set(avatar.getX(), avatar.getY(), avatar.getX() + avatar.getWidth(), avatar.getY() + avatar.getHeight());
                if (compact) {
                    canvas.save();
                    canvas.translate(avatarBounds.centerX(), avatarBounds.centerY());
                    org.telegram.ui.Stars.StarGiftPatterns.drawPattern(canvas, pattern, getWidth(), getHeight(), 1f, .52f);
                    canvas.restore();
                } else {
                    org.telegram.ui.Stars.StarGiftPatterns.drawProfileAnimatedPattern(canvas, pattern,
                            getWidth(), getHeight(), 1f, avatarBounds, 1f);
                }
            }
        }
    }

    private boolean updateNavigationBadge;

    public void setUpdateNavigationBadge(boolean visible) {
        updateNavigationBadge = visible;
        View settings = destinations == null ? null : destinations.findViewWithTag(OriGramDrawerItems.Item.SETTINGS);
        boolean hasSettings = settings != null && settings.getVisibility() == VISIBLE;
        org.telegram.ui.OriGramSystemIconInstaller.setNavigationBadge(settings, visible && hasSettings, provider);
        boolean settingsElsewhere = OriGramDrawerItems.isVisible(OriGramDrawerItems.Item.SETTINGS);
        org.telegram.ui.OriGramSystemIconInstaller.setNavigationBadge(profile,
                visible && !hasSettings && !settingsElsewhere && profile.getVisibility() == VISIBLE, provider);
    }

    public void setProfileAction(Runnable action) {
        profile.setFocusable(true);
        profile.setOnClickListener(v -> close(action));
    }

    /** Keep account selection in the same scrollable drawer, not a second popup. */
    public void setAccountSection(java.util.List<View> accounts, Runnable addAccount) {
        if (accounts.isEmpty() && addAccount == null) return;
        OriGramActionButton expand = new OriGramActionButton(getContext(), provider,
                OriGramActionButton.Kind.EXPAND, LocaleController.getString(R.string.SettingsAccounts));
        body.addView(expand, new LinearLayout.LayoutParams(-1, -2));
        java.util.ArrayList<View> rows = new java.util.ArrayList<>();
        for (View row : accounts) {
            row.setMinimumHeight(dp(48));
            body.addView(row, new LinearLayout.LayoutParams(-1, -2));
            rows.add(row);
        }
        if (addAccount != null) {
            View add = destinationRow(R.drawable.msg_addbot, LocaleController.getString(R.string.AddAccount), addAccount);
            body.addView(add, new LinearLayout.LayoutParams(-1, -2));
            rows.add(add);
        }
        java.util.ArrayList<View> section = new java.util.ArrayList<>();
        section.add(expand);
        section.addAll(rows);
        OriGramSettingsCapsules.Group group = OriGramSettingsCapsules.wrap(body, provider, null,
                section.toArray(new View[0]));
        OriGramSettingsCapsules.Dependency dependency = OriGramSettingsCapsules.dependentRows(group, expand,
                rows.toArray(new View[0]));
        dependency.setExpanded(false, false);
        expand.setExpanded(false);
        expand.setOnClickListener(new OnClickListener() {
            private boolean expanded;
            @Override public void onClick(View v) {
                if (closing || removed) return;
                expanded = !expanded;
                expand.setExpanded(expanded);
                dependency.setExpanded(expanded, true);
            }
        });
    }

    public void setPanelHeader() {
        profile.setVisibility(GONE);
        TextView heading = new TextView(getContext());
        heading.setText(LocaleController.getString(fromRight
                ? R.string.OriGramDrawerRightPanel : R.string.OriGramDrawerLeftPanel));
        heading.setTextColor(color(Theme.key_windowBackgroundWhiteBlackText));
        heading.setTextSize(20);
        heading.setTypeface(AndroidUtilities.bold());
        heading.setGravity(Gravity.CENTER);
        heading.setPadding(dp(8), dp(14), dp(8), dp(14));
        body.addView(heading, new LinearLayout.LayoutParams(-1, -2));
    }

    /** Keep the editor reachable even if the user hides every navigation shortcut. */
    public void setEditorAction(Runnable edit) {
        OriGramActionButton configure = new OriGramActionButton(getContext(), provider,
                OriGramActionButton.Kind.ACTION, LocaleController.getString(R.string.OriGramDrawerTitle));
        configure.setOnClickListener(v -> close(edit));
        body.addView(configure, new LinearLayout.LayoutParams(-1, -2));
    }

    public void setDestinations(int account, boolean dark, int panel,
                                java.util.Map<OriGramDrawerItems.Item, Runnable> actions,
                                java.util.function.LongConsumer openChat) {
        watchChats = watchDrafts = false;
        collapsedSections.clear();
        // Shared layout has one state; split panels each have their own.
        collapsedSections.addAll(OriGramDrawerLayout.collapsedSections(account, panel));
        for (java.util.ArrayList<String> row : OriGramDrawerLayout.rowsForPanel(account, panel)) {
            for (String key : row) {
                if (OriGramDrawerLayout.action(key) == null && OriGramDrawerLayout.visible(account, key)) {
                    watchChats = true;
                    if (OriGramDrawerItems.draftIndicator() || OriGramDrawerLayout.DRAFTS.equals(key)) watchDrafts = true;
                }
            }
        }
        destinations = new LinearLayout(getContext());
        destinations.setOrientation(LinearLayout.VERTICAL);
        body.addView(destinations, new LinearLayout.LayoutParams(-1, -2));
        rebuildDestinations = () -> {
            OriGramDrawerContent.populate(destinations, provider, account, dark, panel,
                actions::containsKey, item -> close(actions.get(item)), did -> close(() -> openChat.accept(did)),
                (anchor, did) -> showChatMenu(anchor, did, panel), localDrafts, collapsedSections,
                () -> {
                    if (!closing && !removed && ownerIsCurrent())
                        OriGramDrawerLayout.saveCollapsedSections(account, panel, collapsedSections);
                });
            setUpdateNavigationBadge(updateNavigationBadge);
        };
        rebuildDestinations.run();
    }

    /** Validate the originating screen again after the closing animation. */
    public void setActionGuard(java.util.function.BooleanSupplier guard) {
        actionGuard = guard;
    }

    private boolean canExecuteAction() {
        return ownerIsCurrent() && (actionGuard == null || actionGuard.getAsBoolean());
    }

    public void setReadStateAction(java.util.function.BiConsumer<Long, Boolean> action) {
        changeReadState = action;
    }

    public void setMuteStateAction(java.util.function.BiConsumer<Long, Boolean> action) {
        changeMuteState = action;
    }

    private boolean ownerIsCurrent() {
        return accountOwner != 0 && UserConfig.getInstance(account).getClientUserId() == accountOwner;
    }

    /** Pinning and history are local; read-state changes explicitly use Telegram's native action. */
    private boolean showChatMenu(View anchor, long did, int side) {
        if (closing || removed || chatOptions != null || animator != null || progress < 1f
                || !anchor.isAttachedToWindow() || !ownerIsCurrent()) return false;
        TLGen_Dialog dialog = org.telegram.messenger.MessagesController.getInstance(account).dialogs_dict.get(did);
        boolean canRead = changeReadState != null && dialog != null
                && !(dialog instanceof TLGen_Dialog_dialogCommunity)
                && OriGramDrawerChats.chatArguments(account, did) != null;
        boolean unread = dialog != null && (dialog.unread_count > 0 || dialog.unread_mark);
        boolean canMute = changeMuteState != null && canRead && did != accountOwner
                && account == UserConfig.selectedAccount;
        boolean muted = canMute && org.telegram.messenger.MessagesController.getInstance(account).isDialogMuted(did, 0);
        boolean pinned = OriGramDrawerChats.pinned(account).contains(did);
        boolean canPin = OriGramDrawerChats.canPin(account, did);
        boolean hasVisit = OriGramDrawerChats.hasRecentVisit(account, did);
        if (!pinned && !canPin && !hasVisit && !canRead) return false;
        ItemOptions options = ItemOptions.makeOptions(this, provider, anchor);
        chatOptions = options;
        options.addIf(canRead, unread ? R.drawable.msg_markread : R.drawable.msg_markunread,
                LocaleController.getString(unread ? R.string.MarkAsRead : R.string.MarkAsUnread), () -> {
            if (closing || removed || !ownerIsCurrent()) return;
            changeReadState.accept(did, unread);
            queueChatRefresh();
        });
        options.addIf(canMute, muted ? R.drawable.msg_unmute : R.drawable.msg_mute,
                LocaleController.getString(muted ? R.string.Unmute : R.string.Mute), () -> {
            if (closing || removed || !ownerIsCurrent() || account != UserConfig.selectedAccount) return;
            changeMuteState.accept(did, !muted);
            queueChatRefresh();
        });
        options.addIf(pinned || canPin, 0, LocaleController.getString(pinned
                ? R.string.OriGramDrawerUnpinShortcut : R.string.OriGramDrawerPinShortcut), () -> {
            if (closing || removed || !ownerIsCurrent()) return;
            String key = OriGramDrawerLayout.chatKey(did);
            if (pinned) {
                if (!OriGramDrawerChats.pinned(account).contains(did)) return;
                OriGramDrawerLayout.setPanel(account, key, OriGramDrawerItems.RIGHT);
                OriGramDrawerChats.unpin(account, did);
            } else {
                if (!OriGramDrawerChats.pin(account, did)) return;
                if (side != OriGramDrawerItems.BOTH) OriGramDrawerLayout.moveToPanel(account, key, side);
            }
            OriGramDrawerLayout.persist(account);
            layoutChanged = true;
        });
        if (pinned && side != OriGramDrawerItems.BOTH) {
            int target = side == OriGramDrawerItems.LEFT ? OriGramDrawerItems.RIGHT : OriGramDrawerItems.LEFT;
            options.add(0, LocaleController.getString(target == OriGramDrawerItems.LEFT
                    ? R.string.OriGramDrawerMoveLeft : R.string.OriGramDrawerMoveRight), () -> {
                if (closing || removed || !ownerIsCurrent() || !OriGramDrawerChats.pinned(account).contains(did)) return;
                if (OriGramDrawerLayout.moveToPanel(account, OriGramDrawerLayout.chatKey(did), target))
                    layoutChanged = true;
            });
        }
        options.addIf(hasVisit, 0, LocaleController.getString(R.string.OriGramDrawerForgetRecent), () -> {
            if (closing || removed || !ownerIsCurrent()) return;
            if (OriGramDrawerChats.forgetRecent(account, did)) layoutChanged = true;
        });
        options.setOnDismiss(() -> {
            if (chatOptions != options) return;
            chatOptions = null;
            // Popup windows may consume the release of the original long press.
            touching = closeTracking = closeDragging = false;
            if (watchChats) queueChatRefresh();
            if (layoutChanged) {
                layoutChanged = false;
                post(() -> {
                    if (removed || closing || !isAttachedToWindow() || rebuildDestinations == null) return;
                    int scrollY = panel.getScrollY();
                    rebuildDestinations.run();
                    panel.post(() -> {
                        if (!removed && !closing) panel.scrollTo(0, scrollY);
                    });
                });
            }
        });
        options.show();
        if (!options.isShown()) {
            if (chatOptions == options) chatOptions = null;
            return false;
        }
        return true;
    }

    private void dismissChatMenu() {
        ItemOptions options = chatOptions;
        chatOptions = null;
        layoutChanged = false;
        if (options != null) options.dismiss();
    }

    private View destinationRow(int icon, CharSequence label, Runnable action) {
        return OriGramDrawerContent.createCell(getContext(), provider, icon, label, false, () -> close(action));
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        panel.getLayoutParams().width = resolvePanelWidthPx(width);
        WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(this);
        Insets safe = insets == null ? Insets.NONE : insets.getInsets(
                WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
        int top = dp(12) + safe.top, bottom = dp(12) + safe.bottom;
        int left = dp(12) + (fromRight ? 0 : safe.left), right = dp(12) + (fromRight ? safe.right : 0);
        if (body.getPaddingTop() != top || body.getPaddingBottom() != bottom
                || body.getPaddingLeft() != left || body.getPaddingRight() != right)
            body.setPadding(left, top, right, bottom);
        super.onMeasure(widthSpec, heightSpec);
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        render();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (getParent() instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) getParent();
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                if (child == this) continue;
                accessibility.put(child, child.getImportantForAccessibility());
                child.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            }
        }
        requestFocus();
        if (watchChats && !observingChats) {
            observingChats = true;
            for (int event : CHAT_EVENTS) NotificationCenter.getInstance(account).addObserver(this, event);
            queueChatRefresh();
        }
        if (watchDrafts) {
            draftOwner = UserConfig.getInstance(account).getClientUserId();
            org.telegram.messenger.MediaDataController.getInstance(account).loadDraftsIfNeed();
            queueLocalDraftRead();
        }
    }

    @Override public void didReceivedNotification(int id, int account, Object... args) {
        if (account != this.account || !observingChats || closing || removed || !ownerIsCurrent()) return;
        // Native changes use the in-memory projection. Local changes need a new header snapshot.
        if (watchDrafts && id == NotificationCenter.oriGramDraftInventoryChanged
                && args.length > 0 && Boolean.TRUE.equals(args[0])) queueLocalDraftRead();
        queueChatRefresh();
    }

    private void queueLocalDraftRead() {
        if (!watchDrafts || removed || closing || !isAttachedToWindow()) return;
        if (draftReadInFlight) {
            draftReadPending = true;
            return;
        }
        if (draftReadQueued) return;
        draftReadQueued = true;
        postDelayed(readDrafts, 150);
    }

    private void loadLocalDrafts() {
        if (removed || closing || !isAttachedToWindow() || draftOwner <= 0
                || UserConfig.getInstance(account).getClientUserId() != draftOwner) return;
        draftReadInFlight = true;
        draftReadPending = false;
        OriGramDraftInventory.loadShortcutDialogs(account, dialogs -> {
            draftReadInFlight = false;
            if (removed || closing || !isAttachedToWindow()
                    || UserConfig.getInstance(account).getClientUserId() != draftOwner) return;
            if (dialogs != null && !localDrafts.equals(dialogs)) {
                localDrafts = dialogs;
                queueChatRefresh();
            }
            if (draftReadPending) queueLocalDraftRead();
        });
    }

    private boolean refreshBlocked() {
        return touching || closeDragging || followingDrag || chatOptions != null || animator != null || progress < 1f;
    }

    private void queueChatRefresh() {
        refreshPending = true;
        resumeChatRefresh();
    }

    private void resumeChatRefresh() {
        if (refreshPending && !refreshBlocked()) scheduleChatRefresh(100L);
    }

    private void scheduleChatRefresh(long delay) {
        if (refreshQueued || !refreshPending || removed || closing || !isAttachedToWindow()) return;
        refreshQueued = true;
        postDelayed(refreshChats, delay);
    }

    private void render() {
        scrim.setAlpha(progress);
        int width = panel.getMeasuredWidth();
        if (width <= 0) width = resolvePanelWidthPx(getWidth());
        panel.setTranslationX((fromRight ? 1 : -1) * width * (1f - progress));
    }

    private void stopAnimation() {
        ValueAnimator old = animator;
        animator = null;
        if (old != null) old.cancel();
    }

    private float travelWidth() {
        int measured = panel.getMeasuredWidth();
        if (measured > 0) return measured;
        int hostWidth = getParent() instanceof View ? ((View) getParent()).getWidth() : getWidth();
        return Math.max(1, resolvePanelWidthPx(hostWidth));
    }

    private void followDrag(float target) {
        if (!followingDrag) {
            stopAnimation();
            followingDrag = true;
            dragMotion.snap(progress);
        }
        rawDragProgress = Math.max(0f, Math.min(1f, target));
        if (OriGramPressMotion.canAnimate(this)) dragMotion.setTarget(rawDragProgress);
        else dragMotion.snap(rawDragProgress);
    }

    private void stopDragMotion() {
        followingDrag = false;
        dragMotion.stop();
    }

    public void followOpening(float inwardDistance) {
        if (removed || closing) return;
        followDrag(inwardDistance / travelWidth());
    }

    public void releaseOpening(boolean cancelled) {
        if (removed || closing) return;
        float decisionProgress = followingDrag ? rawDragProgress : progress;
        if (cancelled || decisionProgress < .28f) close();
        else open();
    }

    @Override public boolean dispatchTouchEvent(android.view.MotionEvent event) {
        int action = event.getActionMasked();
        if (closing || removed) return true;
        if (action == android.view.MotionEvent.ACTION_DOWN) touching = true;
        else if (action == android.view.MotionEvent.ACTION_UP || action == android.view.MotionEvent.ACTION_CANCEL)
            touching = false;
        if (action == android.view.MotionEvent.ACTION_DOWN) {
            closeDragging = false;
            downX = event.getX();
            downY = event.getY();
            downProgress = progress;
            closeTracking = animator == null && !followingDrag && downX >= panel.getX()
                    && downX <= panel.getX() + panel.getWidth();
        } else if (action == android.view.MotionEvent.ACTION_MOVE && closeTracking && !closeDragging) {
            float outward = (event.getX() - downX) * (fromRight ? 1 : -1);
            float dy = Math.abs(event.getY() - downY);
            int slop = android.view.ViewConfiguration.get(getContext()).getScaledTouchSlop();
            if (outward > slop && outward > dy * 1.5f) {
                android.view.MotionEvent cancel = android.view.MotionEvent.obtain(event);
                cancel.setAction(android.view.MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(cancel);
                cancel.recycle();
                closeDragging = true;
            } else if (dy > slop || outward < -slop) closeTracking = false;
        }
        if (closeDragging) {
            if (action == android.view.MotionEvent.ACTION_MOVE) {
                float outward = (event.getX() - downX) * (fromRight ? 1 : -1);
                followDrag(downProgress - outward / travelWidth());
            } else if (action == android.view.MotionEvent.ACTION_UP
                    || action == android.view.MotionEvent.ACTION_CANCEL
                    || action == android.view.MotionEvent.ACTION_POINTER_DOWN) {
                closeTracking = closeDragging = false;
                if (action == android.view.MotionEvent.ACTION_POINTER_DOWN) touching = false;
                float decisionProgress = followingDrag ? rawDragProgress : progress;
                if (action == android.view.MotionEvent.ACTION_UP && decisionProgress < .72f) close();
                else open();
            }
            return true;
        }
        if (action == android.view.MotionEvent.ACTION_UP || action == android.view.MotionEvent.ACTION_CANCEL
                || action == android.view.MotionEvent.ACTION_POINTER_DOWN) closeTracking = false;
        boolean handled = super.dispatchTouchEvent(event);
        if (!touching) resumeChatRefresh();
        return handled;
    }

    public void open() {
        if (removed || closing) return;
        animateTo(1f, null);
    }

    public void close() { close(null); }

    public void close(Runnable action) {
        if (closing || removed) return;
        closing = true;
        dismissChatMenu();
        closeTracking = closeDragging = false;
        pendingAction = action;
        animateTo(0f, this::finish);
    }

    private void animateTo(float target, Runnable end) {
        // Release from the displayed position; only the raw distance decides the outcome.
        stopDragMotion();
        stopAnimation();
        if (!OriGramPressMotion.canAnimate(this) || progress == target) {
            progress = target;
            render();
            if (end != null) end.run();
            else resumeChatRefresh();
            return;
        }
        ValueAnimator motion = OriGramPreviewTransition.progressAnimator(progress, target, 300L);
        motion.setDuration(Math.max(100L, Math.round(300f * Math.abs(target - progress))));
        animator = motion;
        motion.addUpdateListener(a -> {
            if (animator != a) return;
            progress = (Float) a.getAnimatedValue();
            render();
        });
        motion.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (animator != motion) return;
                animator = null;
                if (end != null) end.run();
                else resumeChatRefresh();
            }
        });
        motion.start();
    }

    public void dismissImmediately() {
        pendingAction = null;
        finish();
    }

    private void finish() {
        if (removed) return;
        removed = true;
        dismissChatMenu();
        stopDragMotion();
        stopAnimation();
        Runnable action = pendingAction;
        pendingAction = null;
        if (getParent() instanceof ViewGroup) ((ViewGroup) getParent()).removeView(this);
        if (onClosed != null) onClosed.run();
        if (action != null && canExecuteAction()) action.run();
        actionGuard = null;
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility != VISIBLE && dragMotion != null && followingDrag) {
            // Complete the current visual target without leaving a frame callback in a hidden window.
            dragMotion.snap(rawDragProgress);
        }
    }

    @Override protected void onDetachedFromWindow() {
        dismissChatMenu();
        stopDragMotion();
        stopAnimation();
        removeCallbacks(refreshChats);
        removeCallbacks(readDrafts);
        draftReadQueued = draftReadPending = false;
        localDrafts = java.util.Collections.emptySet();
        refreshQueued = refreshPending = touching = false;
        if (observingChats) {
            observingChats = false;
            for (int event : CHAT_EVENTS) NotificationCenter.getInstance(account).removeObserver(this, event);
        }
        for (java.util.Map.Entry<View, Integer> entry : accessibility.entrySet())
            entry.getKey().setImportantForAccessibility(entry.getValue());
        accessibility.clear();
        pendingAction = null;
        if (!removed) {
            removed = true;
            actionGuard = null;
            if (onClosed != null) onClosed.run();
        }
        super.onDetachedFromWindow();
    }
}
