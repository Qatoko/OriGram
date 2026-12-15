package org.telegram.messenger;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.zip.*;

public final class OriGramIconEditorArchiveTest {
    private static int count;
    private static void check(boolean value) { if (!value) throw new AssertionError("Check " + (count+1)); count++; }
    private static byte[] bytes(String s) { return s.getBytes(StandardCharsets.UTF_8); }
    private static void put(ZipOutputStream zip, String path, String content) throws IOException {
        zip.putNextEntry(new ZipEntry(path)); zip.write(bytes(content)); zip.closeEntry();
    }
    public static void main(String[] args) throws Exception {
        File dir = Files.createTempDirectory("ori-editor-test").toFile();
        try {
            File original = new File(dir,"original.icons"), edit = new File(dir,"edit.icons"), empty = new File(dir,"empty.icons");
            try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(original))) {
                put(zip,"pack/metadata.json","{\"author\":\"A\"}");
                put(zip,"pack/old.svg","old"); put(zip,"pack/other.svg","keep");
                put(zip,"pack/README.txt","credits");
            }
            byte[] before = Files.readAllBytes(original.toPath());
            OriGramIconArchive.Manifest manifest = OriGramIconArchive.validate(original);
            String newPath="origram_edit_12345678-1234-1234-1234-123456789abc.svg";
            OriGramIconEditorArchive.rewrite(original,manifest,edit,bytes("{\"author\":\"A\",\"new\":true}"),"old.svg",newPath,bytes("new"));
            check(java.util.Arrays.equals(before,Files.readAllBytes(original.toPath())));
            OriGramIconArchive.Manifest changed=OriGramIconArchive.validate(edit);
            check(changed.rootPrefix.equals("pack/")); check(changed.json.contains("\"author\":\"A\""));
            try(ZipFile zip=new ZipFile(edit)) {
                check(zip.getEntry("pack/old.svg")==null); check(zip.getEntry("pack/other.svg")!=null);
                check(zip.getEntry("pack/README.txt")!=null); check(zip.getEntry("pack/"+newPath)!=null);
            }
            OriGramIconEditorArchive.rewrite(null,null,empty,bytes("{\"icons\":{}}"),null,null,null);
            check(OriGramIconArchive.validate(empty).json.equals("{\"icons\":{}}"));
            try { OriGramIconEditorArchive.rewrite(null,null,empty,bytes("{}"),null,null,null); throw new AssertionError(); } catch(IOException e) { count++; }
            check(OriGramIconArchive.validate(empty).json.equals("{\"icons\":{}}"));
            File bad=new File(dir,"bad.icons");
            try { OriGramIconEditorArchive.rewrite(null,null,bad,bytes("{}"),null,"../bad.svg",bytes("x")); throw new AssertionError(); } catch(IOException e) { count++; }
            check(!bad.exists());
            try { OriGramIconEditorArchive.rewrite(edit,changed,bad,bytes("{}"),null,newPath,bytes("x")); throw new AssertionError(); } catch(IOException e) { count++; }
            check(!bad.exists());
            check(OriGramIconArchive.validate(edit).json.equals(changed.json));
            File removed=new File(dir,"removed.icons");
            OriGramIconEditorArchive.rewrite(edit,changed,removed,bytes("{}"),newPath,null,null);
            try(ZipFile zip=new ZipFile(removed)) { check(zip.getEntry("pack/"+newPath)==null); check(zip.getEntry("pack/other.svg")!=null); }
            System.out.println("Icon editor archive: "+count+" checks passed");
        } finally { for(File file:dir.listFiles()) file.delete(); dir.delete(); }
    }
}
