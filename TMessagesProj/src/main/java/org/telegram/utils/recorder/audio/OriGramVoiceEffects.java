package org.telegram.utils.recorder.audio;

import androidx.media3.common.C;
import androidx.media3.common.audio.AudioProcessor;
import androidx.media3.common.audio.SonicAudioProcessor;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Offline, streaming PCM processing. The original voice draft is never modified. */
public final class OriGramVoiceEffects {
    public static final int ORIGINAL = 0, LOW = 1, HIGH = 2, ROBOT = 3, DEMON = 4, ECHO = 5;
    public static final int NORMAL_SPEED = 2;
    private static final float[] SPEEDS = { .5f, .75f, 1f, 1.25f, 1.5f, 1.75f, 2f };
    public static final int SPEED_COUNT = SPEEDS.length;
    private static final int RATE = 48000, BLOCK = 4096;
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(
            r -> new Thread(r, "OriGramVoiceEffects"));

    private OriGramVoiceEffects() {}

    public static float speed(int index) {
        return SPEEDS[Math.max(0, Math.min(index, SPEEDS.length - 1))];
    }

    public static String speedLabel(int index) {
        float value = speed(index);
        return (value == (int) value ? Integer.toString((int) value) : Float.toString(value)) + "×";
    }

    public static boolean changed(int effect, int speedIndex) {
        return effect != ORIGINAL || speedIndex != NORMAL_SPEED;
    }

    public static final class Result {
        public final File file;
        public final long durationMs;
        public final byte[] waveform;
        private Result(File file, long durationMs, byte[] waveform) {
            this.file = file;
            this.durationMs = durationMs;
            this.waveform = waveform;
        }
        public void discard() { file.delete(); }
    }

    public interface Callback {
        void onResult(Result result);
    }

    public static void renderAsync(String source, long startMs, long endMs, int effect,
                                   int speedIndex, Callback callback) {
        // Freeze the profile for this job; edits cannot change processing halfway through.
        final OriGramVoicePresets.Preset preset = OriGramVoicePresets.get(effect);
        EXECUTOR.execute(() -> {
            Result result = null;
            try {
                result = render(source, startMs, endMs, preset, speedIndex);
            } catch (Throwable error) {
                FileLog.e(error);
            }
            final Result ready = result;
            AndroidUtilities.runOnUIThread(() -> callback.onResult(ready));
        });
    }

    private static Result render(String source, long startMs, long endMs, OriGramVoicePresets.Preset preset,
                                 int speedIndex) throws Exception {
        File original = new File(source);
        if (!original.isFile() || original.getParentFile() == null) throw new IOException("Missing voice draft");
        long decoder = AudioRecorderNative.nOpenVoiceEffectSource(source, startMs, endMs);
        if (decoder == 0) throw new IOException("Cannot decode voice draft");
        File output = null;
        AudioRecorderNative encoder = null;
        SonicAudioProcessor sonic = null;
        boolean success = false;
        try {
            output = File.createTempFile("voice_effect_", ".ogg", original.getParentFile());
            encoder = AudioRecorderNative.create(output, RATE, null, 0, -1);
            if (encoder == null) throw new IOException("Cannot create Opus encoder");
            float pitch = preset.pitch / 100f;
            sonic = new SonicAudioProcessor();
            sonic.setSpeed(speed(speedIndex));
            sonic.setPitch(pitch);
            sonic.configure(new AudioProcessor.AudioFormat(RATE, 1, C.ENCODING_PCM_16BIT));
            sonic.flush();
            boolean active = sonic.isActive();
            PcmWriter writer = new PcmWriter(encoder, preset);
            ByteBuffer input = ByteBuffer.allocateDirect(BLOCK * 2).order(ByteOrder.nativeOrder());
            while (true) {
                input.clear();
                int n = AudioRecorderNative.nReadVoiceEffectSource(decoder, input, BLOCK);
                if (n < 0) throw new IOException("Voice decode failed");
                if (n == 0) break;
                input.position(0);
                input.limit(n * 2);
                if (active) {
                    sonic.queueInput(input);
                    if (input.hasRemaining()) throw new IOException("Incomplete PCM processing");
                    writer.write(sonic.getOutput());
                } else {
                    writer.write(input);
                }
            }
            if (active) {
                sonic.queueEndOfStream();
                while (!sonic.isEnded()) {
                    ByteBuffer tail = sonic.getOutput();
                    if (!tail.hasRemaining() && !sonic.isEnded()) throw new IOException("Voice processing stalled");
                    writer.write(tail);
                }
            }
            if (writer.samples == 0 || !encoder.finish()) throw new IOException("Empty or incomplete voice output");
            encoder = null;
            long duration = Math.round(writer.samples * 1000.0 / RATE);
            // The waveform is extracted from the newly encoded file, never from the original.
            byte[] waveform = AudioRecorderNative.getWaveform(output.getAbsolutePath());
            Result result = new Result(output, duration, waveform);
            success = true;
            return result;
        } finally {
            if (sonic != null) sonic.reset();
            if (encoder != null) encoder.recycle();
            AudioRecorderNative.nCloseVoiceEffectSource(decoder);
            if (!success && output != null) output.delete();
        }
    }

    private static final class PcmWriter {
        private final AudioRecorderNative encoder;
        private final OriGramVoicePresets.Preset preset;
        private final ByteBuffer buffer = ByteBuffer.allocateDirect(BLOCK * 2).order(ByteOrder.nativeOrder());
        private final short[] delay;
        private int delayPosition;
        private long samples;

        PcmWriter(AudioRecorderNative encoder, OriGramVoicePresets.Preset preset) {
            this.encoder = encoder;
            this.preset = preset;
            delay = preset.echo > 0 ? new short[RATE * preset.delay / 1000] : null;
        }

        void write(ByteBuffer data) throws IOException {
            data.order(ByteOrder.nativeOrder());
            if ((data.remaining() & 1) != 0) throw new IOException("Invalid PCM sample alignment");
            while (data.hasRemaining()) {
                buffer.clear();
                int count = Math.min(BLOCK, data.remaining() / 2);
                for (int i = 0; i < count; i++) {
                    short input = data.getShort();
                    double value = input;
                    if (preset.modulation > 0) {
                        double depth = preset.modulation / 100.0;
                        value *= 1.0 - depth + depth * Math.sin(2 * Math.PI * preset.frequency * (samples % RATE) / RATE);
                    }
                    if (delay != null) {
                        double wet = preset.echo / 100.0;
                        double dry = value;
                        value = (1.0 - wet) * dry + wet * delay[delayPosition];
                        delay[delayPosition] = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round(dry)));
                        delayPosition = (delayPosition + 1) % delay.length;
                    }
                    buffer.putShort((short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round(value))));
                    samples++;
                }
                buffer.flip();
                if (encoder.writeFrame(buffer, buffer.remaining()) != 1) throw new IOException("Voice encoding failed");
            }
        }
    }
}
