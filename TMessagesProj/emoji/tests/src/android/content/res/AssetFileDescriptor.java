package android.content.res;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;

/** Host fixture with a non-zero asset offset and unrelated trailing bytes. */
public final class AssetFileDescriptor implements AutoCloseable {
    private final File file = new File(System.getProperty("fixture.asset"));

    public FileInputStream createInputStream() throws IOException {
        return new FileInputStream(file);
    }

    public long getStartOffset() { return 137; }
    public long getLength() { return file.length() - getStartOffset() - 7; }
    public void close() {}
}
