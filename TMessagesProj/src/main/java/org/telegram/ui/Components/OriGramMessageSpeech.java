package org.telegram.ui.Components;

import android.media.AudioAttributes;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import android.widget.Toast;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;

import java.util.Locale;
import java.util.Set;

/** Chat-scoped speech playback. All calls and engine ownership stay on the main thread. */
public final class OriGramMessageSpeech {
    private TextToSpeech engine;
    private String current;
    private int generation;
    private boolean ready;

    public boolean isActive(String text) {
        return text.equals(current) && engine != null && (!ready || engine.isSpeaking());
    }

    public void toggle(String text) {
        if (isActive(text)) {
            release();
            return;
        }
        release();
        current = text;
        final int request = generation;
        try {
            engine = new TextToSpeech(ApplicationLoader.applicationContext, status ->
                    AndroidUtilities.runOnUIThread(() -> onInit(request, status)));
        } catch (Exception e) {
            FileLog.e(e);
            fail(request);
        }
    }

    private void onInit(int request, int status) {
        if (request != generation || engine == null) return;
        if (status != TextToSpeech.SUCCESS) {
            fail(request);
            return;
        }
        try {
            Locale locale = Locale.getDefault();
            Voice selected = null;
            Set<Voice> voices = engine.getVoices();
            if (voices != null) {
                for (Voice voice : voices) {
                    if (voice.isNetworkConnectionRequired() || voice.getLocale() == null
                            || !locale.getLanguage().equals(voice.getLocale().getLanguage())
                            || voice.getFeatures() != null && voice.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)) continue;
                    if (selected == null || score(voice, locale) > score(selected, locale)) selected = voice;
                }
            }
            if (selected == null || engine.setVoice(selected) != TextToSpeech.SUCCESS) {
                fail(request);
                return;
            }
            engine.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
            ready = true;
            String text = current;
            int max = TextToSpeech.getMaxSpeechInputLength();
            for (int start = 0, index = 0; start < text.length(); index++) {
                int end = Math.min(start + max, text.length());
                if (end < text.length()) {
                    int space = text.lastIndexOf(' ', end - 1);
                    if (space > start + max / 2) end = space + 1;
                    if (Character.isHighSurrogate(text.charAt(end - 1))) end--;
                }
                if (engine.speak(text.substring(start, end), index == 0 ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD,
                        null, "origram:" + request + ":" + index) == TextToSpeech.ERROR) {
                    fail(request);
                    return;
                }
                start = end;
            }
        } catch (Exception e) {
            FileLog.e(e);
            fail(request);
        }
    }

    private static int score(Voice voice, Locale locale) {
        return (locale.equals(voice.getLocale()) ? 10000 : 0) + voice.getQuality();
    }

    private void fail(int request) {
        if (request != generation) return;
        release();
        Toast.makeText(ApplicationLoader.applicationContext,
                LocaleController.getString(R.string.OriGramSpeechUnavailable), Toast.LENGTH_LONG).show();
    }

    public void release() {
        generation++;
        ready = false;
        current = null;
        if (engine != null) {
            TextToSpeech previous = engine;
            engine = null;
            try {
                previous.stop();
                previous.shutdown();
            } catch (Exception e) {
                FileLog.e(e);
            }
        }
    }
}
