/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/4316
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 * Modified by lavinhoque33, 2026-12-03.
 */

package app.morphe.extension.shared.patches;

import androidx.annotation.Nullable;

import app.reseam.runtime.Export;

/**
 * Added to the media request class of the app, whose fields are obfuscated.
 * Native code makes these requests, and the app starts them in Java.
 */
@Export
public interface MediaHttpRequest {
    // Methods are added during patching.
    @Nullable
    String patch_getUrl();

    @Nullable
    byte[] patch_getBody();

    /**
     * @return A copy of this request with another body and unchanged headers.
     */
    MediaHttpRequest patch_withBody(byte[] body);
}
