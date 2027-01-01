package org.telegram.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.OriGramActionButton;
import org.telegram.ui.Components.OriGramDropdown;
import org.telegram.ui.Components.OriGramSettingsCapsules;
import org.telegram.ui.Components.OriGramVoicePresetSheet;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.utils.recorder.audio.AudioRecordingSession;
import org.telegram.utils.settings.SharedSettings;

/** OriGram sound settings. */
public class AudioRecorderSettingsActivity extends BaseFragment {
    private static final int TYPE_HEADER = 0;
    private static final int TYPE_NOISE = 1;
    private static final int TYPE_EFFECTS = 2;
    private static final int TYPE_INFO = 3;

    private RecyclerListView listView;

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        simpleActionBar.setBackButtonImage(R.drawable.ic_ab_back);
        simpleActionBar.setTitle(OriGramSettingsStrings.ogText("sounds"));
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) finishFragment();
            }
        });

        FrameLayout frameLayout = new FrameLayout(context);
        fragmentView = frameLayout;

        listView = new RecyclerListView(context);
        listView.setLayoutManager(new LinearLayoutManager(context));
        listView.setVerticalScrollBarEnabled(false);
        listView.setAdapter(new ListAdapter());
        OriGramSettingsCapsules.install(listView, getResourceProvider(), type -> type != TYPE_INFO);
        frameLayout.addView(listView, LayoutHelper.createFrame(
                LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        return fragmentView;
    }

    private boolean noiseSuppressionEnabled() {
        return SharedSettings.audioRecorderNoiseSuppression.get()
                == AudioRecordingSession.NoiseSuppression.RNNOISE;
    }

    private class ListAdapter extends RecyclerListView.SelectionAdapter {
        @Override
        public int getItemCount() {
            return 4;
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            return false; // Shared controls handle their own touch and accessibility.
        }

        @Override
        public int getItemViewType(int position) {
            return position;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            Context context = parent.getContext();
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            if (viewType == TYPE_INFO) {
                row.setPadding(AndroidUtilities.dp(18), AndroidUtilities.dp(4),
                        AndroidUtilities.dp(18), AndroidUtilities.dp(8));
            } else {
                OriGramSettingsCapsules.applyRowInsets(row, false);
            }

            View control;
            switch (viewType) {
                case TYPE_HEADER:
                    control = OriGramSettingsCapsules.heading(context, getResourceProvider(),
                            LocaleController.getString(R.string.AudioRecorderSettings));
                    break;
                case TYPE_NOISE:
                    control = new OriGramDropdown(context, getResourceProvider(),
                            LocaleController.getString(R.string.AudioRecorderNoiseSuppression),
                            new String[]{
                                    LocaleController.getString(R.string.AudioRecorderNoiseSuppressionOff),
                                    LocaleController.getString(R.string.AudioRecorderNoiseSuppressionRNNoise)
                            }, index -> index == (noiseSuppressionEnabled() ? 1 : 0),
                            index -> SharedSettings.audioRecorderNoiseSuppression.set(index == 0
                                    ? AudioRecordingSession.NoiseSuppression.DISABLED
                                    : AudioRecordingSession.NoiseSuppression.RNNOISE),
                            false, null);
                    break;
                case TYPE_EFFECTS:
                    OriGramActionButton effects = new OriGramActionButton(context, getResourceProvider(),
                            OriGramActionButton.Kind.PANEL, OriGramSettingsStrings.ogText("voice_effect_manage"));
                    effects.setOnClickListener(v -> {
                        if (getParentActivity() != null) {
                            showDialog(new OriGramVoicePresetSheet(getParentActivity(), getResourceProvider()));
                        }
                    });
                    control = effects;
                    break;
                default:
                    TextView info = new TextView(context);
                    info.setText(LocaleController.getString(R.string.AudioRecorderGeneralInfo));
                    info.setTextSize(OriGramSettingsCapsules.CONTROL_VALUE_SP);
                    info.setTextColor(OriGramSettingsCapsules.secondaryTextColor(getResourceProvider()));
                    info.setGravity(Gravity.CENTER);
                    control = info;
                    break;
            }
            row.addView(control, new LinearLayout.LayoutParams(-1, -2));
            row.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            return new RecyclerListView.Holder(row);
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            if (holder.getItemViewType() == TYPE_NOISE) {
                OriGramDropdown dropdown = (OriGramDropdown) ((LinearLayout) holder.itemView).getChildAt(0);
                dropdown.setStandaloneOverlay(getSimpleMenuOverlay());
                dropdown.refresh();
            }
        }
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }
}
