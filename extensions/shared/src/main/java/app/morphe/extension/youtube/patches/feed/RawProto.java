/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04.
 * Written by lavinhoque33, 2026-12-19.
 */
package app.morphe.extension.youtube.patches.feed;

import androidx.annotation.Nullable;

import com.google.protobuf.ByteString;
import com.google.protobuf.CodedInputStream;
import com.google.protobuf.CodedOutputStream;
import com.google.protobuf.InvalidProtocolBufferException;
import com.google.protobuf.WireFormat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Reads and rewrites the fields of messages whose schema the extension does not have,
 * by their field numbers, such as the subscriptions of the elements that the templates of the server define.
 */
final class RawProto {
    private static final int MAX_NESTED_DEPTH = 12;

    private RawProto() {
    }

    /**
     * @return The bytes of the first length-delimited field with the number, or null if absent.
     */
    @Nullable
    static ByteString field(ByteString message, int number) {
        try {
            CodedInputStream input = message.newCodedInput();
            while (!input.isAtEnd()) {
                final int tag = input.readTag();
                if (tag == 0) {
                    return null;
                }

                if (WireFormat.getTagFieldNumber(tag) == number
                        && WireFormat.getTagWireType(tag) == WireFormat.WIRETYPE_LENGTH_DELIMITED) {
                    return input.readBytes();
                }
                input.skipField(tag);
            }
        } catch (IOException ex) {
            // Not a message of the expected shape.
        }

        return null;
    }

    /**
     * @return The value of the first varint field with the number, or null if absent.
     */
    @Nullable
    static Long varint(ByteString message, int number) {
        try {
            CodedInputStream input = message.newCodedInput();
            while (!input.isAtEnd()) {
                final int tag = input.readTag();
                if (tag == 0) {
                    return null;
                }

                if (WireFormat.getTagFieldNumber(tag) == number
                        && WireFormat.getTagWireType(tag) == WireFormat.WIRETYPE_VARINT) {
                    return input.readInt64();
                }
                input.skipField(tag);
            }
        } catch (IOException ex) {
            // Not a message of the expected shape.
        }

        return null;
    }

    /**
     * @return The numbers of the fields of the message, in order and without repeats.
     */
    static List<Integer> fieldNumbers(ByteString message) {
        List<Integer> numbers = new ArrayList<>();
        try {
            CodedInputStream input = message.newCodedInput();
            while (!input.isAtEnd()) {
                final int tag = input.readTag();
                if (tag == 0) {
                    break;
                }

                Integer number = WireFormat.getTagFieldNumber(tag);
                if (!numbers.contains(number)) {
                    numbers.add(number);
                }
                input.skipField(tag);
            }
        } catch (IOException ex) {
            numbers.add(-1);
        }

        return numbers;
    }

    /**
     * @return The bytes of every length-delimited field of the message, or none if it is not a message.
     */
    static List<byte[]> lengthDelimitedFields(byte[] message) {
        List<byte[]> payloads = new ArrayList<>();
        try {
            for (int[] field : scan(message)) {
                if (field[1] == WireFormat.WIRETYPE_LENGTH_DELIMITED) {
                    payloads.add(Arrays.copyOfRange(message, field[3], field[4]));
                }
            }
        } catch (IOException ex) {
            payloads.clear();
        }

        return payloads;
    }

    /**
     * Finds the length-delimited fields whose bytes are the leaf, also in nested messages.
     *
     * @return The paths of field numbers from the message to each field, the last one being the leaf field.
     */
    static List<int[]> findLeaf(byte[] message, byte[] leaf) {
        List<int[]> paths = new ArrayList<>();
        collectLeaf(message, leaf, new int[0], paths);
        return paths;
    }

    /**
     * Sets the length-delimited field of the message at the path, creating the messages that the path crosses.
     * The other fields of the message keep their bytes, and an existing field with the number is replaced.
     *
     * @param path Numbers of the length-delimited fields from the message to the one that holds the field.
     */
    static byte[] setField(byte[] message, int[] path, int number, byte[] value) throws IOException {
        return setField(message, path, 0, number, (writer, field) -> writer.writeByteArray(field, value),
                WireFormat.WIRETYPE_LENGTH_DELIMITED);
    }

    /**
     * Sets the varint field of the message at the path, creating the messages that the path crosses.
     * The other fields of the message keep their bytes, and an existing varint field with the number is replaced.
     *
     * @param path Numbers of the length-delimited fields from the message to the one that holds the field.
     */
    static byte[] setVarint(byte[] message, int[] path, int number, long value) throws IOException {
        return setField(message, path, 0, number, (writer, field) -> writer.writeUInt64(field, value),
                WireFormat.WIRETYPE_VARINT);
    }

    /**
     * @return The bytes of the field that the path leads to, or null if a field of the path is absent.
     */
    @Nullable
    static ByteString at(ByteString message, int... path) {
        ByteString current = message;
        for (int number : path) {
            current = field(current, number);
            if (current == null) {
                return null;
            }
        }

        return current;
    }

    /**
     * @return The fields of the message with the numbers, in their order and with their bytes,
     * and nothing for the others.
     */
    static byte[] copyFields(byte[] message, int... numbers) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(message.length);
        for (int[] field : scan(message)) {
            for (int number : numbers) {
                if (field[0] == number) {
                    out.write(message, field[2], field[4] - field[2]);
                    break;
                }
            }
        }

        return out.toByteArray();
    }

    /**
     * Replaces every length-delimited field whose bytes are the old leaf, also in nested messages.
     */
    static byte[] replaceLeaf(byte[] message, byte[] oldLeaf, byte[] newLeaf) {
        try {
            return replaceLeaf(message, oldLeaf, newLeaf, 0);
        } catch (IOException ex) {
            return message;
        }
    }

    private static void collectLeaf(byte[] message, byte[] leaf, int[] path, List<int[]> paths) {
        if (path.length > MAX_NESTED_DEPTH) {
            return;
        }

        List<int[]> fields;
        try {
            fields = scan(message);
        } catch (IOException ex) {
            return;
        }

        for (int[] field : fields) {
            if (field[1] != WireFormat.WIRETYPE_LENGTH_DELIMITED) {
                continue;
            }

            byte[] payload = Arrays.copyOfRange(message, field[3], field[4]);
            int[] fieldPath = Arrays.copyOf(path, path.length + 1);
            fieldPath[path.length] = field[0];
            if (Arrays.equals(payload, leaf)) {
                paths.add(fieldPath);
            } else if (payload.length > leaf.length && indexOf(payload, leaf) >= 0) {
                collectLeaf(payload, leaf, fieldPath, paths);
            }
        }
    }

    /**
     * Writes the value of the field that {@link #setField} sets.
     */
    private interface FieldWriter {
        void write(CodedOutputStream writer, int number) throws IOException;
    }

    private static byte[] setField(byte[] message, int[] path, int depth, int number, FieldWriter value,
                                   int valueWireType) throws IOException {
        List<int[]> fields = scan(message);
        final boolean leaf = depth == path.length;
        final int target = leaf ? number : path[depth];
        final int wireType = leaf ? valueWireType : WireFormat.WIRETYPE_LENGTH_DELIMITED;
        ByteArrayOutputStream out = new ByteArrayOutputStream(message.length + 16);
        CodedOutputStream writer = CodedOutputStream.newInstance(out);
        boolean written = false;
        for (int[] field : fields) {
            final boolean match = field[0] == target && field[1] == wireType;
            if (!match) {
                copy(message, field, out, writer);
            } else if (!written) {
                written = true;
                writeField(message, field, path, depth, number, value, valueWireType, target, writer);
            } else if (!leaf) {
                // Another message with the same field number is kept as it is.
                copy(message, field, out, writer);
            }
        }
        if (!written) {
            if (leaf) {
                value.write(writer, target);
            } else {
                writer.writeByteArray(target,
                        setField(new byte[0], path, depth + 1, number, value, valueWireType));
            }
        }
        writer.flush();

        return out.toByteArray();
    }

    private static void writeField(byte[] message, int[] field, int[] path, int depth, int number,
                                   FieldWriter value, int valueWireType, int target, CodedOutputStream writer)
            throws IOException {
        if (depth == path.length) {
            value.write(writer, target);
        } else {
            writer.writeByteArray(target, setField(Arrays.copyOfRange(message, field[3], field[4]), path,
                    depth + 1, number, value, valueWireType));
        }
    }

    private static byte[] replaceLeaf(byte[] message, byte[] oldLeaf, byte[] newLeaf, int depth)
            throws IOException {
        if (depth > MAX_NESTED_DEPTH || indexOf(message, oldLeaf) < 0) {
            return message;
        }

        List<int[]> fields = scan(message);
        ByteArrayOutputStream out = new ByteArrayOutputStream(message.length + 16);
        CodedOutputStream writer = CodedOutputStream.newInstance(out);
        for (int[] field : fields) {
            if (field[1] != WireFormat.WIRETYPE_LENGTH_DELIMITED) {
                copy(message, field, out, writer);
                continue;
            }

            byte[] payload = Arrays.copyOfRange(message, field[3], field[4]);
            if (Arrays.equals(payload, oldLeaf)) {
                writer.writeByteArray(field[0], newLeaf);
                continue;
            }

            byte[] replaced = payload;
            if (payload.length > oldLeaf.length && indexOf(payload, oldLeaf) >= 0) {
                try {
                    replaced = replaceLeaf(payload, oldLeaf, newLeaf, depth + 1);
                } catch (InvalidProtocolBufferException ex) {
                    // Text that contains the leaf, such as a longer string.
                }
            }
            writer.writeByteArray(field[0], replaced);
        }
        writer.flush();

        return out.toByteArray();
    }

    /**
     * @return For each field of the message: number, wire type, start, start of the payload, end.
     */
    private static List<int[]> scan(byte[] message) throws IOException {
        List<int[]> fields = new ArrayList<>();
        CodedInputStream input = CodedInputStream.newInstance(message);
        while (!input.isAtEnd()) {
            final int start = input.getTotalBytesRead();
            final int tag = input.readTag();
            if (tag == 0) {
                throw new InvalidProtocolBufferException("Zero tag");
            }

            final int wireType = WireFormat.getTagWireType(tag);
            int payloadStart = input.getTotalBytesRead();
            if (wireType == WireFormat.WIRETYPE_LENGTH_DELIMITED) {
                final int length = input.readRawVarint32();
                payloadStart = input.getTotalBytesRead();
                input.skipRawBytes(length);
            } else if (!input.skipField(tag)) {
                throw new InvalidProtocolBufferException("Unexpected end group");
            }
            fields.add(new int[] {WireFormat.getTagFieldNumber(tag), wireType, start, payloadStart,
                    input.getTotalBytesRead()});
        }

        return fields;
    }

    private static void copy(byte[] message, int[] field, ByteArrayOutputStream out, CodedOutputStream writer)
            throws IOException {
        writer.flush();
        out.write(message, field[2], field[4] - field[2]);
    }

    private static int indexOf(byte[] array, byte[] sub) {
        if (sub.length == 0) {
            return 0;
        }

        outer:
        for (int i = 0; i <= array.length - sub.length; i++) {
            for (int j = 0; j < sub.length; j++) {
                if (array[i + j] != sub[j]) {
                    continue outer;
                }
            }
            return i;
        }

        return -1;
    }
}
