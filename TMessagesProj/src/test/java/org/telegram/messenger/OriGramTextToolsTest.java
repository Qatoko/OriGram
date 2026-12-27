package org.telegram.messenger;

import static org.junit.Assert.*;
import static org.telegram.messenger.OriGramTextTools.*;

import org.junit.Test;

public class OriGramTextToolsTest {
    @Test public void preservesRawEncodingAndRepeatedFields() {
        String base = "https://example.org/a%2Fb";
        String link = base + "?utm_medium=x&v=%2B+%20&v=two&FbClId=id&flag#page?utm_source=inside";
        assertEquals(base + "?v=%2B+%20&v=two&flag#page?utm_source=inside", cleanUrl(link));
        assertEquals(base + "#top", cleanUrl(base + "?utm_source=abc&gclid=1#top"));
        assertEquals(base + "?ref=abc&si=42&t=5", cleanUrl(base + "?ref=abc&si=42&t=5&mc_eid=a"));
        assertEquals(cleanUrl(link), cleanUrl(cleanUrl(link)));
    }

    @Test public void leavesSensitiveAndAmbiguousLinksAlone() {
        for (String url : new String[]{
                "tg://resolve?domain=test", "https://t.me/+join?id=4", "https://example.org/invite/abc?z=1",
                "https://example.org/oauth?client_id=3", "https://host/path?auth_token=x",
                "https://host/path?X-Amz-Signature=abc", "https://host/path?sig=abc",
                "https://host/path?%73ig=abc", "https://host/path?code=2", "https://host/path?state=s",
                "https://host/path?expires=99", "https://host/path?x=1;hash=2", "https://u@host/path?a=b",
                "https://host/path?redirect_uri=a", "https://host/path?x=%ZZ", "text https://host/?x=1"}) {
            String full = url + "&utm_campaign=test";
            assertEquals(full, cleanUrl(full));
        }
    }

    @Test public void removesKnownServiceSharingTagsOnly() {
        assertEquals("https://youtu.be/dQw4w9WgXcQ?t=42#top",
                cleanUrl("https://youtu.be/dQw4w9WgXcQ?si=abc&t=42#top"));
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=PLabc&t=30&feature=share",
                cleanUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ&si=abc&list=PLabc&t=30&feature=share"));
        assertEquals("https://www.instagram.com/reel/ABC123/",
                cleanUrl("https://www.instagram.com/reel/ABC123/?igsh=abc&igshid=def"));
        assertEquals("https://open.spotify.com/track/ABC123?context=album",
                cleanUrl("https://open.spotify.com/track/ABC123?si=abc&context=album"));
        for (String url : new String[]{
                "https://youtube.com.example.org/watch?v=abc&si=def",
                "https://example.org/watch?si=abc&igsh=def",
                "https://youtube.com/other?si=abc",
                "https://youtu.be/short?si=abc",
                "https://youtube.com/watch?v=abc&si=def&token=secret",
                "https://instagram.com/accounts/login/?igsh=abc",
                "https://open.spotify.com/track/ABC123?si=abc&signature=secret"}) {
            assertEquals(url, cleanUrl(url));
        }
    }

    @Test public void preservesNormalWritingAndEmoji() {
        for (String s : new String[]{"café", "Việt", "Ἔ", "Й", "á̀̅̈", "العَرَبِيَّة", "क्षि", "שָׁלוֹם", "🇪🇸👩🏽‍💻✈️1️⃣"}) {
            assertEquals(s, -1, nextRun(s, 0));
        }
    }

    @Test public void findsOnlyExcessiveRuns() {
        String run = "\u0300\u0301\u0302\u0303\u0304";
        String s = "x" + run + "Я" + run;
        assertEquals(1, nextRun(s, 0));
        assertEquals(7, nextRun(s, 6));
        assertEquals(-1, nextRun(s, 12));
        assertEquals(-1, nextRun("👩" + run, 0));
    }
}
