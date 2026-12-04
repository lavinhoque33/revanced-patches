/*
 * Copyright (C) 2026 anddea
 *
 * This file is part of the revanced-patches project:
 * https://github.com/anddea/revanced-patches
 *
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavinhoque33, 2026-12-03.
 *
 * ------------------------------------------------------------------------
 * GPLv3 Section 7 – Additional Terms & Attribution Requirements
 * ------------------------------------------------------------------------
 *
 * This file contains substantial original work by the author(s) listed above.
 *
 * In accordance with Section 7 of the GNU General Public License v3.0,
 * the following additional terms apply to this file:
 *
 * 1. Source Credit Preservation (Section 7(b)): This specific copyright notice
 *    and the list of original authors above must be preserved in any copy
 *    or derivative work. You may add your own copyright notice below it,
 *    but you may not remove the original one.
 *
 * 2. Origin & Modification Marking (Section 7(c)): Modified versions must be
 *    clearly marked as such (e.g., by adding a "Modified by" line or a new
 *    copyright notice) and must not be misrepresented as the original work.
 *
 * 3. Version Control Attribution (Section 7(b)): Any ports or substantial
 *    modifications must retain historical authorship credit in version control
 *    systems (e.g., Git), listing original author(s) appropriately and
 *    modifiers as committers or co-authors.
 *
 * 4. User Interface Attribution (Section 7(b)): Any works containing or
 *    derived from this material must maintain a visible credit or
 *    acknowledgment to the original author(s) within the application's
 *    user interface (e.g., in an "About" or "Credits" section).
 */

package app.morphe.extension.shared.patches.components;

import app.morphe.extension.shared.settings.BaseAppSettings;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import app.morphe.extension.shared.utils.Logger;
import app.morphe.extension.shared.utils.PackageUtils;
import app.morphe.extension.shared.utils.StringTrieSearch;
import app.morphe.extension.shared.utils.Utils;
import app.reseam.runtime.Export;

@SuppressWarnings("unused")
public final class LithoFilterPatch {
    /** One current element's bytes, never shared by callbacks for different conversions. */
    static class ElementBuffer {
        private static final byte[] EMPTY_BYTE_ARRAY = new byte[0];

        private Object element;
        private byte[] buffer;

        ElementBuffer(@Nullable Object element, @Nullable byte[] buffer) {
            this.element = element;
            this.buffer = buffer;
        }

        final byte[] read(java.util.function.Function<Object, byte[]> encode) {
            if (buffer == null) {
                Object current = element;
                element = null;
                buffer = EMPTY_BYTE_ARRAY;
                if (current != null) {
                    byte[] encoded = encode.apply(current);
                    if (encoded != null) buffer = encoded;
                }
            }
            return buffer;
        }
    }

    /**
     * Simple wrapper to pass the litho parameters through the prefix search,
     * computing accessibility string and buffer ascii strings lazily only when needed.
     */
    private static final class LithoFilterParameters extends ElementBuffer implements LazyBufferFilter.Buffer {
        final Object contextSource;
        final String identifier;
        final String path;
        @Nullable
        private final String accessibilityId;
        @Nullable
        private final String accessibilityText;
        private String accessibility;

        LithoFilterParameters(Object contextSource,
                              String identifier,
                              String path,
                              @Nullable String accessibilityId,
                              @Nullable String accessibilityText,
                              @Nullable Object element, @Nullable byte[] buffer) {
            super(element, buffer);
            this.contextSource = contextSource;
            this.identifier = identifier;
            this.path = path;
            this.accessibilityId = accessibilityId;
            this.accessibilityText = accessibilityText;
        }

        @Override
        public byte[] get() {
            return read(LithoBridge::encodeElement);
        }

        public String accessibility() {
            if (accessibility == null) {
                if (accessibilityText != null && !accessibilityText.isBlank()) {
                    accessibility = accessibilityId + '|' + accessibilityText;
                } else if (accessibilityId != null && !accessibilityId.isBlank()) {
                    accessibility = accessibilityId;
                } else {
                    accessibility = "";
                }
            }
            return accessibility;
        }

        @NonNull
        @Override
        public String toString() {
            byte[] logBuffer = get();
            StringBuilder builder = new StringBuilder(Math.max(100, logBuffer.length / 2));
            builder.append("ID: ");
            builder.append(identifier);
            String accessibility = accessibility();
            if (!accessibility.isEmpty()) {
                // AccessibilityId and AccessibilityText are pieces of BufferStrings.
                builder.append(" Accessibility: ");
                builder.append(accessibility);
            }
            builder.append(" Path: ");
            builder.append(path);
            if (BaseAppSettings.debugProtobuffer.getValue()) {
                builder.append(" BufferStrings: ");
                findAsciiStrings(builder, logBuffer);
            }

            return builder.toString();
        }

        /**
         * Search through a byte array for all ASCII strings.
         */
        static void findAsciiStrings(StringBuilder builder, byte[] buffer) {
            // Valid ASCII values (ignore control characters).
            final int minimumAscii = 32;  // 32 = space character
            final int maximumAscii = 126; // 127 = delete character
            final int minimumAsciiStringLength = 4; // Minimum length of an ASCII string to include.
            String delimitingCharacter = "❙"; // Non ascii character, to allow easier log filtering.

            final int length = buffer.length;
            int start = 0;
            int end = 0;
            while (end < length) {
                int value = buffer[end];
                if (value < minimumAscii || value > maximumAscii || end == length - 1) {
                    if (end - start >= minimumAsciiStringLength) {
                        for (int i = start; i < end; i++) {
                            builder.append((char) buffer[i]);
                        }
                        builder.append(delimitingCharacter);
                    }
                    start = end + 1;
                }
                end++;
            }
        }
    }

    private static final List<Filter> filters = new ArrayList<>();

    /**
     * Litho layout fixed thread pool size override.
     * <p>
     * Unpatched YouTube uses a layout fixed thread pool between 1 and 3 threads:
     * <pre>
     * 1 thread - > Device has less than 6 cores
     * 2 threads -> Device has over 6 cores and less than 6GB of memory
     * 3 threads -> Device has over 6 cores and more than 6GB of memory
     * </pre>
     *
     * Using more than 1 thread causes layout issues such as the You tab watch/playlist shelf
     * that is sometimes incorrectly hidden (Morphe is not hiding it), and seems to
     * fix a race issue if using the active navigation tab status with litho filtering.
     */
    private static final int LITHO_LAYOUT_THREAD_POOL_SIZE = 1;

    /**
     * 20.22+ cannot use the thread buffer, because frequently the buffer is not correct,
     * especially for components that are recreated such as dragging off screen then back on screen.
     * Instead, parse the identifier found near the start of the buffer and use that to
     * identify the correct buffer to use when filtering.
     */
    // This Litho runtime is shared by YouTube and YouTube Music. Referencing YouTube's
    // ExtendedUtils here initializes YouTube's Settings in Music and registers duplicate keys.
    private static final boolean EXTRACT_IDENTIFIER_FROM_BUFFER =
            PackageUtils.isVersionOrGreater("20.22.00");

    /**
     * Turns on additional logging, used for development purposes only.
     */
    public static final boolean DEBUG_EXTRACT_IDENTIFIER_FROM_BUFFER = false;

    /**
     * String suffix for components.
     * Can be any of: ".eml", ".eml-fe", ".e-b", ".eml-js", "e-js-b"
     */
    private static final String LITHO_COMPONENT_EXTENSION = ".e";
    private static final byte[] LITHO_COMPONENT_EXTENSION_BYTES = LITHO_COMPONENT_EXTENSION.getBytes(StandardCharsets.US_ASCII);


    /**
     * Because litho filtering is multi-threaded and the buffer is passed in from a different injection point,
     * the buffer is saved to a ThreadLocal so each calling thread does not interfere with other threads.
     * Used for 20.21 and lower.
     */
    private static final ThreadLocal<byte[]> bufferThreadLocal = new ThreadLocal<>();
    private static final ThreadLocal<byte[]> directBufferThreadLocal = new ThreadLocal<>();
    private static final ThreadLocal<DirectByteBufferCache> directByteBufferCacheThreadLocal = new ThreadLocal<>();

    /**
     * Retains a copied direct buffer while the same Elements FlatBuffer is used for subcomponents.
     */
    private record DirectByteBufferCache(ByteBuffer source, byte[] copy) { }

    /**
     * Identifier to protocol buffer mapping.  Only used for 20.22+.
     * Thread local is needed because filtering is multi-threaded and each thread can load
     * a different component with the same identifier.
     */
    private static final ThreadLocal<Map<String, byte[]>> identifierToBufferThread = new ThreadLocal<>();

    /**
     * Global shared buffer. Used only if the buffer is not found in the ThreadLocal.
     */
    private static final Map<String, byte[]> identifierToBufferGlobal
            = Collections.synchronizedMap(createIdentifierToBufferMap());

    private static final StringTrieSearch pathSearchTree = new StringTrieSearch();
    private static final StringTrieSearch identifierSearchTree = new StringTrieSearch();

    static {
        LithoBridge.addFilters(filters);

        for (Filter filter : filters) {
            filterUsingCallbacks(identifierSearchTree, filter,
                    filter.identifierCallbacks, Filter.FilterContentType.IDENTIFIER);
            filterUsingCallbacks(pathSearchTree, filter,
                    filter.pathCallbacks, Filter.FilterContentType.PATH);
        }

        Logger.printDebug(() -> "Using: "
                + identifierSearchTree.numberOfPatterns() + " identifier filters"
                + " (" + identifierSearchTree.getEstimatedMemorySize() + " KB), "
                + pathSearchTree.numberOfPatterns() + " path filters"
                + " (" + pathSearchTree.getEstimatedMemorySize() + " KB)");
    }

    private static void filterUsingCallbacks(StringTrieSearch pathSearchTree,
                                             Filter filter, List<StringFilterGroup> groups,
                                             Filter.FilterContentType type) {
        String filterSimpleName = filter.getClass().getSimpleName();

        for (StringFilterGroup group : groups) {
            if (!group.includeInSearch()) {
                continue;
            }

            for (String pattern : group.filters) {
                pathSearchTree.addPattern(pattern, (textSearched, matchedStartIndex,
                                                    matchedLength, callbackParameter) -> {
                            if (!group.isEnabled()) return false;

                            LithoFilterParameters parameters = (LithoFilterParameters) callbackParameter;
                            final boolean isFiltered = filter instanceof LazyBufferFilter lazyFilter
                                    ? lazyFilter.isFilteredLazy(parameters.contextSource, parameters.identifier,
                                            parameters.accessibility(), parameters.path, parameters,
                                            group, type, matchedStartIndex)
                                    : filter.isFiltered(parameters.contextSource, parameters.identifier,
                                            parameters.accessibility(), parameters.path, parameters.get(),
                                            group, type, matchedStartIndex);

                            if (isFiltered && BaseAppSettings.debug.getValue()) {
                                Logger.printDebug(() -> type == Filter.FilterContentType.IDENTIFIER
                                        ? filterSimpleName + " filtered identifier: " + parameters.identifier
                                        : filterSimpleName + " filtered path: " + parameters.path);
                            }

                            return isFiltered;
                        }
                );
            }
        }
    }

    private static Map<String, byte[]> createIdentifierToBufferMap() {
        // It's unclear how many items should be cached. This is a guess.
        return Utils.createSizeRestrictedMap(100);
    }

    /**
     * Helper function that differs from {@link Character#isDigit(char)}
     * as this only matches ascii and not unicode numbers.
     */
    private static boolean isAsciiNumber(byte character) {
        return '0' <= character && character <= '9';
    }

    private static boolean isAsciiLowerCaseLetter(byte character) {
        return 'a' <= character && character <= 'z';
    }

    /**
     * Injection point.  Called off the main thread.
     * Targets 20.22+
     */
    @Export
    public static void setProtoBuffer(byte[] buffer) {
        if (DEBUG_EXTRACT_IDENTIFIER_FROM_BUFFER) {
            StringBuilder builder = new StringBuilder();
            LithoFilterParameters.findAsciiStrings(builder, buffer);
            Logger.printDebug(() -> "New buffer: " + builder);
        }

        // The identifier always seems to start very close to the buffer start.
        // Highest identifier start index ever observed is 50, with most around 30 to 40.
        // The buffer can be very large with up to 200kb has been observed,
        // so the search is restricted to only the start.
        final int maxBufferStartIndex = 500; // 10x expected upper bound.

        // Could use Boyer-Moore-Horspool since the string is ASCII and has a limited number of
        // unique characters, but it seems to be slower since the extra overhead of checking the
        // bad character array negates any performance gain of skipping a few extra subsearches.
        int emlIndex = -1;
        final int emlStringLength = LITHO_COMPONENT_EXTENSION_BYTES.length;
        final int lastBufferIndexToCheckFrom = Math.min(maxBufferStartIndex, buffer.length - emlStringLength);
        for (int i = 0; i < lastBufferIndexToCheckFrom; i++) {
            boolean match = true;
            for (int j = 0; j < emlStringLength; j++) {
                if (buffer[i + j] != LITHO_COMPONENT_EXTENSION_BYTES[j]) {
                    match = false;
                    break;
                }
            }
            if (match) {
                emlIndex = i;
                break;
            }
        }

        if (emlIndex < 0) {
            // Buffer is not used for creating a new litho component.
            if (DEBUG_EXTRACT_IDENTIFIER_FROM_BUFFER) {
                Logger.printDebug(() -> "Could not find eml index");
            }
            return;
        }

        int startIndex = emlIndex - 1;
        while (startIndex > 0) {
            final byte character = buffer[startIndex];
            int startIndexFinal = startIndex;
            if (isAsciiLowerCaseLetter(character) || isAsciiNumber(character) || character == '_') {
                // Valid character for the first path element.
                startIndex--;
            } else {
                startIndex++;
                break;
            }
        }

        // Strip away any numbers on the start of the identifier, which can
        // be from random data in the buffer before the identifier starts.
        while (true) {
            final byte character = buffer[startIndex];
            if (isAsciiNumber(character)) {
                startIndex++;
            } else {
                break;
            }
        }

        // Find the pipe character after the identifier.
        int endIndex = -1;
        for (int i = emlIndex, length = buffer.length; i < length; i++) {
            if (buffer[i] == '|') {
                endIndex = i;
                break;
            }
        }
        if (endIndex < 0) {
            if (BaseAppSettings.debug.getValue()) {
                Logger.printException(() -> "Debug: Could not find buffer identifier");
            }
            return;
        }

        String identifier = new String(buffer, startIndex, endIndex - startIndex, StandardCharsets.US_ASCII);
        if (DEBUG_EXTRACT_IDENTIFIER_FROM_BUFFER) {
            Logger.printDebug(() -> "Found buffer for identifier: " + identifier);
        }
        identifierToBufferGlobal.put(identifier, buffer);

        Map<String, byte[]> map = identifierToBufferThread.get();
        if (map == null) {
            map = createIdentifierToBufferMap();
            identifierToBufferThread.set(map);
        }
        map.put(identifier, buffer);
    }

    /**
     * Injection point.  Called off the main thread.
     * Targets 20.21 and lower.
     */
    @Export(name = "setProtoByteBuffer")
    public static void setProtoBuffer(@Nullable ByteBuffer buffer) {
        if (buffer == null || !buffer.hasArray()) {
            // It appears the buffer can be cleared out just before the call to #filter()
            // Ignore this null value and retain the last buffer that was set.
            Logger.printDebug(() -> "Ignoring null or empty buffer: " + buffer);
        } else {
            // Set the buffer to a thread local.  The buffer will remain in memory, even after the call to #filter completes.
            // This is intentional, as it appears the buffer can be set once and then filtered multiple times.
            // The buffer will be cleared from memory after a new buffer is set by the same thread,
            // or when the calling thread eventually dies.
            bufferThreadLocal.set(buffer.array());
        }
    }

    /**
     * Injection point. Sets the buffer of the component being created, from its UPB message
     * or, for Elements backed by a FlatBuffer, its backing buffer.
     */
    @Export
    public static void setComponentBuffer(@Nullable Object element) {
        byte[] encoded = LithoBridge.encodeElement(element);
        if (encoded != null) {
            setDirectProtoBuffer(encoded);
        } else {
            setDirectProtoBuffer(LithoBridge.flatBuffer(element));
        }
    }

    public static void setDirectProtoBuffer(@Nullable byte[] buffer) {
        directBufferThreadLocal.set(buffer == null ? ElementBuffer.EMPTY_BYTE_ARRAY : buffer);
    }

    /**
     * Buffer of Elements components backed by a FlatBuffer instead of UPB.
     *
     * <p>Direct buffers cannot expose an array. Copy them once per backing buffer and reuse the
     * copy while its subcomponents are converted.</p>
     */
    public static void setDirectProtoBuffer(@Nullable ByteBuffer buffer) {
        if (buffer == null) {
            setDirectProtoBuffer(ElementBuffer.EMPTY_BYTE_ARRAY);
            return;
        }
        if (buffer.hasArray()) {
            setDirectProtoBuffer(buffer.array());
            return;
        }

        DirectByteBufferCache cache = directByteBufferCacheThreadLocal.get();
        if (cache == null || cache.source() != buffer) {
            ByteBuffer duplicate = buffer.duplicate();
            duplicate.clear();
            byte[] copy = new byte[duplicate.remaining()];
            duplicate.get(copy);
            cache = new DirectByteBufferCache(buffer, copy);
            directByteBufferCacheThreadLocal.set(cache);
        }
        setDirectProtoBuffer(cache.copy());
    }

    /** Passes the currently converting element without retaining it on the Litho worker thread. */
    @Export
    public static boolean isFilteredElement(Object context, @Nullable String accessibilityId,
                                            @Nullable String accessibilityText, @Nullable Object element) {
        if (!(context instanceof ContextInterface conversion)) return false;
        try {
            String identifier = conversion.patch_getIdentifier();
            StringBuilder path = conversion.patch_getPathBuilder();
            return identifier != null && !identifier.isEmpty() && path.length() != 0
                    && filter(identifier, accessibilityId, accessibilityText, path, context, element, null);
        } catch (Exception ex) {
            Logger.printException(() -> "isFilteredElement failure", ex);
            return false;
        }
    }

    /**
     * Injection point.
     */
    @Export
    public static boolean isFiltered(String identifier, @Nullable String accessibilityId,
                                     @Nullable String accessibilityText, StringBuilder pathBuilder,
                                     Object contextSource) {
        try {
            if (identifier.isEmpty() || pathBuilder.length() == 0) {
                return false;
            }

            byte[] buffer = directBufferThreadLocal.get();
            directBufferThreadLocal.remove();
            if (buffer == null) {
                if (EXTRACT_IDENTIFIER_FROM_BUFFER) {
                    final int pipeIndex = identifier.indexOf('|');
                    if (pipeIndex >= 0) {
                        // If the identifier contains no pipe, then it's not an ".eml" identifier
                        // and the buffer is not uniquely identified. Typically this only happens
                        // for subcomponents where buffer filtering is not used.
                        String identifierKey = identifier.substring(0, pipeIndex);

                        var map = identifierToBufferThread.get();
                        if (map != null) {
                            buffer = map.get(identifierKey);
                        }

                        if (buffer == null) {
                            // Buffer for thread local not found. Use the last buffer found from any thread.
                            buffer = identifierToBufferGlobal.get(identifierKey);

                            if (DEBUG_EXTRACT_IDENTIFIER_FROM_BUFFER && buffer == null) {
                                // No buffer is found for some components, such as
                                // shorts_lockup_cell.eml on channel profiles.
                                // For now, just ignore this and filter without a buffer.
                                if (BaseAppSettings.debug.getValue()) {
                                    Logger.printException(() -> "Debug: Could not find buffer for identifier: " + identifier);
                                }
                            }
                        }
                    }
                } else {
                    buffer = bufferThreadLocal.get();
                }
            }

            // Potentially the buffer may have been null or never set up until now.
            // Use an empty buffer so the litho id/path filters that do not use a buffer still work.
            if (buffer == null) {
                buffer = ElementBuffer.EMPTY_BYTE_ARRAY;
            }

            return filter(identifier, accessibilityId, accessibilityText, pathBuilder, contextSource, null, buffer);
        } catch (Exception ex) {
            Logger.printException(() -> "isFiltered failure", ex);
        }

        return false;
    }

    private static boolean filter(String identifier, @Nullable String accessibilityId, @Nullable String accessibilityText,
                                  StringBuilder pathBuilder, Object context,
                                  @Nullable Object element, @Nullable byte[] buffer) {
        String path = pathBuilder.toString();
        LithoFilterParameters parameters = new LithoFilterParameters(
                context, identifier, path, accessibilityId, accessibilityText, element, buffer);
        if (BaseAppSettings.debugProtobuffer.getValue()) {
            Logger.printDebug(() -> "Searching " + parameters);
        }

        // Keep filtering local to the component; changing backing lists can invalidate grid rows.
        return identifierSearchTree.matches(identifier, parameters) || pathSearchTree.matches(path, parameters);
    }

    /**
     * Injection point.
     */
    @Export
    public static int getExecutorCorePoolSize(int originalCorePoolSize) {
        if (originalCorePoolSize != LITHO_LAYOUT_THREAD_POOL_SIZE) {
            Logger.printDebug(() -> "Overriding core thread pool size from: " + originalCorePoolSize
                    + " to: " + LITHO_LAYOUT_THREAD_POOL_SIZE);
        }

        return LITHO_LAYOUT_THREAD_POOL_SIZE;
    }

    /**
     * Injection point.
     */
    @Export
    public static int getExecutorMaxThreads(int originalMaxThreads) {
        if (originalMaxThreads != LITHO_LAYOUT_THREAD_POOL_SIZE) {
            Logger.printDebug(() -> "Overriding max thread pool size from: " + originalMaxThreads
                    + " to: " + LITHO_LAYOUT_THREAD_POOL_SIZE);
        }

        return LITHO_LAYOUT_THREAD_POOL_SIZE;
    }
}
