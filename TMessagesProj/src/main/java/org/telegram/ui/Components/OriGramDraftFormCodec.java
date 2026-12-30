package org.telegram.ui.Components;

import org.telegram.tlgen.*;

import android.text.SpannableStringBuilder;

import org.telegram.messenger.ContactsController;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.MessageObject;
import org.telegram.tgnet.SerializedData;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.HashSet;

/** Local, versioned snapshots of attachment form state. Not yet connected to the store. */
final class OriGramDraftFormCodec {
    static final int VERSION = 2;
    private static final int POLL = 1;
    private static final int CONTACTS = 2;
    private static final int MAX_ITEMS = 4096;

    private OriGramDraftFormCodec() {}

    static byte[] encodePoll(ChatAttachAlertPollLayout.OriGramPollDraft draft, int account) {
        return encodePoll(draft, account, java.util.Collections.emptyMap());
    }

    static byte[] encodePoll(ChatAttachAlertPollLayout.OriGramPollDraft draft, int account,
                             java.util.Map<String, String> paths) {
        require(draft.answers != null && draft.checks != null
                && draft.answers.length == draft.checks.length
                && draft.answersCount >= 0 && draft.answersCount <= draft.answers.length,
                "Invalid poll answer state");
        SerializedData out = new SerializedData();
        try {
            out.writeInt32(VERSION);
            out.writeInt32(POLL);
            richText(out, draft.question, account);
            richText(out, draft.description, account);
            richText(out, draft.solution, account);
            size(out, draft.answers.length);
            for (int i = 0; i < draft.answers.length; i++) {
                richText(out, draft.answers[i], account);
                out.writeBool(draft.checks[i]);
            }
            out.writeInt32(draft.answersCount);
            out.writeInt32(draft.duration);
            out.writeInt32(draft.deadline);
            out.writeBool(draft.todo);
            out.writeBool(draft.allowRevoting);
            out.writeBool(draft.shuffleOptions);
            out.writeBool(draft.allowAddingOptions);
            out.writeBool(draft.hideResults);
            out.writeBool(draft.anonymousPoll);
            out.writeBool(draft.multipleChoice);
            out.writeBool(draft.quizPoll);
            out.writeBool(draft.quizOnly);
            out.writeBool(draft.allowAdding);
            out.writeBool(draft.allowMarking);
            out.writeBool(draft.subscribersOnly);
            out.writeBool(draft.limitByCountry);
            strings(out, draft.countries);
            text(out, draft.title);
            size(out, draft.medias.size());
            for (int i = 0; i < draft.medias.size(); i++) {
                int index = draft.medias.keyAt(i);
                require(index >= -3 && index < draft.answers.length, "Invalid poll attachment index");
                out.writeInt32(index);
                OriGramDraftPollMediaCodec.write(out, draft.medias.valueAt(i), account, paths);
            }
            return out.toByteArray();
        } finally {
            out.cleanup();
        }
    }

    static ChatAttachAlertPollLayout.OriGramPollDraft decodePoll(byte[] bytes, int account) {
        SerializedData in = new SerializedData(bytes);
        try {
            header(in, POLL);
            ChatAttachAlertPollLayout.OriGramPollDraft draft = new ChatAttachAlertPollLayout.OriGramPollDraft();
            draft.question = richText(in);
            draft.description = richText(in);
            draft.solution = richText(in);
            int n = count(in);
            draft.answers = new CharSequence[n];
            draft.checks = new boolean[n];
            for (int i = 0; i < n; i++) {
                draft.answers[i] = richText(in);
                draft.checks[i] = in.readBool(true);
            }
            draft.answersCount = in.readInt32(true);
            require(draft.answersCount >= 0 && draft.answersCount <= n, "Invalid poll answer count");
            draft.duration = in.readInt32(true);
            draft.deadline = in.readInt32(true);
            draft.todo = in.readBool(true);
            draft.allowRevoting = in.readBool(true);
            draft.shuffleOptions = in.readBool(true);
            draft.allowAddingOptions = in.readBool(true);
            draft.hideResults = in.readBool(true);
            draft.anonymousPoll = in.readBool(true);
            draft.multipleChoice = in.readBool(true);
            draft.quizPoll = in.readBool(true);
            draft.quizOnly = in.readBool(true);
            draft.allowAdding = in.readBool(true);
            draft.allowMarking = in.readBool(true);
            draft.subscribersOnly = in.readBool(true);
            draft.limitByCountry = in.readBool(true);
            draft.countries = strings(in);
            draft.title = text(in);
            int attachments = count(in);
            for (int i = 0; i < attachments; i++) {
                int index = in.readInt32(true);
                require(index >= -3 && index < n && draft.medias.indexOfKey(index) < 0,
                        "Invalid or duplicate poll attachment index");
                draft.medias.put(index, OriGramDraftPollMediaCodec.read(in, account));
            }
            require(in.remaining() == 0, "Trailing poll draft data");
            return draft;
        } finally {
            in.cleanup();
        }
    }

    static byte[] encodeContacts(ChatAttachAlertContactsLayout.OriGramContactsDraft draft, int account) {
        require(!draft.contacts.isEmpty(), "Empty contact draft");
        SerializedData out = new SerializedData();
        try {
            out.writeInt32(VERSION);
            out.writeInt32(CONTACTS);
            richText(out, draft.caption, account);
            size(out, draft.contacts.size());
            HashSet<String> ids = new HashSet<>();
            for (Object item : draft.contacts) {
                if (item instanceof ContactsController.Contact) {
                    ContactsController.Contact contact = (ContactsController.Contact) item;
                    require(ids.add("c:" + contact.contact_id), "Duplicate phonebook contact");
                    require(contact.key != null || contact.user != null, "Contact has no lookup key or user");
                    out.writeInt32(1);
                    out.writeInt32(contact.contact_id);
                    text(out, contact.key);
                    text(out, contact.provider);
                    out.writeBool(contact.isGoodProvider);
                    strings(out, contact.phones);
                    strings(out, contact.phoneTypes);
                    strings(out, contact.shortPhones);
                    size(out, contact.phoneDeleted.size());
                    for (int deleted : contact.phoneDeleted) out.writeInt32(deleted);
                    text(out, contact.first_name);
                    text(out, contact.last_name);
                    out.writeBool(contact.namesFilled);
                    out.writeInt32(contact.imported);
                    out.writeBool(contact.user != null);
                    if (contact.user != null) contact.user.serializeToStream(out);
                } else if (item instanceof TLGen_User) {
                    TLGen_User user = (TLGen_User) item;
                    require(ids.add("u:" + user.id), "Duplicate Telegram contact");
                    out.writeInt32(2);
                    user.serializeToStream(out);
                } else {
                    throw new IllegalArgumentException("Unsupported contact type");
                }
            }
            return out.toByteArray();
        } finally {
            out.cleanup();
        }
    }

    static ChatAttachAlertContactsLayout.OriGramContactsDraft decodeContacts(byte[] bytes) {
        SerializedData in = new SerializedData(bytes);
        try {
            header(in, CONTACTS);
            CharSequence caption = richText(in);
            int n = count(in);
            require(n > 0, "Empty contact draft");
            ArrayList<Object> contacts = new ArrayList<>(n);
            HashSet<String> ids = new HashSet<>();
            for (int i = 0; i < n; i++) {
                int type = in.readInt32(true);
                if (type == 1) {
                    ContactsController.Contact contact = new ContactsController.Contact();
                    contact.contact_id = in.readInt32(true);
                    require(ids.add("c:" + contact.contact_id), "Duplicate phonebook contact");
                    contact.key = text(in);
                    contact.provider = text(in);
                    contact.isGoodProvider = in.readBool(true);
                    contact.phones = strings(in);
                    contact.phoneTypes = strings(in);
                    contact.shortPhones = strings(in);
                    int deleted = count(in);
                    contact.phoneDeleted = new ArrayList<>(deleted);
                    for (int j = 0; j < deleted; j++) contact.phoneDeleted.add(in.readInt32(true));
                    contact.first_name = text(in);
                    contact.last_name = text(in);
                    contact.namesFilled = in.readBool(true);
                    contact.imported = in.readInt32(true);
                    if (in.readBool(true)) contact.user = user(in);
                    require(contact.key != null || contact.user != null, "Contact has no lookup key or user");
                    contacts.add(contact);
                } else if (type == 2) {
                    TLGen_User user = user(in);
                    require(ids.add("u:" + user.id), "Duplicate Telegram contact");
                    contacts.add(user);
                } else {
                    throw new IllegalArgumentException("Unknown contact type");
                }
            }
            require(in.remaining() == 0, "Trailing contact draft data");
            return new ChatAttachAlertContactsLayout.OriGramContactsDraft(contacts, caption);
        } finally {
            in.cleanup();
        }
    }

    private static TLGen_User user(SerializedData in) {
        TLGen_User user = TLGen_User.TLdeserialize(in, in.readInt32(true), true);
        require(user != null, "Missing contact user");
        return user;
    }

    private static void header(SerializedData in, int type) {
        int version = in.readInt32(true);
        // Version 1 used the same layout with zero poll attachments.
        require(version == 1 || version == VERSION, "Unknown form draft version");
        require(in.readInt32(true) == type, "Wrong form draft type");
    }

    static void richText(SerializedData out, CharSequence value, int account) {
        out.writeBool(value != null);
        if (value == null) return;
        CharSequence[] copy = { new SpannableStringBuilder(value) };
        ArrayList<TLRPC.MessageEntity> entities = MediaDataController.getInstance(account)
                .getEntities(copy, true, false);
        require(value.toString().contentEquals(copy[0]), "Draft text changed during serialization");
        out.writeString(copy[0].toString());
        size(out, entities == null ? 0 : entities.size());
        if (entities != null) {
            for (TLRPC.MessageEntity entity : entities) {
                validateEntity(entity, copy[0].length());
                entity.serializeToStream(out);
            }
        }
    }

    static CharSequence richText(SerializedData in) {
        if (!in.readBool(true)) return null;
        SpannableStringBuilder value = new SpannableStringBuilder(in.readString(true));
        int n = count(in);
        ArrayList<TLRPC.MessageEntity> entities = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            TLRPC.MessageEntity entity = TLRPC.MessageEntity.TLdeserialize(in, in.readInt32(true), true);
            validateEntity(entity, value.length());
            entities.add(entity);
        }
        if (entities.isEmpty()) return value;
        MessageObject.addEntitiesToText(value, entities, true, true, false, true);
        return MessageObject.replaceAnimatedEmoji(value, entities, null);
    }

    private static void validateEntity(TLRPC.MessageEntity entity, int length) {
        require(entity != null && entity.offset >= 0 && entity.length >= 0
                && entity.offset <= length && entity.length <= length - entity.offset,
                "Invalid draft text entity");
    }

    private static void text(SerializedData out, String value) {
        out.writeBool(value != null);
        if (value != null) out.writeString(value);
    }

    private static String text(SerializedData in) {
        return in.readBool(true) ? in.readString(true) : null;
    }

    private static void strings(SerializedData out, ArrayList<String> values) {
        size(out, values.size());
        for (String value : values) text(out, value);
    }

    private static ArrayList<String> strings(SerializedData in) {
        int n = count(in);
        ArrayList<String> values = new ArrayList<>(n);
        for (int i = 0; i < n; i++) values.add(text(in));
        return values;
    }

    private static void size(SerializedData out, int n) {
        require(n >= 0 && n <= MAX_ITEMS, "Too many draft form items");
        out.writeInt32(n);
    }

    private static int count(SerializedData in) {
        int n = in.readInt32(true);
        require(n >= 0 && n <= MAX_ITEMS, "Invalid draft form count");
        return n;
    }

    private static void require(boolean valid, String reason) {
        if (!valid) throw new IllegalArgumentException(reason);
    }
}
