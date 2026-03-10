package fit.hutech.giuaky_buithanhthien_3028.utils;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

@Component
public class LandingApiAccessEvaluator {
    private final List<String> allowedOrigins;

    public LandingApiAccessEvaluator(
            @Value("${app.security.allowed-origins:http://localhost:8080}") String allowedOrigins) {
        this.allowedOrigins = Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(value -> !value.isBlank())
                .map(this::normalizeOrigin)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
    }

    public boolean isAllowed(HttpServletRequest request) {
        String secFetchSite = valueOrEmpty(request.getHeader("Sec-Fetch-Site"));
        if ("same-origin".equalsIgnoreCase(secFetchSite)) {
            return true;
        }

        String origin = normalizeOrigin(request.getHeader("Origin"));
        if (origin != null && allowedOrigins.contains(origin)) {
            return true;
        }

        String referer = valueOrEmpty(request.getHeader("Referer"));
        if (!referer.isBlank()) {
            String refererOrigin = extractOrigin(referer);
            if (refererOrigin != null && allowedOrigins.contains(refererOrigin)) {
                return true;
            }
        }

        return false;
    }

    private String extractOrigin(String url) {
        try {
            URI uri = URI.create(url);
            if (uri.getScheme() == null || uri.getHost() == null) {
                return null;
            }
            int port = uri.getPort();
            String authority = port > 0 ? uri.getHost() + ":" + port : uri.getHost();
            return (uri.getScheme() + "://" + authority).toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private String normalizeOrigin(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if ("null".equalsIgnoreCase(trimmed)) {
            return null;
        }
        return extractOrigin(trimmed);
    }

    private String valueOrEmpty(String value) {
        return value == null ? "" : value.trim();
    }
}
