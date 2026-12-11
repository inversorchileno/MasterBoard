package org.masterboard.app;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Build;

import java.io.RandomAccessFile;

/**
 * Native Android microphone recorder writing standard 16-bit mono PCM WAV files
 * on a background thread with real-time amplitude metering and native runtime
 * RECORD_AUDIO permission prompts.
 */
public final class AudioRecorderHelper {
    private static final int REQ_RECORD_AUDIO = 7421;
    private static final int DEFAULT_SAMPLE_RATE = 16000;

    private static volatile boolean sRecording = false;
    private static volatile float sCurrentLevel = 0.0f;
    private static volatile long sDataBytes = 0;
    private static volatile int sSampleRate = DEFAULT_SAMPLE_RATE;

    private static AudioRecord sAudioRecord;
    private static Thread sRecordThread;
    private static String sOutputPath;

    private AudioRecorderHelper() {}

    public static boolean hasPermission(Activity activity) {
        if (activity == null) {
            return false;
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return true;
        }
        return activity.checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static void requestPermission(final Activity activity) {
        if (activity == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return;
        }
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                activity.requestPermissions(
                        new String[]{ Manifest.permission.RECORD_AUDIO },
                        REQ_RECORD_AUDIO);
            }
        });
    }

    public static boolean startRecording(Activity activity, final String outputPath) {
        if (activity == null || outputPath == null || outputPath.isEmpty()) {
            return false;
        }
        if (!hasPermission(activity)) {
            requestPermission(activity);
            return false;
        }

        stopRecording();

        int rate = DEFAULT_SAMPLE_RATE;
        int minBuf = AudioRecord.getMinBufferSize(
                rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        if (minBuf <= 0) {
            rate = 44100;
            minBuf = AudioRecord.getMinBufferSize(
                    rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        }
        if (minBuf <= 0) {
            return false;
        }

        final int bufferBytes = Math.max(minBuf * 2, 4096);
        AudioRecord recorder;
        try {
            recorder = new AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    rate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferBytes);
        } catch (SecurityException | IllegalArgumentException e) {
            return false;
        }

        if (recorder.getState() != AudioRecord.STATE_INITIALIZED) {
            recorder.release();
            return false;
        }

        sAudioRecord = recorder;
        sSampleRate = rate;
        sOutputPath = outputPath;
        sDataBytes = 0;
        sCurrentLevel = 0.0f;
        sRecording = true;

        try {
            recorder.startRecording();
        } catch (IllegalStateException e) {
            sRecording = false;
            recorder.release();
            sAudioRecord = null;
            return false;
        }

        final int sampleRateFinal = rate;
        sRecordThread = new Thread(new Runnable() {
            @Override
            public void run() {
                RandomAccessFile wav = null;
                try {
                    wav = new RandomAccessFile(outputPath, "rw");
                    wav.setLength(0);
                    writeWavHeader(wav, sampleRateFinal, 1, 16, 0);

                    byte[] buf = new byte[bufferBytes];
                    while (sRecording) {
                        int read = recorder.read(buf, 0, buf.length);
                        if (read > 0) {
                            wav.write(buf, 0, read);
                            sDataBytes += read;

                            int maxAbs = 0;
                            for (int i = 0; i + 1 < read; i += 2) {
                                int sample = (buf[i] & 0xFF) | (buf[i + 1] << 8);
                                int abs = Math.abs(sample);
                                if (abs > maxAbs) {
                                    maxAbs = abs;
                                }
                            }
                            sCurrentLevel = Math.min(1.0f, (float) Math.sqrt(maxAbs / 32768.0) * 1.4f);
                        } else if (read < 0) {
                            break;
                        }
                    }

                    writeWavHeader(wav, sampleRateFinal, 1, 16, sDataBytes);
                } catch (Exception ignored) {
                } finally {
                    sCurrentLevel = 0.0f;
                    if (wav != null) {
                        try {
                            wav.close();
                        } catch (Exception ignored) {
                        }
                    }
                }
            }
        }, "MasterBoardAudioRec");
        sRecordThread.start();
        return true;
    }

    public static boolean stopRecording() {
        sRecording = false;
        if (sAudioRecord != null) {
            try {
                if (sAudioRecord.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING) {
                    sAudioRecord.stop();
                }
            } catch (Exception ignored) {
            }
        }
        if (sRecordThread != null) {
            try {
                sRecordThread.join(1000);
            } catch (InterruptedException ignored) {
            }
            sRecordThread = null;
        }
        if (sAudioRecord != null) {
            try {
                sAudioRecord.release();
            } catch (Exception ignored) {
            }
            sAudioRecord = null;
        }
        sCurrentLevel = 0.0f;
        return sDataBytes > 0 && sOutputPath != null;
    }

    public static boolean isRecording() {
        return sRecording;
    }

    public static float getLevel() {
        return sCurrentLevel;
    }

    public static int getElapsedSeconds() {
        long bytesPerSec = (long) sSampleRate * 2L;
        return bytesPerSec > 0 ? (int) (sDataBytes / bytesPerSec) : 0;
    }

    private static void writeWavHeader(RandomAccessFile out, int sampleRate, int channels,
                                       int bitsPerSample, long dataSize) throws Exception {
        long totalDataLen = dataSize + 36;
        long byteRate = (long) sampleRate * channels * bitsPerSample / 8;
        byte[] header = new byte[44];
        header[0] = 'R'; header[1] = 'I'; header[2] = 'F'; header[3] = 'F';
        header[4] = (byte) (totalDataLen & 0xff);
        header[5] = (byte) ((totalDataLen >> 8) & 0xff);
        header[6] = (byte) ((totalDataLen >> 16) & 0xff);
        header[7] = (byte) ((totalDataLen >> 24) & 0xff);
        header[8] = 'W'; header[9] = 'A'; header[10] = 'V'; header[11] = 'E';
        header[12] = 'f'; header[13] = 'm'; header[14] = 't'; header[15] = ' ';
        header[16] = 16; header[17] = 0; header[18] = 0; header[19] = 0;
        header[20] = 1; header[21] = 0; // PCM
        header[22] = (byte) channels; header[23] = 0;
        header[24] = (byte) (sampleRate & 0xff);
        header[25] = (byte) ((sampleRate >> 8) & 0xff);
        header[26] = (byte) ((sampleRate >> 16) & 0xff);
        header[27] = (byte) ((sampleRate >> 24) & 0xff);
        header[28] = (byte) (byteRate & 0xff);
        header[29] = (byte) ((byteRate >> 8) & 0xff);
        header[30] = (byte) ((byteRate >> 16) & 0xff);
        header[31] = (byte) ((byteRate >> 24) & 0xff);
        header[32] = (byte) (channels * bitsPerSample / 8); header[33] = 0;
        header[34] = (byte) bitsPerSample; header[35] = 0;
        header[36] = 'd'; header[37] = 'a'; header[38] = 't'; header[39] = 'a';
        header[40] = (byte) (dataSize & 0xff);
        header[41] = (byte) ((dataSize >> 8) & 0xff);
        header[42] = (byte) ((dataSize >> 16) & 0xff);
        header[43] = (byte) ((dataSize >> 24) & 0xff);
        out.seek(0);
        out.write(header, 0, 44);
    }
}
