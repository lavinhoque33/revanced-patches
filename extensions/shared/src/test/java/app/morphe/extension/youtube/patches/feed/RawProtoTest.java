/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04.
 * Written by lavinhoque33, 2026-12-19.
 */
package app.morphe.extension.youtube.patches.feed;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import com.google.protobuf.ByteString;
import com.google.protobuf.CodedOutputStream;

import java.io.ByteArrayOutputStream;
import java.util.List;

import org.junit.Test;

public class RawProtoTest {
    private static final byte[] KEY = bytes("key-1");

    @Test
    public void findsTheLeafInNestedMessagesAndNothingElse() throws Exception {
        byte[] message = message(
                field(1, bytes("other")),
                field(2, message(field(3, KEY), field(4, message(field(5, KEY), varint(6, 7))))));

        List<int[]> paths = RawProto.findLeaf(message, KEY);

        assertEquals(2, paths.size());
        assertArrayEquals(new int[] {2, 3}, paths.get(0));
        assertArrayEquals(new int[] {2, 4, 5}, paths.get(1));
    }

    @Test
    public void replacesTheLeafEverywhereAndKeepsTheOtherFieldsAsTheyAre() throws Exception {
        byte[] message = message(varint(9, 300), field(2, message(field(3, KEY), field(4, bytes("a key-1 text")))));

        byte[] replaced = RawProto.replaceLeaf(message, KEY, bytes("a-longer-key"));

        assertArrayEquals(message(varint(9, 300),
                field(2, message(field(3, bytes("a-longer-key")), field(4, bytes("a key-1 text"))))), replaced);
    }

    @Test
    public void setsAFieldAtAPathAndCreatesTheMissingMessages() throws Exception {
        byte[] message = message(varint(9, 300), field(2, message(field(3, bytes("old")), varint(8, 1))));

        byte[] existing = RawProto.setField(message, new int[] {2}, 3, KEY);
        byte[] created = RawProto.setField(message, new int[] {5, 6}, 7, KEY);

        assertEquals(1, RawProto.findLeaf(existing, KEY).size());
        assertEquals(0, RawProto.findLeaf(existing, bytes("old")).size());
        assertEquals(1L, (long) RawProto.varint(RawProto.field(ByteString.copyFrom(existing), 2), 8));
        assertArrayEquals(new int[] {5, 6, 7}, RawProto.findLeaf(created, KEY).get(0));
        assertEquals(300L, (long) RawProto.varint(ByteString.copyFrom(created), 9));
    }

    @Test
    public void setsAVarintAndKeepsALengthDelimitedFieldWithTheSameNumber() throws Exception {
        byte[] message = message(varint(9, 300), field(2, message(field(3, bytes("text")), varint(3, 1))));

        byte[] replaced = RawProto.setVarint(message, new int[] {2}, 3, 0);
        byte[] created = RawProto.setVarint(message, new int[] {5, 6}, 7, 4);

        ByteString inner = RawProto.field(ByteString.copyFrom(replaced), 2);
        assertEquals(0L, (long) RawProto.varint(inner, 3));
        assertArrayEquals(bytes("text"), RawProto.field(inner, 3).toByteArray());
        assertEquals(4L, (long) RawProto.varint(RawProto.at(ByteString.copyFrom(created), 5, 6), 7));
        assertEquals(300L, (long) RawProto.varint(ByteString.copyFrom(created), 9));
    }

    @Test
    public void copiesOnlyTheFieldsWithTheNumbers() throws Exception {
        byte[] message = message(varint(1, 60), field(2, bytes("a")), varint(3, 5), field(4, bytes("b")));

        assertArrayEquals(message(varint(1, 60), field(4, bytes("b"))), RawProto.copyFields(message, 1, 4));
    }

    static byte[] bytes(String text) {
        return text.getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    static byte[] message(byte[]... fields) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] field : fields) {
            out.write(field);
        }

        return out.toByteArray();
    }

    static byte[] field(int number, byte[] value) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        CodedOutputStream writer = CodedOutputStream.newInstance(out);
        writer.writeByteArray(number, value);
        writer.flush();

        return out.toByteArray();
    }

    static byte[] varint(int number, long value) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        CodedOutputStream writer = CodedOutputStream.newInstance(out);
        writer.writeInt64(number, value);
        writer.flush();

        return out.toByteArray();
    }
}
