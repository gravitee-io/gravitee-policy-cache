/*
 * Copyright © 2015 The Gravitee team (http://gravitee.io)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.gravitee.policy.cache.util;

import io.gravitee.gateway.api.http.HttpHeaderNames;
import io.gravitee.gateway.api.http.HttpHeaders;
import io.gravitee.policy.cache.CacheControl;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * What a cache shared by every caller of an API may store, replay and key on.
 */
public final class SharedCacheRules {

    private static final Set<String> PER_CALLER_HEADERS = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

    static {
        PER_CALLER_HEADERS.addAll(List.of(HttpHeaderNames.SET_COOKIE, "Authentication-Info", HttpHeaderNames.WWW_AUTHENTICATE));
    }

    private SharedCacheRules() {}

    /**
     * Whether the backend allows a shared cache to keep this response: not marked private, no-store or no-cache,
     * not varying on everything, and not already stale.
     */
    public static boolean isStorable(HttpHeaders responseHeaders) {
        CacheControl cacheControl;
        try {
            cacheControl = CacheControlUtil.parseCacheControl(valuesOf(responseHeaders, HttpHeaderNames.CACHE_CONTROL));
        } catch (NumberFormatException e) {
            return false;
        }

        if (cacheControl != null && (cacheControl.isPrivate() || cacheControl.isNoStore() || cacheControl.isNoCache())) {
            return false;
        }

        if (
            valuesOf(responseHeaders, HttpHeaderNames.VARY)
                .stream()
                .flatMap(vary -> Arrays.stream(vary.split(",")))
                .map(String::trim)
                .anyMatch("*"::equals)
        ) {
            return false;
        }

        return isFresh(cacheControl, responseHeaders.getFirst(HttpHeaderNames.EXPIRES));
    }

    /**
     * Whether a stored response header may be sent to a caller other than the one whose request filled the cache.
     */
    public static boolean isReplayable(String headerName) {
        return !PER_CALLER_HEADERS.contains(headerName);
    }

    /**
     * A digest of the request's Authorization and Cookie headers, to keep the entries of different callers apart.
     * Empty when the request carries neither, so that the key of an anonymous request does not change.
     */
    public static Optional<String> credentialDigest(HttpHeaders requestHeaders) {
        List<String> authorizations = valuesOf(requestHeaders, HttpHeaderNames.AUTHORIZATION);
        List<String> cookies = valuesOf(requestHeaders, HttpHeaderNames.COOKIE);
        if (authorizations.isEmpty() && cookies.isEmpty()) {
            return Optional.empty();
        }

        MessageDigest digest = sha256();
        authorizations.forEach(value -> update(digest, "authorization", value));
        cookies.forEach(value -> update(digest, "cookie", value));
        return Optional.of(HexFormat.of().formatHex(digest.digest()));
    }

    private static boolean isFresh(CacheControl cacheControl, String expires) {
        if (cacheControl != null && cacheControl.getSMaxAge() != -1) {
            return cacheControl.getSMaxAge() > 0;
        }
        if (cacheControl != null && cacheControl.getMaxAge() != -1) {
            return cacheControl.getMaxAge() > 0;
        }
        if (expires != null) {
            // An Expires that cannot be parsed, such as "0", means already expired (RFC 9111, section 5.3).
            Instant expiresAt = ExpiresUtil.parseExpires(expires);
            return expiresAt != null && expiresAt.isAfter(Instant.now());
        }
        return true;
    }

    private static List<String> valuesOf(HttpHeaders headers, String name) {
        List<String> values = headers.getAll(name);
        return values == null ? List.of() : values;
    }

    private static void update(MessageDigest digest, String name, String value) {
        // The name and the separator keep "Authorization: x" and "Cookie: x" from hashing alike.
        digest.update((name + ':' + value + '\n').getBytes(StandardCharsets.UTF_8));
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required of every Java platform", e);
        }
    }
}
