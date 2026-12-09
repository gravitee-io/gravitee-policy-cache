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

import static org.assertj.core.api.Assertions.assertThat;

import io.gravitee.gateway.api.http.HttpHeaderNames;
import io.gravitee.gateway.api.http.HttpHeaders;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SharedCacheRulesTest {

    private static final DateTimeFormatter HTTP_DATE = DateTimeFormatter.ofPattern(
        "EEE, dd MMM yyyy HH:mm:ss 'GMT'",
        Locale.ENGLISH
    ).withZone(ZoneOffset.UTC);

    private static HttpHeaders headers(String... nameValues) {
        HttpHeaders headers = HttpHeaders.create();
        for (int i = 0; i < nameValues.length; i += 2) {
            headers.add(nameValues[i], nameValues[i + 1]);
        }
        return headers;
    }

    @Nested
    class IsStorable {

        @Test
        void should_store_a_response_without_cache_directives() {
            assertThat(SharedCacheRules.isStorable(headers(HttpHeaderNames.CONTENT_TYPE, "application/json"))).isTrue();
        }

        @Test
        void should_store_a_response_marked_public_with_a_positive_max_age() {
            assertThat(SharedCacheRules.isStorable(headers(HttpHeaderNames.CACHE_CONTROL, "public, max-age=60"))).isTrue();
        }

        @ParameterizedTest
        @ValueSource(strings = { "private", "no-store", "no-cache", "max-age=60, private", "public, NO-STORE", "private=\"Set-Cookie\"" })
        void should_not_store_a_response_marked_private_no_store_or_no_cache(String cacheControl) {
            assertThat(SharedCacheRules.isStorable(headers(HttpHeaderNames.CACHE_CONTROL, cacheControl))).isFalse();
        }

        @Test
        void should_read_every_cache_control_header_line() {
            assertThat(
                SharedCacheRules.isStorable(headers(HttpHeaderNames.CACHE_CONTROL, "max-age=60", HttpHeaderNames.CACHE_CONTROL, "no-store"))
            ).isFalse();
        }

        @ParameterizedTest
        @ValueSource(strings = { "max-age=0", "s-maxage=0", "s-maxage=0, max-age=60" })
        void should_not_store_a_response_that_is_already_stale(String cacheControl) {
            assertThat(SharedCacheRules.isStorable(headers(HttpHeaderNames.CACHE_CONTROL, cacheControl))).isFalse();
        }

        @Test
        void should_store_when_s_maxage_is_positive_even_if_max_age_is_zero() {
            assertThat(SharedCacheRules.isStorable(headers(HttpHeaderNames.CACHE_CONTROL, "max-age=0, s-maxage=60"))).isTrue();
        }

        @Test
        void should_not_store_a_response_whose_expires_is_in_the_past() {
            String past = HTTP_DATE.format(Instant.now().minus(Duration.ofHours(1)));
            assertThat(SharedCacheRules.isStorable(headers(HttpHeaderNames.EXPIRES, past))).isFalse();
        }

        @ParameterizedTest
        @ValueSource(strings = { "0", "-1", "not a date" })
        void should_not_store_a_response_whose_expires_is_invalid(String expires) {
            assertThat(SharedCacheRules.isStorable(headers(HttpHeaderNames.EXPIRES, expires))).isFalse();
        }

        @Test
        void should_store_a_response_whose_expires_is_in_the_future() {
            String future = HTTP_DATE.format(Instant.now().plus(Duration.ofHours(1)));
            assertThat(SharedCacheRules.isStorable(headers(HttpHeaderNames.EXPIRES, future))).isTrue();
        }

        @Test
        void should_let_max_age_override_a_past_expires() {
            String past = HTTP_DATE.format(Instant.now().minus(Duration.ofHours(1)));
            assertThat(
                SharedCacheRules.isStorable(headers(HttpHeaderNames.CACHE_CONTROL, "max-age=60", HttpHeaderNames.EXPIRES, past))
            ).isTrue();
        }

        @ParameterizedTest
        @ValueSource(strings = { "*", "Accept-Encoding, *" })
        void should_not_store_a_response_that_varies_on_everything(String vary) {
            assertThat(SharedCacheRules.isStorable(headers(HttpHeaderNames.VARY, vary))).isFalse();
        }

        @ParameterizedTest
        @ValueSource(strings = { "Authorization", "Cookie", "accept-encoding, cookie" })
        void should_store_a_response_that_varies_on_credentials_since_they_are_part_of_the_key(String vary) {
            assertThat(SharedCacheRules.isStorable(headers(HttpHeaderNames.VARY, vary))).isTrue();
        }
    }

    @Nested
    class IsReplayable {

        @ParameterizedTest
        @ValueSource(strings = { "Set-Cookie", "set-cookie", "SET-COOKIE", "Authentication-Info", "WWW-Authenticate", "www-authenticate" })
        void should_not_replay_headers_meant_for_one_caller(String name) {
            assertThat(SharedCacheRules.isReplayable(name)).isFalse();
        }

        @ParameterizedTest
        @ValueSource(strings = { "Content-Type", "Cache-Control", "X-Backend-Header" })
        void should_replay_other_headers(String name) {
            assertThat(SharedCacheRules.isReplayable(name)).isTrue();
        }
    }

    @Nested
    class CredentialDigest {

        @Test
        void should_have_no_digest_for_a_request_without_credentials() {
            assertThat(SharedCacheRules.credentialDigest(headers("X-Gravitee-Api-Key", "a-key"))).isEmpty();
        }

        @Test
        void should_give_the_same_digest_to_the_same_credentials() {
            assertThat(SharedCacheRules.credentialDigest(headers(HttpHeaderNames.AUTHORIZATION, "Bearer alice"))).isEqualTo(
                SharedCacheRules.credentialDigest(headers(HttpHeaderNames.AUTHORIZATION, "Bearer alice"))
            );
        }

        @Test
        void should_give_different_digests_to_different_authorization_headers() {
            assertThat(SharedCacheRules.credentialDigest(headers(HttpHeaderNames.AUTHORIZATION, "Bearer alice")))
                .isPresent()
                .isNotEqualTo(SharedCacheRules.credentialDigest(headers(HttpHeaderNames.AUTHORIZATION, "Bearer bob")));
        }

        @Test
        void should_give_different_digests_to_different_cookies() {
            assertThat(SharedCacheRules.credentialDigest(headers(HttpHeaderNames.COOKIE, "SESSION=alice")))
                .isPresent()
                .isNotEqualTo(SharedCacheRules.credentialDigest(headers(HttpHeaderNames.COOKIE, "SESSION=bob")));
        }

        @Test
        void should_not_confuse_an_authorization_header_with_a_cookie_of_the_same_value() {
            assertThat(SharedCacheRules.credentialDigest(headers(HttpHeaderNames.AUTHORIZATION, "same"))).isNotEqualTo(
                SharedCacheRules.credentialDigest(headers(HttpHeaderNames.COOKIE, "same"))
            );
        }

        @Test
        void should_not_contain_the_credential_itself() {
            assertThat(SharedCacheRules.credentialDigest(headers(HttpHeaderNames.AUTHORIZATION, "Bearer alice-secret-token")))
                .get()
                .asString()
                .doesNotContain("alice-secret-token");
        }
    }
}
