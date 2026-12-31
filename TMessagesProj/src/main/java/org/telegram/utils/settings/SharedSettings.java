package org.telegram.utils.settings;

import org.telegram.ui.ActionBar.SimpleActionBarDoneButton;
import org.telegram.utils.recorder.round.RoundVideoSession;
import org.telegram.utils.recorder.round.RoundVideoBitratePolicy;
import org.telegram.utils.recorder.audio.AudioRecordingSession;

public final class SharedSettings {

    public static final EnumSetting<AudioRecordingSession.NoiseSuppression> audioRecorderNoiseSuppression =
        EnumSetting.of("audio_recorder_noise_suppression", AudioRecordingSession.NoiseSuppression.DISABLED);

    public static final EnumSetting<RoundVideoSession.OutputResolution> roundVideoOutputResolution =
        EnumSetting.of("round_video_output_resolution", RoundVideoSession.OutputResolution.P480);

    public static final EnumSetting<RoundVideoSession.CameraResolution> roundVideoCameraResolution =
        EnumSetting.of("round_video_camera_resolution", RoundVideoSession.CameraResolution.HIGH);

    public static final EnumSetting<RoundVideoSession.FrameRate> roundVideoFrameRate =
        EnumSetting.of("round_video_frame_rate", RoundVideoSession.FrameRate.FPS_60);

    public static final IntSetting roundVideoVideoBitrate =
        IntSetting.of("round_video_video_bitrate", RoundVideoBitratePolicy.ADAPTIVE);

    public static final EnumSetting<RoundVideoSession.CameraFacing> roundVideoLastCamera =
        EnumSetting.of("round_video_last_camera", RoundVideoSession.CameraFacing.FRONT);

    public enum RoundVideoDoubleTap {
        NONE, SWITCH_CAMERA, RESET_ZOOM, ZOOM_IN, ZOOM_OUT, FLASH, PAUSE
    }

    public static final BooleanSetting roundVideoKeepZoom =
        BooleanSetting.of("round_video_keep_zoom", true);

    public static final EnumSetting<RoundVideoDoubleTap> roundVideoDoubleTap =
        EnumSetting.of("round_video_double_tap", RoundVideoDoubleTap.SWITCH_CAMERA);

    // Keep the previous enum name and storage key so double-tap selections migrate unchanged.
    public static final EnumSetting<RoundVideoDoubleTap> roundVideoSingleTap = EnumSetting.of("round_video_single_tap", RoundVideoDoubleTap.NONE);
    public static final EnumSetting<RoundVideoDoubleTap> roundVideoSwipeUp = EnumSetting.of("round_video_swipe_up", RoundVideoDoubleTap.NONE);
    public static final EnumSetting<RoundVideoDoubleTap> roundVideoSwipeDown = EnumSetting.of("round_video_swipe_down", RoundVideoDoubleTap.NONE);
    public static final EnumSetting<RoundVideoDoubleTap> roundVideoSwipeLeft = EnumSetting.of("round_video_swipe_left", RoundVideoDoubleTap.NONE);
    public static final EnumSetting<RoundVideoDoubleTap> roundVideoSwipeRight = EnumSetting.of("round_video_swipe_right", RoundVideoDoubleTap.NONE);

    public enum RoundVideoInitialCamera { LAST, FRONT, BACK }
    public enum RoundVideoControlPosition { LEFT, CENTER, RIGHT }
    public static final EnumSetting<RoundVideoInitialCamera> roundVideoInitialCamera = EnumSetting.of("round_video_initial_camera", RoundVideoInitialCamera.LAST);
    public static final EnumSetting<RoundVideoControlPosition> roundVideoControlPosition = EnumSetting.of("round_video_control_position", RoundVideoControlPosition.LEFT);
    public static final BooleanSetting roundVideoShowSwitch = BooleanSetting.of("round_video_show_switch", true);
    public static final BooleanSetting roundVideoShowFlash = BooleanSetting.of("round_video_show_flash", true);
    public static final BooleanSetting roundVideoShowReset = BooleanSetting.of("round_video_show_reset", true);
    public static final BooleanSetting roundVideoReverseButtons = BooleanSetting.of("round_video_reverse_buttons", false);
    public static final BooleanSetting roundVideoRememberZoom = BooleanSetting.of("round_video_remember_zoom", false);
    public static final IntSetting roundVideoSavedZoom = IntSetting.of("round_video_saved_zoom", 0);
    public static final EnumSetting<RoundVideoSession.CameraFacing> roundVideoSavedZoomFacing = EnumSetting.of("round_video_saved_zoom_facing", RoundVideoSession.CameraFacing.FRONT);
    public static final IntSetting roundVideoZoomSensitivity = IntSetting.of("round_video_zoom_sensitivity", 100);
    public static final IntSetting roundVideoBackgroundDim = IntSetting.of("round_video_background_dim", 100);
    public static final BooleanSetting roundVideoHaptics = BooleanSetting.of("round_video_haptics", false);

    public static boolean roundVideoHasGesture(RoundVideoDoubleTap action) {
        return roundVideoSingleTap.get() == action || roundVideoDoubleTap.get() == action
            || roundVideoSwipeUp.get() == action || roundVideoSwipeDown.get() == action
            || roundVideoSwipeLeft.get() == action || roundVideoSwipeRight.get() == action;
    }
    /** A camera control must remain reachable if no gesture performs its action. */
    public static boolean roundVideoControlVisible(BooleanSetting setting, RoundVideoDoubleTap action) {
        return setting.get() || !roundVideoHasGesture(action);
    }

    /** Reset only editable camera preferences, not runtime camera/zoom history. */
    public static void resetRoundVideoSettings() {
        roundVideoOutputResolution.reset();
        roundVideoCameraResolution.reset();
        roundVideoFrameRate.reset();
        roundVideoVideoBitrate.reset();
        roundVideoKeepZoom.reset();
        roundVideoDoubleTap.reset();
        roundVideoSingleTap.reset();
        roundVideoSwipeUp.reset();
        roundVideoSwipeDown.reset();
        roundVideoSwipeLeft.reset();
        roundVideoSwipeRight.reset();
        roundVideoInitialCamera.reset();
        roundVideoControlPosition.reset();
        roundVideoShowSwitch.reset();
        roundVideoShowFlash.reset();
        roundVideoShowReset.reset();
        roundVideoReverseButtons.reset();
        roundVideoRememberZoom.reset();
        roundVideoZoomSensitivity.reset();
        roundVideoBackgroundDim.reset();
        roundVideoHaptics.reset();
    }

    private SharedSettings() {
    }
}
