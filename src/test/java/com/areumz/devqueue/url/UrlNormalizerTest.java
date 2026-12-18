package com.areumz.devqueue.url;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.areumz.devqueue.exception.InvalidUrlException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class UrlNormalizerTest {

    @ParameterizedTest
    @CsvSource(delimiterString = " -> ", textBlock = """
            https://Example.COM/Path -> example.com/Path
            http://www.example.com/a -> example.com/a
            https://example.com/a -> example.com/a
            https://example.com/a/ -> example.com/a
            https://example.com/ -> example.com
            https://example.com -> example.com
            https://example.com/a#section -> example.com/a
            https://example.com/a?utm_source=x&utm_medium=y&id=3 -> example.com/a?id=3
            https://example.com/a?b=2&a=1 -> example.com/a?a=1&b=2
            https://example.com/a?fbclid=1&gclid=2&ref=3 -> example.com/a
            https://example.com/a?UTM_Source=x -> example.com/a
            https://example.com/a?a=2&a=1 -> example.com/a?a=2&a=1
            https://example.com/a?a=1&&b=2 -> example.com/a?a=1&b=2
            https://example.com/a?x -> example.com/a?x
            https://example.com:443/a -> example.com/a
            http://example.com:80/a -> example.com/a
            https://example.com:8443/a -> example.com:8443/a
            https://example.com/%ED%95%9C%EA%B8%80 -> example.com/한글
            https://example.com/%ed%95%9c%2f%ea%b8%80 -> example.com/한%2F글
            https://example.com/%ff%fe -> example.com/%FF%FE
            https://youtu.be/abc123?si=XYZ -> youtube.com/watch?v=abc123
            https://youtu.be/abc123?t=30 -> youtube.com/watch?t=30&v=abc123
            https://www.youtube.com/watch?v=abc123&utm_source=x -> youtube.com/watch?v=abc123
            """)
    void normalizes(String url, String key) {
        assertThat(UrlNormalizer.normalize(url)).isEqualTo(key);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "http://example.com/a", "https://www.example.com/a/",
        "https://EXAMPLE.com/a?utm_campaign=z", "https://example.com:443/a#top"
    })
    void sameKeyForSchemeWwwSlashAndTrackingVariants(String url) {
        assertThat(UrlNormalizer.normalize(url)).isEqualTo("example.com/a");
    }

    @ParameterizedTest
    @CsvSource(delimiterString = " -> ", textBlock = """
            https://a.com/한글 -> https://a.com/%ED%95%9C%EA%B8%80
            https://a.com/s?q=한글 -> https://a.com/s?q=%ED%95%9C%EA%B8%80
            https://a.com/한글 -> https://a.com/%ed%95%9c%ea%b8%80
            https://a.com/s?q=한글 -> https://a.com/s?q=%ed%95%9c%ea%b8%80
            https://a.com/a%2fb -> https://a.com/a%2Fb
            https://a.com/s?q=a%26b -> https://a.com/s?q=a%26b
            """)
    void rawAndPercentEncodedKoreanGiveSameKey(String raw, String encoded) {
        assertThat(UrlNormalizer.normalize(raw)).isEqualTo(UrlNormalizer.normalize(encoded));
    }

    @Test
    void escapedSlashIsNotASeparator() {
        assertThat(UrlNormalizer.normalize("https://a.com/a%2Fb"))
                .isNotEqualTo(UrlNormalizer.normalize("https://a.com/a/b"));
    }

    @Test
    void accepts200CharacterKoreanPath() {
        String path = "한".repeat(200);
        assertThat(UrlNormalizer.normalize("https://a.com/" + path)).isEqualTo("a.com/" + path);
    }

    @Test
    void pathCaseIsKept() {
        assertThat(UrlNormalizer.normalize("https://example.com/A"))
                .isNotEqualTo(UrlNormalizer.normalize("https://example.com/a"));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"ftp://x.com", "javascript:alert(1)", "https://", "not a url", "",
        "https://www./a", "https://www."})
    void rejectsInvalid(String url) {
        assertThatThrownBy(() -> UrlNormalizer.normalize(url)).isInstanceOf(InvalidUrlException.class);
    }

    @Test
    void rejectsKeyLongerThanLimit() {
        String prefix = "example.com/";
        String max = "a".repeat(UrlNormalizer.MAX_KEY_LENGTH - prefix.length());
        assertThat(UrlNormalizer.normalize("https://" + prefix + max)).hasSize(512);
        assertThatThrownBy(() -> UrlNormalizer.normalize("https://" + prefix + max + "a"))
                .isInstanceOf(InvalidUrlException.class);
    }

    @Test
    void hostIsTheKeyHostPart() {
        assertThat(UrlNormalizer.host("https://www.toss.tech/a?x=1")).isEqualTo("toss.tech");
        assertThat(UrlNormalizer.host("https://youtu.be/a")).isEqualTo("youtube.com");
        assertThat(UrlNormalizer.host("https://example.com:8443/a")).isEqualTo("example.com:8443");
    }
}
