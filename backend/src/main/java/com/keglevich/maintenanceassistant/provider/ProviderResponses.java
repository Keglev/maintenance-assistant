package com.keglevich.maintenanceassistant.provider;

import org.springframework.http.converter.HttpMessageConversionException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.UnknownContentTypeException;

/**
 * How the embedding and chat clients read a failed provider call: whether an answer arrived but
 * could not be read, and what part of an error body goes into a failure message.
 *
 * <p>Both clients use the same OpenAI-compatible HTTP API through Spring's {@code RestClient}, so
 * the reading is the same; how each client retries, counts and reports a failure stays with the
 * client.
 */
public final class ProviderResponses {

    private static final int MAX_LINE = 300;

    private ProviderResponses() {
    }

    /**
     * Whether the provider answered but the body could not be read. Such a call was served and paid
     * for, so the caller counts it and does not retry it; only a call with no answer at all (connect
     * refused, read timeout, reset) is worth another attempt.
     *
     * <p>Needed because Spring's {@code RestClient} wraps a failure to read the body in a plain
     * {@code RestClientException} ("Error while extracting response for type ..."), which otherwise
     * lands beside a connection reset. Measured on 2026-08-21 against a stubbed provider: a body that
     * is not JSON and JSON of the wrong shape both arrive with an {@code HttpMessageNotReadableException}
     * cause; a body that is not JSON at all, such as an HTML gateway page, arrives as
     * {@code UnknownContentTypeException}. Matched by type, not by message text, so a reworded Spring
     * message cannot turn this off. {@code HttpMessageNotReadableException} is an
     * {@code HttpMessageConversionException}, which is why the cause check is the narrow one.
     */
    public static boolean isUnreadable(RestClientException e) {
        return e instanceof UnknownContentTypeException
                || e.getCause() instanceof HttpMessageConversionException;
    }

    /**
     * The first line of an error body, at most 300 characters, for a failure message and the log.
     * Never throws: it runs while an exception message or a failure_reason is being built, the worst
     * place to fail.
     *
     * @return {@code (no body)} for a null or blank body
     */
    public static String firstLine(String body) {
        if (body == null || body.isBlank()) {
            return "(no body)";
        }
        String trimmed = body.strip();
        int newline = trimmed.indexOf('\n');
        String line = newline < 0 ? trimmed : trimmed.substring(0, newline);
        return line.length() > MAX_LINE ? line.substring(0, MAX_LINE) + "…" : line;
    }
}
