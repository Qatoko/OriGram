package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.content.DialogInterface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tlgen.*;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RLottieImageView;
import org.telegram.ui.Components.OriGramActionButton;
import org.telegram.ui.Components.OriGramToggleButton;
import org.telegram.ui.Components.OriGramInlineLabelIcon;
import org.telegram.ui.Components.OriGramSettingsCapsules;

public class SessionBottomSheet extends BottomSheet {

    TLGen_Authorization session;
    BaseFragment parentFragment;
    RLottieImageView imageView;

    public SessionBottomSheet(BaseFragment fragment, TLGen_Authorization session, boolean isCurrentSession, Callback callback) {
        super(fragment.getParentActivity(), false);
        setOpenNoDelay(true);
        Context context = fragment.getParentActivity();
        this.session = session;
        this.parentFragment = fragment;
        final Theme.ResourcesProvider provider = fragment.getResourceProvider();
        OriGramSettingsCapsules.configureCompactControlSheet(this, provider);

        LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(LinearLayout.VERTICAL);
        linearLayout.setPadding(dp(12), 0, dp(12), dp(12));

        imageView = new RLottieImageView(context);
        imageView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                if (!imageView.isPlaying() && imageView.getAnimatedDrawable() != null) {
                    imageView.getAnimatedDrawable().setCurrentFrame(40);
                    imageView.playAnimation();
                }
            }
        });
        imageView.setScaleType(ImageView.ScaleType.CENTER);
        linearLayout.addView(imageView, LayoutHelper.createLinear(70, 70, Gravity.CENTER_HORIZONTAL, 0, 16, 0, 0));

        TextView nameView = new TextView(context);
        nameView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        nameView.setTypeface(AndroidUtilities.bold());
        ThemeBind.textColor(nameView, Theme.key_windowBackgroundWhiteBlackText);
        nameView.setGravity(Gravity.CENTER);
        linearLayout.addView(nameView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL, 21, 12, 21, 0));

        TextView timeView = new TextView(context);
        ThemeBind.textColor(timeView, Theme.key_windowBackgroundWhiteGrayText);
        timeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        timeView.setGravity(Gravity.CENTER);
        linearLayout.addView(timeView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL, 21, 4, 21, 21));


        String timeText;
        if ((session.flags & 1) != 0) {
            timeText = LocaleController.getString(R.string.Online);
        } else {
            timeText = LocaleController.formatDateTime(session.date_active, true);
        }
        timeView.setText(timeText);

        StringBuilder stringBuilder = new StringBuilder();
        if (session.device_model.length() != 0) {
            stringBuilder.append(session.device_model);
        }
        if (stringBuilder.length() == 0) {
            if (session.platform.length() != 0) {
                stringBuilder.append(session.platform);
            }
            if (session.system_version.length() != 0) {
                if (session.platform.length() != 0) {
                    stringBuilder.append(" ");
                }
                stringBuilder.append(session.system_version);
            }
        }
        nameView.setText(stringBuilder);
        setAnimation(session, imageView);

        java.util.ArrayList<View> facts = new java.util.ArrayList<>();
        facts.add(addFact(linearLayout, provider, R.string.Application, session.app_name + " " + session.app_version, false));
        if (session.sim_bind_primary) {
            facts.add(addFact(linearLayout, provider, R.string.SimBindSessionPrimary,
                    LocaleController.getString(R.string.SimBindSessionPrimaryInfo), false));
        }
        if (!session.country.isEmpty()) {
            facts.add(addFact(linearLayout, provider, R.string.Location, session.country, true));
        }
        if (!session.ip.isEmpty()) {
            facts.add(addFact(linearLayout, provider, R.string.IpAddress, session.ip, true));
        }
        OriGramSettingsCapsules.wrap(linearLayout, provider, null, facts.toArray(new View[0]));

        java.util.ArrayList<View> permissions = new java.util.ArrayList<>();
        if (secretChatsEnabled(session)) {
            OriGramToggleButton secret = new OriGramToggleButton(context, provider,
                    OriGramSettingsCapsules.labelWithHint(LocaleController.getString(R.string.AcceptSecretChats),
                            LocaleController.getString(R.string.AcceptSecretChatsDescription), provider));
            secret.setChecked(!session.encrypted_requests_disabled);
            secret.setOnClickListener(v -> {
                session.encrypted_requests_disabled = !session.encrypted_requests_disabled;
                secret.setChecked(!session.encrypted_requests_disabled);
                uploadSessionSettings();
            });
            linearLayout.addView(secret, new LinearLayout.LayoutParams(-1, -2));
            permissions.add(secret);
        }
        if (acceptCallsEnabled(session)) {
            OriGramToggleButton calls = new OriGramToggleButton(context, provider,
                    OriGramSettingsCapsules.labelWithHint(LocaleController.getString(R.string.AcceptCalls),
                            LocaleController.getString(R.string.AcceptCallsChatsDescription), provider));
            calls.setChecked(!session.call_requests_disabled);
            calls.setOnClickListener(v -> {
                session.call_requests_disabled = !session.call_requests_disabled;
                calls.setChecked(!session.call_requests_disabled);
                uploadSessionSettings();
            });
            linearLayout.addView(calls, new LinearLayout.LayoutParams(-1, -2));
            permissions.add(calls);
        }
        if (!permissions.isEmpty()) {
            OriGramSettingsCapsules.wrap(linearLayout, provider, null, permissions.toArray(new View[0]));
        }

        if (!isCurrentSession) {
            OriGramActionButton buttonTextView = new OriGramActionButton(context, provider,
                    OriGramActionButton.Kind.DESTRUCTIVE, LocaleController.getString(R.string.TerminateSession));
            OriGramInlineLabelIcon.apply(buttonTextView, R.drawable.msg_block2);
            LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(-1, -2);
            buttonParams.topMargin = dp(8);
            linearLayout.addView(buttonTextView, buttonParams);

            buttonTextView.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    AlertDialog.Builder builder = new AlertDialog.Builder(parentFragment.getParentActivity());
                    final boolean[] param = new boolean[1];
                    String buttonText;
                    builder.setMessage(LocaleController.getString(R.string.TerminateSessionText));
                    builder.setTitle(LocaleController.getString(R.string.AreYouSureSessionTitle));
                    buttonText = LocaleController.getString(R.string.Terminate);

                    builder.setPositiveButton(buttonText, (dialogInterface, option) -> {
                        callback.onSessionTerminated(session);
                        dismiss();
                    });
                    builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
                    AlertDialog alertDialog = builder.create();
                    fragment.showDialog(alertDialog);
                    TextView button = (TextView) alertDialog.getButton(DialogInterface.BUTTON_POSITIVE);
                    if (button != null) {
                        ThemeBind.textColor(button, Theme.key_text_RedBold);
                    }
                }
            });
        }

        ScrollView scrollView = new ScrollView(context);
        scrollView.setVerticalScrollBarEnabled(false);
        scrollView.addView(linearLayout);
        setCustomView(scrollView);
        setOriGramNavigationScroll(scrollView);
    }

    private View addFact(LinearLayout parent, Theme.ResourcesProvider provider, int title, String value, boolean copyable) {
        TextView fact;
        if (copyable) {
            OriGramActionButton action = new OriGramActionButton(parent.getContext(), provider,
                    OriGramActionButton.Kind.ACTION, "");
            action.setOnClickListener(v -> copyText(value));
            action.setOnLongClickListener(v -> { copyText(value); return true; });
            fact = action;
        } else {
            fact = new TextView(parent.getContext());
            fact.setGravity(Gravity.CENTER);
            fact.setPadding(dp(8), dp(6), dp(8), dp(6));
            fact.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            ThemeBind.textColor(fact, Theme.key_windowBackgroundWhiteBlackText);
        }
        fact.setText(OriGramSettingsCapsules.labelWithHint(value, LocaleController.getString(title), provider));
        parent.addView(fact, new LinearLayout.LayoutParams(-1, -2));
        return fact;
    }

    private boolean acceptCallsEnabled(TLGen_Authorization session) {
        return session.api_id != 22;
    }

    private boolean secretChatsEnabled(TLGen_Authorization session) {
        return session.api_id != 2040 && session.api_id != 2496;
    }

    private void uploadSessionSettings() {
        TLMethod_account_changeAuthorizationSettings req = new TLMethod_account_changeAuthorizationSettings();
        req.encrypted_requests_disabled = session.encrypted_requests_disabled;
        req.call_requests_disabled = session.call_requests_disabled;
        req.flags = 1 | 2;
        req.hash = session.hash;
        ConnectionsManager.getInstance(currentAccount).sendRequest(req, (response, error) -> {

        });
    }

    private void copyText(String text) {
        android.content.ClipboardManager clipboard = (android.content.ClipboardManager)
                ApplicationLoader.applicationContext.getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard == null) return;
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("session", text));
        BulletinFactory.of(getContainer(), null).createCopyBulletin(LocaleController.getString(R.string.TextCopied)).show();
    }

    private void setAnimation(TLGen_Authorization session, RLottieImageView imageView) {
        String platform = session.platform.toLowerCase();
        if (platform.isEmpty()) {
            platform = session.system_version.toLowerCase();
        }
        String deviceModel = session.device_model.toLowerCase();
        final boolean web = (!platform.contains("android") && !platform.contains("ios")) || (session.app_name != null && session.app_name.toLowerCase().contains("web"));
        int iconId;
        int colorKey, colorKey2;
        boolean animation = true;


        if (web && deviceModel.contains("safari")) {
            iconId = R.raw.safari_30;
            colorKey = Theme.key_avatar_backgroundPink;
            colorKey2 = Theme.key_avatar_background2Pink;
        } else if (web && deviceModel.contains("edge")) {
            iconId = R.raw.edge_30;
            colorKey = Theme.key_avatar_backgroundPink;
            colorKey2 = Theme.key_avatar_background2Pink;
        } else if (web && deviceModel.contains("chrome")) {
            iconId = R.raw.chrome_30;
            colorKey = Theme.key_avatar_backgroundPink;
            colorKey2 = Theme.key_avatar_background2Pink;
        } else if (web && deviceModel.contains("firefox")) {
            iconId = R.raw.firefox_30;
            colorKey = Theme.key_avatar_backgroundRed;
            colorKey2 = Theme.key_avatar_background2Red;
        } else if (web && (deviceModel.contains("opera") || deviceModel.contains("firefox") || deviceModel.contains("vivaldi"))) {
            animation = false;
            if (deviceModel.contains("opera")) {
                iconId = R.drawable.device_web_opera;
            } else if (deviceModel.contains("firefox")) {
                iconId = R.drawable.device_web_firefox;
            } else {
                iconId = R.drawable.device_web_other;
            }
            colorKey = Theme.key_avatar_backgroundPink;
            colorKey2 = Theme.key_avatar_background2Pink;
        } else if (platform.contains("ubuntu")) {
            iconId = R.raw.ubuntu_30;
            colorKey = Theme.key_avatar_backgroundBlue;
            colorKey2 = Theme.key_avatar_background2Blue;
        } else if (platform.contains("linux")) {
            iconId = R.raw.linux_30;
            colorKey = Theme.key_avatar_backgroundBlue;
            colorKey2 = Theme.key_avatar_background2Blue;
        } else if (platform.contains("ios")) {
            iconId = deviceModel.contains("ipad") ? R.raw.ipad_30 : R.raw.iphone_30;
            colorKey = Theme.key_avatar_backgroundBlue;
            colorKey2 = Theme.key_avatar_background2Blue;
        } else if (platform.contains("windows")) {
            iconId = R.raw.windows_30;
            colorKey = Theme.key_avatar_backgroundCyan;
            colorKey2 = Theme.key_avatar_background2Cyan;
        } else if (platform.contains("macos")) {
            iconId = R.raw.mac_30;
            colorKey = Theme.key_avatar_backgroundCyan;
            colorKey2 = Theme.key_avatar_background2Cyan;
        } else if (platform.contains("android")) {
            iconId = R.raw.android_30;
            colorKey = Theme.key_avatar_backgroundGreen;
            colorKey2 = Theme.key_avatar_background2Green;
        } else {
            if (session.app_name.toLowerCase().contains("desktop")) {
                iconId = R.raw.windows_30;
                colorKey = Theme.key_avatar_backgroundCyan;
                colorKey2 = Theme.key_avatar_background2Cyan;
            } else {
                iconId = R.raw.chrome_30;
                colorKey = Theme.key_avatar_backgroundPink;
                colorKey2 = Theme.key_avatar_background2Pink;
            }
        }

        ThemeBind.fillBackground(imageView, Theme.createCircleDrawable(dp(42), Theme.getColor(colorKey)), ThemeBind.of(colorKey));
//        imageView.setBackground(new SessionCell.CircleGradientDrawable(AndroidUtilities.dp(42), Theme.getColor(colorKey), Theme.getColor(colorKey2)));
        if (animation) {
            int[] colors = new int[]{0x000000, Theme.getColor(colorKey)};
            imageView.setAnimation(iconId, 50, 50, colors);
        } else {
            imageView.setImageDrawable(ContextCompat.getDrawable(getContext(), iconId));
        }
    }

    public interface Callback {
        void onSessionTerminated(TLGen_Authorization session);
    }

    @Override
    public void show() {
        super.show();
        imageView.playAnimation();
    }
}
