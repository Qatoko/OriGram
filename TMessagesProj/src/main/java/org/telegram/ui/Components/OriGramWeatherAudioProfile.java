package org.telegram.ui.Components;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetFileDescriptor;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.os.SystemClock;
import android.util.Base64;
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
    private static final Profile FALLBACK = new Profile(1f, 0L, null, 0, null);
    private static final ConcurrentHashMap<String, java.io.File[]> shortFiles=new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, java.io.File> loopFiles=new ConcurrentHashMap<>();
    // Bound the temporary PCM buffer to 16 MB; larger assets use the original.
    private static final int MAX_LOOP_SAMPLES=8000000;
    private static final class Profile {
        final float gain; final long onset; final float[] motion; final int duration;
        final byte[] peaks;
        Profile(float gain, long onset, float[] motion, int duration, byte[] peaks) {
            this.gain = gain;
            this.onset = onset;
            this.motion = motion;
            this.duration = duration;
            this.peaks = peaks;
        }
    }
    private OriGramWeatherAudioProfile() {}
    static boolean ready(String file) { return profiles.containsKey(file); }
    static float gain(String file) {
        // These effects are mastered together. Normalizing a long quiet decay
        // raises the whole event to the volume ceiling, erasing size and force.
        if (file.startsWith("near_")) return 1.14f;
        if (file.startsWith("distant_")) return 1f;
        if (file.startsWith("firework_bloom_")) return 1.55f;
        if (file.startsWith("firework_rise_") || file.startsWith("water_tap_")) return 1f;
        if (file.startsWith("ice_crack_")) return 1.12f;
        Profile p = profiles.get(file);
        return p == null ? 1f : p.gain;
    }

    private static final int PEAK_WINDOW_MS = 100;

    // Include the adjacent windows for decoder latency and look-ahead. For
    // loops use one steady estimate so a repeating bed cannot pump the mix.
    static float peakAt(String file, long elapsedMs) {
        Profile p = profiles.get(file);
        if (p == null || p.peaks == null || p.peaks.length == 0) return 1f;
        if (p.peaks.length == 1) return (p.peaks[0] & 255) / 255f;
        int index = (int) (Math.max(0L, elapsedMs) / PEAK_WINDOW_MS);
        int peak = 0;
        for (int i = Math.max(0, index - 1); i <= index + 1 && i < p.peaks.length; i++) {
            peak = Math.max(peak, p.peaks[i] & 255);
        }
        return peak / 255f;
    }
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
    static boolean isShort(String file) {
        return file.startsWith("water_tap_")||file.startsWith("water_splash_")||file.startsWith("ice_crack_")
                ||file.startsWith("leaf_touch_")||file.startsWith("snow_fall_")||file.startsWith("duck_squeak_")
                ||file.startsWith("firework_");
    }
    private static boolean isLoop(String file) {
        return file.startsWith("rain_loop_")||file.startsWith("water_motion_")
                ||file.startsWith("leaf_motion_")||file.startsWith("fog_motion_")||file.startsWith("frost_motion_");
    }
    static java.io.File loopFile(String file) { return loopFiles.get(file); }
    // A previous session may already have generated the cache; avoid opening
    // the original first just because the asynchronous calibration is queued.
    static java.io.File loopFile(String file,long assetLength) {
        java.io.File known=loopFiles.get(file);
        if(known!=null)return known;
        java.io.File dir=new java.io.File(ApplicationLoader.applicationContext.getCacheDir(),"weather_loop_pcm_v1");
        java.io.File candidate=new java.io.File(dir,file+"_"+assetLength+".wav");
        if(candidate.isFile()&&candidate.length()>44){
            loopFiles.put(file,candidate);
            return candidate;
        }
        return null;
    }
    static java.io.File shortFile(String file,boolean wet) {
        java.io.File[] files=shortFiles.get(file);
        return files==null?null:files[wet?1:0];
    }
    static int shortDuration(String file) {
        Profile p=profiles.get(file);return p==null?0:p.duration;
    }
    // A cached PCM copy removes the leading silence and provides a genuinely
    // low-pass filtered underwater variant without needing a global EQ.
    private static void writeWav(java.io.File out,short[] pcm,int from,int end,int rate,boolean wet) throws Exception {
        int count=end-from;
        ByteBuffer b=ByteBuffer.allocate(44+count*2).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(0x46464952).putInt(36+count*2).putInt(0x45564157);
        b.putInt(0x20746d66).putInt(16).putShort((short)1).putShort((short)1);
        b.putInt(rate).putInt(rate*2).putShort((short)2).putShort((short)16);
        b.putInt(0x61746164).putInt(count*2);
        float lo=0f,lo2=0f;
        float coeff=1f-(float)Math.exp(-2*Math.PI*1150f/rate);
        int attack=Math.max(1,rate/500),tail=Math.max(1,Math.min(rate/15,count/5));
        for(int i=0;i<count;i++){
            float x=pcm[from+i];
            if(wet){lo+=coeff*(x-lo);lo2+=coeff*(lo-lo2);x=.15f*x+.85f*lo2;}
            float f=Math.min(1f,i/(float)attack)*Math.min(1f,(count-1-i)/(float)tail);
            b.putShort((short)Math.round(x*f));
        }
        java.io.File tmp=new java.io.File(out.getPath()+".tmp");
        try(java.io.FileOutputStream stream=new java.io.FileOutputStream(tmp)){stream.write(b.array());}
        if(!tmp.renameTo(out)){tmp.delete();throw new java.io.IOException("weather WAV cache");}
    }
    // Crossfade the tail into the head, preserving original channel count.
    // The output starts at the overlap, then runs to the original tail start.
    // Both joins are contiguous PCM, without a zero-volume gap per cycle.
    private static void writeLoopWav(java.io.File out,short[] pcm,int samples,int rate,int channels) throws Exception {
        int frames=samples/channels;
        int overlap=Math.min(rate/8,frames/8);
        if(overlap<2||frames<rate/4)throw new java.io.IOException("weather loop too short");
        int outputFrames=frames-overlap;
        float[] tailWeight=new float[overlap],headWeight=new float[overlap];
        double tailEnergy=0,headEnergy=0,product=0;
        for(int i=0;i<overlap;i++){
            for(int ch=0;ch<channels;ch++){
                float h=pcm[i*channels+ch],t=pcm[(outputFrames+i)*channels+ch];
                tailEnergy+=t*t;headEnergy+=h*h;product+=t*h;
            }
        }
        // Equal-power for uncorrelated recordings, linear-like for coherent
        // ones. Never boost negatively correlated recordings toward a null.
        double correlation=Math.max(0,Math.min(1,product/Math.max(1,Math.sqrt(tailEnergy*headEnergy))));
        float peak=32767f;
        for(int i=0;i<overlap;i++){
            double angle=i*Math.PI*.5/(overlap-1);
            double t=Math.cos(angle),h=Math.sin(angle);
            double norm=Math.sqrt(1+2*t*h*correlation);
            tailWeight[i]=(float)(t/norm);headWeight[i]=(float)(h/norm);
            for(int ch=0;ch<channels;ch++)
                peak=Math.max(peak,Math.abs(pcm[(outputFrames+i)*channels+ch]*tailWeight[i]+pcm[i*channels+ch]*headWeight[i]));
        }
        // If overlap would clip, attenuate the entire cached loop uniformly.
        float scale=32767f/peak;
        int bytes=outputFrames*channels*2;
        ByteBuffer b=ByteBuffer.allocate(32768).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(0x46464952).putInt(36+bytes).putInt(0x45564157);
        b.putInt(0x20746d66).putInt(16).putShort((short)1).putShort((short)channels);
        b.putInt(rate).putInt(rate*channels*2).putShort((short)(channels*2)).putShort((short)16);
        b.putInt(0x61746164).putInt(bytes);
        java.io.File tmp=new java.io.File(out.getPath()+".tmp");
        try {
            try(java.io.BufferedOutputStream stream=new java.io.BufferedOutputStream(new java.io.FileOutputStream(tmp))){
                for(int i=0;i<outputFrames;i++){
                    for(int ch=0;ch<channels;ch++){
                        float v=pcm[i*channels+ch];
                        if(i<overlap)v=v*headWeight[i]+pcm[(outputFrames+i)*channels+ch]*tailWeight[i];
                        if(b.remaining()<2){stream.write(b.array(),0,b.position());b.clear();}
                        b.putShort((short)Math.round(Math.max(-32768f,Math.min(32767f,v*scale))));
                    }
                }
                stream.write(b.array(),0,b.position());
            }
            if(!tmp.renameTo(out))throw new java.io.IOException("weather loop cache");
        }finally{if(tmp.exists())tmp.delete();}
    }
    static void request(String file) {
        if (profiles.containsKey(file) || !pending.add(file)) return;
        worker.execute(() -> {
            Profile profile = FALLBACK;
            try (AssetFileDescriptor fd = ApplicationLoader.applicationContext.getAssets().openFd(DIR + file + ".ogg")) {
                SharedPreferences cache = ApplicationLoader.applicationContext.getSharedPreferences("origram_weather_calibration_v4", Context.MODE_PRIVATE);
                String key = file + "_" + fd.getLength();
                java.io.File dry=null,wet=null;
                if(isShort(file)){
                    java.io.File dir=new java.io.File(ApplicationLoader.applicationContext.getCacheDir(),"weather_pcm_v1");
                    if(dir.isDirectory()||dir.mkdirs()){
                        dry=new java.io.File(dir,key+".wav");wet=new java.io.File(dir,key+"_wet.wav");
                    }
                }
                java.io.File loopOut=null;
                if(isLoop(file)){
                    java.io.File dir=new java.io.File(ApplicationLoader.applicationContext.getCacheDir(),"weather_loop_pcm_v1");
                    if(dir.isDirectory()||dir.mkdirs())loopOut=new java.io.File(dir,key+".wav");
                }
                int duration=cache.getInt(key+"_pcm_duration",-1);
                boolean cached=cache.contains(key+"_gain")&&(!isShort(file)
                        || duration==0 || (duration>0&&dry!=null&&dry.isFile()&&wet.isFile()))
                        &&(!isLoop(file)||(loopOut!=null&&loopOut.isFile()));
                if (cached) {
                    profile = new Profile(cache.getFloat(key + "_gain", 1f), cache.getLong(key + "_onset", 0L),
                            decodeMotion(cache.getString(key+"_motion","")), Math.max(0, duration),
                            Base64.decode(cache.getString(key+"_peaks", ""), Base64.NO_WRAP));
                } else {
                    Profile measured = analyze(fd, file,dry,wet,loopOut);
                    if (measured != null) {
                        profile = measured;
                        cache.edit().putFloat(key + "_gain", profile.gain)
                                .putLong(key + "_onset", profile.onset)
                                .putString(key+"_motion", encodeMotion(profile.motion))
                                .putInt(key+"_pcm_duration", profile.duration)
                                .putString(key+"_peaks", profile.peaks == null ? "" : Base64.encodeToString(profile.peaks, Base64.NO_WRAP))
                                .apply();
                    }
                }
                if(profile.duration>0&&dry!=null&&dry.isFile()&&wet.isFile())shortFiles.put(file,new java.io.File[]{dry,wet});
                if(loopOut!=null&&loopOut.isFile())loopFiles.put(file,loopOut);
            } catch (Exception ignored) {
                // Optional asset or codec missing: preserve original playback.
            } finally {
                profiles.put(file, profile);
                pending.remove(file);
            }
        });
    }
    private static Profile analyze(AssetFileDescriptor fd, String file,java.io.File dry,java.io.File wet,java.io.File loopOut) throws Exception {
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
            final int windowsPerPeak = PEAK_WINDOW_MS / 20;
            float[] peaks = new float[rms.length / windowsPerPeak];
            int count = 0, samples = 0;
            double sum = 0;
            float peak = 0f;
            // SoundPool decodes at most about 1 MB per sample. Long recordings
            // retain the original MediaPlayer path rather than being truncated.
            short[] mono=dry==null?null:new short[480000];
            int monoCount=0,channelIndex=0;float monoSum=0f;
            boolean pcmTooLong=false;
            short[] loopPcm=loopOut==null?null:new short[65536];
            int loopCount=0,loopRate=rate,loopChannels=channels;
            boolean loopInvalid=false;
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
                    if(loopPcm!=null){
                        if(loopCount>0&&(rate!=loopRate||channels!=loopChannels))loopInvalid=true;
                        loopRate=rate;loopChannels=channels;
                        if(channels<1||channels>2||rate<8000||rate>96000)loopInvalid=true;
                    }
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
                            float magnitude = Math.abs(value);
                            peak = Math.max(peak, magnitude);
                            int block = count / windowsPerPeak;
                            peaks[block] = Math.max(peaks[block], magnitude);
                            if(loopPcm!=null&&!loopInvalid){
                                if(loopCount>=MAX_LOOP_SAMPLES){loopInvalid=true;loopPcm=null;}
                                else {
                                    if(loopCount==loopPcm.length)loopPcm=java.util.Arrays.copyOf(loopPcm,Math.min(MAX_LOOP_SAMPLES,loopPcm.length*2));
                                    loopPcm[loopCount++]=(short)Math.round(Math.max(-1f,Math.min(1f,value))*32767f);
                                }
                            }
                            if(mono!=null&&!pcmTooLong){
                                monoSum+=value;
                                if(++channelIndex>=channels){
                                    if(monoCount>=mono.length)pcmTooLong=true;
                                    else mono[monoCount++]=(short)Math.round(Math.max(-1f,Math.min(1f,monoSum/channels))*32767f);
                                    monoSum=0f;channelIndex=0;
                                }
                            }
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
            boolean loop = isLoop(file);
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
            // Keep the beds below nearby impacts and preserve force variation
            // even for very sparse recordings such as falling snow.
            float target = file.startsWith("fog_motion_") ? .085f
                    : file.startsWith("frost_motion_") ? .075f : file.startsWith("rain_") ? .055f
                    : file.startsWith("water_motion_") ? .095f : file.startsWith("leaf_motion_") ? .075f
                    : file.startsWith("water_splash_") ? .14f : file.startsWith("duck_squeak_") ? .14f : .07f;
            float ceiling = file.startsWith("rain_") ? 1.25f : file.startsWith("water_splash_") ? 1.95f : 1.5f;
            float gain = Math.max(.08f, Math.min(ceiling, target / reference));
            byte[] envelope = new byte[loop ? 1 : (count + windowsPerPeak - 1) / windowsPerPeak];
            for (int i = 0; i < envelope.length; i++) {
                envelope[i] = (byte) Math.ceil(255f * Math.min(1f, loop ? peak : peaks[i]));
            }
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
            int duration=0;
            if(mono!=null&&!pcmTooLong&&outputEnded&&monoCount>0&&rate>0){
                int maxSample=0;
                for(int i=0;i<monoCount;i++)maxSample=Math.max(maxSample,Math.abs((int)mono[i]));
                int threshold=Math.max(90,Math.round(maxSample*.025f));
                int first=0;while(first<monoCount&&Math.abs((int)mono[first])<threshold)first++;
                int from=Math.max(0,first-rate/250);
                if(first<monoCount&&monoCount-from>rate/100){
                    try{
                        writeWav(dry,mono,from,monoCount,rate,false);
                        writeWav(wet,mono,from,monoCount,rate,true);
                        duration=Math.max(1,Math.round((monoCount-from)*1000f/rate));
                    }catch(Exception ignored){dry.delete();wet.delete();}
                }
            }
            if(loopPcm!=null&&!loopInvalid&&outputEnded&&loopCount>0
                    &&loopChannels>=1&&loopChannels<=2&&loopRate>=8000&&loopRate<=96000&&loopCount%loopChannels==0){
                try{writeLoopWav(loopOut,loopPcm,loopCount,loopRate,loopChannels);}catch(Exception ignored){}
            }
            return new Profile(gain, onset, motion, duration, envelope);
        } finally {
            if (decoder != null) {
                if (started) try { decoder.stop(); } catch (RuntimeException ignored) {}
                try { decoder.release(); } catch (RuntimeException ignored) {}
            }
            extractor.release();
        }
    }
}
