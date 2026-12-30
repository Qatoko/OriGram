package org.telegram.messenger;

import org.junit.Test;
import org.telegram.messenger.MediaDataController.DraftVoice;
import org.telegram.tgnet.SerializedData;
import org.telegram.tgnet.TLRPC;
import org.telegram.tlgen.TLGen_Bool;
import org.telegram.tlgen.TLGen_InputDocument;
import org.telegram.tlgen.TLGen_InputDocument_inputDocument;
import org.telegram.tlgen.TLMethod_account_registerDevice;
import org.telegram.tlgen.TLMethod_messages_saveGif;

import static org.junit.Assert.*;

public class OriGramUpgrade135Test {
    @Test public void oldVoiceDraftKeepsAccountTopicAndRange() {
        DraftVoice draft = DraftVoice.fromString("@/draft.ogg\n96000\n3\n2000\n1;0.25;0.75;12345678901;-1234;83\n\u0012\n\n");
        assertNotNull(draft);
        DraftVoice restored = DraftVoice.fromString(draft.toString());
        assertNotNull(restored);
        assertEquals(12345678901L, restored.oriGramOwner);
        assertEquals(-1234, restored.oriGramDialog);
        assertEquals(83, restored.oriGramTopic);
        assertEquals("/draft.ogg", restored.path);
        assertTrue(restored.once);
        assertEquals(2000, restored.recordTimeCount);
        assertEquals(.25f, restored.left, 0f);
        assertEquals(.75f, restored.right, 0f);
    }

    @Test public void nativeVoiceDraftWithoutMetadataIsStillReadable() {
        DraftVoice draft = DraftVoice.fromString("@/draft.ogg\n0\n0\n3200\n0");
        assertNotNull(draft);
        assertEquals(0, draft.oriGramOwner);
        assertEquals(3200, draft.recordTimeCount);
        assertFalse(draft.once);
        assertEquals(1f, draft.right, 0f);
    }

    @Test public void translationKeyIsIndependentOfVideoLanguageAndExpandedTranscript() {
        for (int mask = 0; mask < 8; mask++) {
            TLRPC.Message source = new TLRPC.TL_message();
            source.oriGramTranslationKey = (mask & 1) != 0 ? "local-key" : null;
            source.videoSpeechLanguage = (mask & 2) != 0 ? "99|1|ru" : null;
            source.voiceTranscriptionExpanded = (mask & 4) != 0;
            SerializedData out = new SerializedData();
            new MessageCustomParamsHelper.Params_v1(source).serializeToStream(out);
            SerializedData in = new SerializedData(out.toByteArray());
            assertEquals(1, in.readInt32(true));
            assertEquals(mask << 17, in.readInt32(true));
            in = new SerializedData(out.toByteArray());
            in.readInt32(true);
            TLRPC.Message result = new TLRPC.TL_message();
            new MessageCustomParamsHelper.Params_v1(result).readParams(in, true);
            assertEquals(source.oriGramTranslationKey, result.oriGramTranslationKey);
            assertEquals(source.videoSpeechLanguage, result.videoSpeechLanguage);
            assertEquals(source.voiceTranscriptionExpanded, result.voiceTranscriptionExpanded);
            assertEquals(0, in.remaining());
        }
    }

    @Test public void gifSaveAndRemovalKeepTheRefreshedReference() {
        for (boolean remove : new boolean[]{false, true}) {
            TLMethod_messages_saveGif request = new TLMethod_messages_saveGif();
            request.id = new TLGen_InputDocument_inputDocument();
            request.id.id = 9876543210L;
            request.id.access_hash = 12345678901L;
            request.id.file_reference = new byte[]{1, 0, 3};
            request.unsave = remove;
            SerializedData out = new SerializedData();
            request.serializeToStream(out);
            SerializedData in = new SerializedData(out.toByteArray());
            assertEquals(0x327a30cb, in.readInt32(true));
            TLGen_InputDocument id = TLGen_InputDocument.TLdeserialize(in, in.readInt32(true), true);
            assertEquals(request.id.id, id.id);
            assertEquals(request.id.access_hash, id.access_hash);
            assertArrayEquals(request.id.file_reference, id.file_reference);
            assertEquals(remove, in.readBool(true));
            assertEquals(0, in.remaining());
        }
    }

    @Test public void pushAndGifCallbacksRecognizeGeneratedBooleanResponses() {
        TLMethod_account_registerDevice push = new TLMethod_account_registerDevice();
        TLMethod_messages_saveGif gif = new TLMethod_messages_saveGif();
        for (boolean success : new boolean[]{true, false}) {
            int constructor = success ? 0x997275b5 : 0xbc799737;
            SerializedData input = new SerializedData(new byte[0]);
            assertEquals(success, TLGen_Bool.boolTrue.is(push.deserializeResponseT(input, constructor, true)));
            assertEquals(success, TLGen_Bool.boolTrue.is(gif.deserializeResponseT(input, constructor, true)));
        }
        assertFalse(TLGen_Bool.boolTrue.is(null));
    }
}
