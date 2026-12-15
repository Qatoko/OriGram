import org.telegram.messenger.OriGramIconArchive;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.zip.*;

/** Standalone JDK regression tests; no Android runtime required. */
public final class OriGramIconArchiveTest {
    static void check(String prefix, boolean valid, String... names) throws Exception {
        File file = Files.createTempFile("origram-icons-", ".icons").toFile();
        try {
            try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(file))) {
                for (String name : names) {
                    zip.putNextEntry(new ZipEntry(name));
                    if (!name.endsWith("/")) zip.write("{}".getBytes(StandardCharsets.UTF_8));
                    zip.closeEntry();
                }
            }
            try {
                OriGramIconArchive.Manifest result = OriGramIconArchive.validate(file);
                if (!valid || !result.rootPrefix.equals(prefix) || !result.json.equals("{}")) {
                    throw new AssertionError("Unexpected acceptance: " + java.util.Arrays.toString(names));
                }
            } catch (IOException e) {
                if (valid) throw e;
            }
        } finally { Files.deleteIfExists(file.toPath()); }
    }
    static void extraction() throws Exception {
        File dir = Files.createTempDirectory("ori-extract-").toFile();
        File file = new File(dir, "test.icons");
        File output = new File(dir, "output");
        try {
            try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(file))) {
                for (String name : new String[]{"pack/metadata.json", "pack/icons/a.png"}) {
                    zip.putNextEntry(new ZipEntry(name)); zip.write("{}".getBytes(StandardCharsets.UTF_8)); zip.closeEntry();
                }
            }
            OriGramIconArchive.Manifest manifest = OriGramIconArchive.validate(file);
            if (!"pack/icons/a.png".equals(OriGramIconArchive.requireEntry(manifest, "icons/a.png"))) throw new AssertionError();
            for (String bad : new String[]{"../metadata.json", "metadata.json", "missing.png", "/icons/a.png", "pack/icons/a.png"}) {
                try { OriGramIconArchive.requireEntry(manifest, bad); throw new AssertionError(bad); }
                catch (IOException expected) { }
            }
            try (ZipFile zip = new ZipFile(file)) {
                OriGramIconArchive.extractEntry(zip, manifest, "icons/a.png", output);
                if (!"{}".equals(Files.readString(output.toPath()))) throw new AssertionError();
                try { OriGramIconArchive.extractEntry(zip, manifest, "icons/a.png", output); throw new AssertionError("overwrite"); }
                catch (IOException expected) { }
            }
        } finally { output.delete(); file.delete(); dir.delete(); }
    }
    public static void main(String[] args) throws Exception {
        check("", true, "metadata.json", "icons/delete.png");
        check("pack/", true, "pack/", "pack/metadata.json", "pack/icons/delete.svg");
        check("", false, "icons/a.png");
        check("", false, "metadata.json", "../escape.png");
        check("", false, "metadata.json", "/absolute.png");
        check("", false, "metadata.json", "icons\\bad.png");
        check("", false, "metadata.json", "icons/./a.png");
        check("", false, "metadata.json", "icons", "icons/a.png");
        check("", false, "a/metadata.json", "b/icon.png");
        check("", false, "metadata.json", "icons//a.png");
        check("", false, "metadata.json", "icons/C:bad.png");
        extraction();
        System.out.println("19 archive validation/extraction checks passed");
    }
}
