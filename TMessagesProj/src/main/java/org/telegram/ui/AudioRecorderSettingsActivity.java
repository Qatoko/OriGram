package org.telegram.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Cells.TextSettingsCell;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.utils.recorder.audio.AudioRecordingSession;
import org.telegram.utils.settings.SharedSettings;

/** OriGram sound settings. */
public class AudioRecorderSettingsActivity extends BaseFragment {
    private static final int TYPE_HEADER = 0;
    private static final int TYPE_VALUE = 1;
    private static final int TYPE_INFO = 2;

    private static final int ROW_GENERAL_HEADER = 0;
    private static final int ROW_NOISE_SUPPRESSION = 1;
    private static final int ROW_VOICE_EFFECTS = 2;
    private static final int ROW_GENERAL_INFO = 3;
    private static final int ROW_COUNT = 4;

    private RecyclerListView listView;
    private ListAdapter adapter;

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
                if (id == -1) {
                    finishFragment();
                }
            }
        });

        FrameLayout frameLayout = new FrameLayout(context);
        fragmentView = frameLayout;

        listView = new RecyclerListView(context);
        listView.setSectionsDrawBackground(true);
        listView.setSections();
        listView.setLayoutManager(new LinearLayoutManager(context));
        listView.setVerticalScrollBarEnabled(false);
        listView.setAdapter(adapter = new ListAdapter(context));
        listView.setOnItemClickListener((view, position) -> onRowClicked(position));
        frameLayout.addView(listView, LayoutHelper.createFrame(
                LayoutHelper.MATCH_PARENT,
                LayoutHelper.MATCH_PARENT
        ));
        return fragmentView;
    }

    private void onRowClicked(int position) {
        if (position == ROW_NOISE_SUPPRESSION) {
            showNoiseSuppressionChoice();
        } else if (position == ROW_VOICE_EFFECTS && getParentActivity() != null) {
            showDialog(new org.telegram.ui.Components.OriGramVoicePresetSheet(getParentActivity(), getResourceProvider()));
        }
    }

    private void showNoiseSuppressionChoice() {
        if (getParentActivity() == null) return;
        BottomSheet.Builder builder = new BottomSheet.Builder(getParentActivity(), false, getResourceProvider());
        builder.setTitle(LocaleController.getString(R.string.AudioRecorderNoiseSuppression));
        builder.setItems(new CharSequence[]{
                LocaleController.getString(R.string.AudioRecorderNoiseSuppressionOff),
                LocaleController.getString(R.string.AudioRecorderNoiseSuppressionRNNoise)
        }, (dialog, index) -> {
            SharedSettings.audioRecorderNoiseSuppression.set(index == 0
                    ? AudioRecordingSession.NoiseSuppression.DISABLED
                    : AudioRecordingSession.NoiseSuppression.RNNOISE);
            adapter.notifyItemChanged(ROW_NOISE_SUPPRESSION);
        });
        BottomSheet sheet = builder.create();
        sheet.setOriGramDragHandle(true);
        sheet.setOriGramModalHostRequested(true);
        showDialog(sheet);
    }

    private static String noiseSuppressionLabel(
            AudioRecordingSession.NoiseSuppression noiseSuppression
    ) {
        return LocaleController.getString(noiseSuppression
                == AudioRecordingSession.NoiseSuppression.RNNOISE
                ? R.string.AudioRecorderNoiseSuppressionRNNoise
                : R.string.AudioRecorderNoiseSuppressionOff);
    }

    private class ListAdapter extends RecyclerListView.SelectionAdapter {
        private final Context context;

        private ListAdapter(Context context) {
            this.context = context;
        }

        @Override
        public int getItemCount() {
            return ROW_COUNT;
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            return holder.getAdapterPosition() == ROW_NOISE_SUPPRESSION || holder.getAdapterPosition() == ROW_VOICE_EFFECTS;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view;
            if (viewType == TYPE_HEADER) {
                view = new HeaderCell(context);
            } else if (viewType == TYPE_VALUE) {
                view = new TextSettingsCell(context);
            } else {
                view = new TextInfoPrivacyCell(context);
            }
            view.setLayoutParams(new RecyclerView.LayoutParams(
                    RecyclerView.LayoutParams.MATCH_PARENT,
                    RecyclerView.LayoutParams.WRAP_CONTENT
            ));
            return new RecyclerListView.Holder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            if (holder.getItemViewType() == TYPE_HEADER) {
                ((HeaderCell) holder.itemView).setText(LocaleController.getString(R.string.AudioRecorderSettings));
            } else if (holder.getItemViewType() == TYPE_VALUE) {
                TextSettingsCell cell = (TextSettingsCell) holder.itemView;
                if (position == ROW_VOICE_EFFECTS) {
                    cell.setText(OriGramSettingsStrings.ogText("voice_effect_manage"), false);
                    return;
                }
                cell.setTextAndValue(
                        LocaleController.getString(R.string.AudioRecorderNoiseSuppression),
                        noiseSuppressionLabel(
                                SharedSettings.audioRecorderNoiseSuppression.get()
                        ),
                        true
                );
            } else {
                ((TextInfoPrivacyCell) holder.itemView).setText(
                        LocaleController.getString(R.string.AudioRecorderGeneralInfo)
                );
            }
        }

        @Override
        public int getItemViewType(int position) {
            if (position == ROW_GENERAL_HEADER) {
                return TYPE_HEADER;
            }
            if (position == ROW_NOISE_SUPPRESSION || position == ROW_VOICE_EFFECTS) {
                return TYPE_VALUE;
            }
            return TYPE_INFO;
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
