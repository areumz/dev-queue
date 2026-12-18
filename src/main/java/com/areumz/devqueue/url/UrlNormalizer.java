package com.areumz.devqueue.url;

import com.areumz.devqueue.exception.InvalidUrlException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** URL을 중복 판별용 키로 바꾼다. */
public final class UrlNormalizer {
    public static final int MAX_KEY_LENGTH = 512;

    private static final Set<String> TRACKING_PARAMS = Set.of("fbclid", "gclid", "ref", "si");
    private static final String TRACKING_PREFIX = "utm_";
    // ASCII escape 하나, 또는 이어진 비ASCII escape들
    private static final Pattern ESCAPE_RUN = Pattern.compile("%[0-7]\\p{XDigit}|(?:%[89A-Fa-f]\\p{XDigit})+");
    private static final int HTTP_PORT = 80;
    private static final int HTTPS_PORT = 443;

    private UrlNormalizer() {
    }

    public static String normalize(String url) {
        URI uri = parse(url);
        String scheme = uri.getScheme();
        boolean https = "https".equalsIgnoreCase(scheme);
        if (!(https || "http".equalsIgnoreCase(scheme)) || uri.getHost() == null) {
            throw new InvalidUrlException();
        }

        String host = uri.getHost().toLowerCase(Locale.ROOT);
        if (host.startsWith("www.")) {
            host = host.substring("www.".length());
        }
        if (host.isEmpty()) {
            throw new InvalidUrlException();
        }
        // 디코딩하면 %26, %2F 등이 구분자로 변하므로 raw 값을 쓴다
        String path = canonicalEscapes(uri.getRawPath());
        List<String> params = new ArrayList<>();
        if (uri.getRawQuery() != null) {
            for (String param : canonicalEscapes(uri.getRawQuery()).split("&")) {
                if (!param.isEmpty() && !isTracking(name(param))) {
                    params.add(param);
                }
            }
        }
        if ("youtu.be".equals(host) && path.length() > 1 && path.charAt(1) != '/') {
            host = "youtube.com";
            params.add("v=" + path.substring(1).split("/", 2)[0]);
            path = "/watch";
        }
        // List.sort는 안정 정렬이라 같은 이름은 원래 순서가 남는다
        params.sort(Comparator.comparing(UrlNormalizer::name));

        int end = path.length();
        while (end > 0 && path.charAt(end - 1) == '/') {
            end--;
        }
        int port = uri.getPort();
        StringBuilder key = new StringBuilder(host);
        if (port != -1 && port != (https ? HTTPS_PORT : HTTP_PORT)) {
            key.append(':').append(port);
        }
        key.append(path, 0, end);
        if (!params.isEmpty()) {
            key.append('?').append(String.join("&", params));
        }
        if (key.length() > MAX_KEY_LENGTH) {
            throw new InvalidUrlException();
        }
        return key.toString();
    }

    /** 키의 호스트 부분(포트 포함). 화면 표시용. */
    public static String host(String url) {
        return normalize(url).split("[/?]", 2)[0];
    }

    private static URI parse(String url) {
        if (url == null) {
            throw new InvalidUrlException();
        }
        try {
            return new URI(url);
        } catch (URISyntaxException e) {
            throw new InvalidUrlException();
        }
    }

    // 인코딩하면 한글 한 자가 9자라 512를 넘기므로 비ASCII 쪽을 디코딩해 맞춘다. ASCII escape는 구분자일 수 있어 풀지 않는다
    private static String canonicalEscapes(String raw) {
        return ESCAPE_RUN.matcher(raw).replaceAll(match -> {
            String run = match.group();
            String upper = run.toUpperCase(Locale.ROOT);
            if (run.charAt(1) < '8') {
                return upper;
            }
            byte[] bytes = HexFormat.of().parseHex(run.replace("%", ""));
            try {
                String decoded = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
                return Matcher.quoteReplacement(decoded);
            } catch (CharacterCodingException e) {
                return upper;
            }
        });
    }

    private static String name(String param) {
        int eq = param.indexOf('=');
        return eq < 0 ? param : param.substring(0, eq);
    }

    private static boolean isTracking(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.startsWith(TRACKING_PREFIX) || TRACKING_PARAMS.contains(lower);
    }
}
