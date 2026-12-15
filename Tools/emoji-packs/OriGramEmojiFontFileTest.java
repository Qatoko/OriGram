import org.telegram.messenger.OriGramEmojiFontFile;
import java.io.*;
import java.nio.file.*;
import java.nio.*;

public class OriGramEmojiFontFileTest {
    static int checks;
    static byte[] make(String... extra) {
        String[] tags = new String[3 + extra.length];
        tags[0]="cmap"; tags[1]="head"; tags[2]="maxp";
        System.arraycopy(extra,0,tags,3,extra.length);
        ByteBuffer b=ByteBuffer.allocate(12+16*tags.length+64*tags.length);
        b.putInt(0x00010000).putShort((short)tags.length).position(12);
        int off=12+16*tags.length;
        for (String tag:tags) { for (char c:tag.toCharArray()) b.put((byte)c); b.putInt(0).putInt(off).putInt(64); off+=64; }
        return b.array();
    }
    static byte[] edit(byte[] data,int pos,int value) { ByteBuffer.wrap(data).putInt(pos,value); return data; }
    static void check(byte[] data,boolean ok) throws Exception {
        Path p=Files.createTempFile("emoji-font-test", ".font");
        try { Files.write(p,data); boolean valid=true; try { OriGramEmojiFontFile.validate(p.toFile()); } catch(IOException e) {valid=false;}
            if(valid!=ok) throw new AssertionError("case "+checks+" expected "+ok); checks++;
        } finally {Files.delete(p);}
    }
    public static void main(String[] args) throws Exception {
        check(make("CBDT","CBLC"),true); check(make("COLR","CPAL"),true); check(make("sbix"),true);
        check(edit(make("sbix"),0,0x4f54544f),true);
        check(make(),false); check(make("CBDT"),false); check(make("COLR"),false); check(make("SVG "),false);
        check(make("sbix","sbix"),false); check(edit(make("sbix"),0,0x74746366),false);
        check(new byte[11],false); check(edit(make("sbix"),4,0),false);
        check(edit(make("sbix"),4,0xffff0000),false); check(edit(make("sbix"),20,1),false);
        check(edit(make("sbix"),20,-1),false); check(edit(make("sbix"),24,-1),false);
        check(edit(make("sbix"),24,1),false); check(edit(make("sbix"),36,76),false);
        Path p=Files.createTempFile("emoji-font-large", ".font");
        try(RandomAccessFile f=new RandomAccessFile(p.toFile(),"rw")){ f.setLength(OriGramEmojiFontFile.MAX_BYTES+1); }
        try { try {OriGramEmojiFontFile.validate(p.toFile());throw new AssertionError("oversized accepted");} catch(IOException e){checks++;} } finally {Files.delete(p);}
        System.out.println(checks+" font structure checks passed");
        for (String filename : args) { OriGramEmojiFontFile.validate(new File(filename)); System.out.println("Real font structure accepted: " + new File(filename).getName()); }
    }
}
