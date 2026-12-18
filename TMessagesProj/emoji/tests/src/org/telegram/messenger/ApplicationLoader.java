package org.telegram.messenger;

import android.content.res.AssetFileDescriptor;
import java.io.IOException;

public final class ApplicationLoader {
    public static final ApplicationLoader applicationContext = new ApplicationLoader();
    public ApplicationLoader getAssets() { return this; }

    public AssetFileDescriptor openFd(String name) throws IOException {
        if (!"emoji.pack".equals(name)) throw new IOException("Unexpected asset " + name);
        if (Boolean.getBoolean("fixture.failOpen")) throw new IOException("Simulated unavailable asset");
        return new AssetFileDescriptor();
    }
}
