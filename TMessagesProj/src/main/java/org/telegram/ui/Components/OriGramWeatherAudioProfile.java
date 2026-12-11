package org.telegram.ui.Components;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetFileDescriptor;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.os.SystemClock;
import org.telegram.messenger.ApplicationLoader;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Decode only the app's weather assets off the UI thread, once per asset.
 * Store a robust RMS-based gain correction and the audible onset of one-shot effects.
 * No processing of user media or global audio output. */
final class OriGramWeatherAudioProfile {
    private static final String DIR = "origram/";
    private static final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "OriGramWeatherCalibration");
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });
    private static final ConcurrentHashMap<String, Profile> profiles = new ConcurrentHashMap<>();
    private static final java.util.Set<String> pending = ConcurrentHashMap.newKeySet();
    private static final Profile FALLBACK = new Profile(1f, 0L, null);
    private static final class Profile {
        final float gain; final long onset; final float[] motion;
        Profile(float gain, long onset, float[] motion) { this.gain = gain; this.onset = onset; this.motion=motion; }
    }
    private OriGramWeatherAudioProfile() {}
    static boolean ready(String file) { return profiles.containsKey(file); }
    static float gain(String file) { Profile p = profiles.get(file); return p == null ? 1f : p.gain; }
    static long onset(String file) { Profile p = profiles.get(file); return p == null ? 0L : p.onset; }
    static float motionGain(String file,int positionMs) {
        Profile p=profiles.get(file);
        if(p==null||p.motion==null||p.motion.length==0)return 1f;
        float at=Math.max(0,positionMs)/200f;
        int i=((int)at)%p.motion.length, j=(i+1)%p.motion.length;
        return p.motion[i]+(p.motion[j]-p.motion[i])*(at-(int)at);
    }
    private static String encodeMotion(float[] values) {
        if(values==null)return "";
        StringBuilder b=new StringBuilder();
        for(float x:values){if(b.length()>0)b.append(',');b.append(Math.round(x*1000f));}
        return b.toString();
    }
    private static float[] decodeMotion(String data) {
        if(data==null||data.isEmpty())return null;
        try {
            String[] parts=data.split(",");
            float[] result=new float[parts.length];
            for(int i=0;i<parts.length;i++)result[i]=Integer.parseInt(parts[i])/1000f;
            return result;
        }catch(RuntimeException ignored){return null;}
    }
    static void request(String file) {
        if (profiles.containsKey(file) || !pending.add(file)) return;
        worker.execute(() -> {
            Profile profile = FALLBACK;
            try (AssetFileDescriptor fd = ApplicationLoader.applicationContext.getAssets().openFd(DIR + file + ".ogg")) {
                SharedPreferences cache = ApplicationLoader.applicationContext.getSharedPreferences("origram_weather_calibration_v3", Context.MODE_PRIVATE);
                String key = file + "_" + fd.getLength();
                if (cache.contains(key + "_gain")) {
                    profile = new Profile(cache.getFloat(key + "_gain", 1f), cache.getLong(key + "_onset", 0L), decodeMotion(cache.getString(key+"_motion","")));
                } else {
                    Profile measured = analyze(fd, file);
                    if (measured != null) {
                        profile = measured;
                        cache.edit().putFloat(key + "_gain", profile.gain).putLong(key + "_onset", profile.onset).putString(key+"_motion",encodeMotion(profile.motion)).apply();
                    }
                }
            } catch (Exception ignored) {
                // Optional asset or codec missing: preserve original playback.
            } finally {
                profiles.put(file, profile);
                pending.remove(file);
            }
        });
    }
    private static Profile analyze(AssetFileDescriptor fd, String file) throws Exception {
        MediaExtractor extractor = new MediaExtractor();
        MediaCodec decoder = null;
        boolean started = false;
        try {
            extractor.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
            MediaFormat format = null;
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat candidate = extractor.getTrackFormat(i);
                String mime = candidate.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) { extractor.selectTrack(i); format = candidate; break; }
            }
            if (format == null) return null;
            int rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE);
            int channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            if (rate <= 0 || channels <= 0) return null;
            decoder = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));
            decoder.configure(format, null, null, 0);
            decoder.start(); started = true;
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            int window = Math.max(1, rate * channels / 50);
            int encoding = android.media.AudioFormat.ENCODING_PCM_16BIT;
            float[] rms = new float[6000]; // at most 120 seconds, 20 ms windows
            int count = 0, samples = 0;
            double sum = 0;
            float peak = 0f;
            boolean inputEnded = false, outputEnded = false;
            long deadline = SystemClock.elapsedRealtime() + 15000L;
            while (!outputEnded && count < rms.length && SystemClock.elapsedRealtime() < deadline) {
                if (!inputEnded) {
                    int in = decoder.dequeueInputBuffer(5000);
                    if (in >= 0) {
                        ByteBuffer buffer = decoder.getInputBuffer(in);
                        if (buffer == null) return null;
                        buffer.clear();
                        int size = extractor.readSampleData(buffer, 0);
                        if (size < 0) {
                            decoder.queueInputBuffer(in, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inputEnded = true;
                        } else {
                            decoder.queueInputBuffer(in, 0, size, Math.max(0L, extractor.getSampleTime()), 0);
                            extractor.advance();
                        }
                    }
                }
                int out = decoder.dequeueOutputBuffer(info, 5000);
                if (out == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat decoded = decoder.getOutputFormat();
                    rate = decoded.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                    channels = decoded.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                    window = Math.max(1, rate * channels / 50);
                    if (decoded.containsKey(MediaFormat.KEY_PCM_ENCODING)) encoding = decoded.getInteger(MediaFormat.KEY_PCM_ENCODING);
                    if (encoding != android.media.AudioFormat.ENCODING_PCM_16BIT && encoding != android.media.AudioFormat.ENCODING_PCM_FLOAT) return null;
                } else if (out >= 0) {
                    ByteBuffer pcm = decoder.getOutputBuffer(out);
                    if (pcm != null && info.size > 0) {
                        pcm.order(ByteOrder.nativeOrder());
                        pcm.limit(info.offset + info.size); pcm.position(info.offset);
                        int bytes = encoding == android.media.AudioFormat.ENCODING_PCM_FLOAT ? 4 : 2;
                        while (pcm.remaining() >= bytes && count < rms.length) {
                            float value = bytes == 4 ? pcm.getFloat() : pcm.getShort() / 32768f;
                            if (!Float.isFinite(value)) value = 0;
                            peak = Math.max(peak, Math.abs(value));
                            sum += value * value;
                            if (++samples >= window) {
                                rms[count++] = (float) Math.sqrt(sum / samples);
                                sum = 0; samples = 0;
                            }
                        }
                    }
                    outputEnded = (info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
                    decoder.releaseOutputBuffer(out, false);
                }
            }
            if (samples > 0 && count < rms.length) rms[count++] = (float) Math.sqrt(sum / samples);
            if (count == 0 || peak < .0001f) return FALLBACK;
            float max = 0;
            for (int i = 0; i < count; i++) max = Math.max(max, rms[i]);
            boolean thunder = file.startsWith("near_") || file.startsWith("distant_");
            long onset = 0;
            boolean loop = file.startsWith("rain_loop_") || file.startsWith("water_motion_")
                    || file.startsWith("leaf_motion_") || file.startsWith("fog_motion_") || file.startsWith("frost_motion_");
            if (!loop) {
                // Preserve the natural attack. Short taps/cracks may be just
                // one window long; do not require a sustained thunder-like rise.
                float threshold = thunder ? Math.max(.002f, max * .065f)
                        : Math.max(.0012f, max * .025f);
                for (int i = 0; i < count; i++) {
                    if (rms[i] >= threshold && (!thunder || i + 1 < count && rms[i + 1] >= threshold)) {
                        onset = Math.max(0L, i * 20L - (thunder ? 20L : 25L));
                        break;
                    }
                }
            }
            float[] audible = new float[count];
            int n = 0;
            for (int i = 0; i < count; i++) if (rms[i] >= Math.max(.001f, max * .04f)) audible[n++] = rms[i];
            if (n == 0) return FALLBACK;
            java.util.Arrays.sort(audible, 0, n);
            float reference = audible[Math.min(n-1,(int)(n*(loop?.65f:.78f)))];
            // Calibrate variations to the same category, not all sounds to
            // the same loudness. Existing force/distance and underwater gain remain.
            float target = thunder ? .24f : file.startsWith("fog_motion_") ? .12f
                    : file.startsWith("frost_motion_") ? .15f : file.startsWith("rain_") ? .12f
                    : file.startsWith("water_motion_") ? .17f : file.startsWith("leaf_motion_") ? .14f
                    : file.startsWith("water_splash_") ? .20f : file.startsWith("water_tap_") ? .20f
                    : file.startsWith("duck_squeak_") ? .17f : .19f;
            // MediaPlayer volume cannot amplify beyond 1.0; the mixer has
            // headroom before its final clamp, so do not cap correction at 1 here.
            float gain=Math.max(.08f,Math.min(6f,target/Math.max(.001f,reference)));
            float[] motion=null;
            if(file.startsWith("water_motion_")) {
                int blocks=(count+9)/10;
                motion=new float[blocks];
                for(int i=0;i<blocks;i++){
                    double energy=0;int samplesInBlock=0;
                    for(int j=-5;j<15;j++){
                        float r=rms[Math.floorMod(i*10+j,count)];
                        energy+=r*r;samplesInBlock++;
                    }
                    float local=(float)Math.sqrt(energy/samplesInBlock);
                    motion[i]=Math.max(.50f,Math.min(1.65f,(float)Math.pow(reference/Math.max(reference*.22f,local),.65)));
                }
            }
            return new Profile(gain,onset,motion);
        } finally {
            if (decoder != null) {
                if (started) try { decoder.stop(); } catch (RuntimeException ignored) {}
                try { decoder.release(); } catch (RuntimeException ignored) {}
            }
            extractor.release();
        }
    }
}
