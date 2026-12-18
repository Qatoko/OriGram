package org.telegram.messenger;

public class LanguageDetector {
    public interface StringCallback {
        void run(String str);
    }
    public interface ExceptionCallback {
        void run(Exception e);
    }

    public static boolean hasSupport() {
        return true;
    }

    public static void detectLanguage(String text, StringCallback onSuccess, ExceptionCallback onFail) {
        detectLanguage(text, onSuccess, onFail, false);
    }

    public static void detectLanguage(String text, StringCallback onSuccess, ExceptionCallback onFail, boolean initializeFirst) {
        try {
            if (initializeFirst) {
                com.google.mlkit.common.sdkinternal.MlKitContext.zza(ApplicationLoader.applicationContext);
            }
            var client = com.google.mlkit.nl.languageid.LanguageIdentification.getClient();
            try {
                client.identifyLanguage(text).addOnCompleteListener(task -> {
                    client.close();
                    if (task.isSuccessful()) {
                        if (onSuccess != null) onSuccess.run(task.getResult());
                    } else if (onFail != null) {
                        onFail.run(task.getException());
                    }
                });
            } catch (Throwable error) {
                client.close();
                throw error;
            }
        } catch (IllegalStateException e) {
            if (!initializeFirst) {
                detectLanguage(text, onSuccess, onFail, true);
            } else {
                if (onFail != null) {
                    onFail.run(e);
                }
                FileLog.e(e, false);
            }
        } catch (Exception e) {
            if (onFail != null) {
                onFail.run(e);
            }
            FileLog.e(e);
        } catch (Throwable t) {
            if (onFail != null) {
                onFail.run(null);
            }
            FileLog.e(t, false);
        }
    }
}
