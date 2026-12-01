package com.keglevich.maintenanceassistant.provider;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.HttpMessageConversionException;
import org.springframework.web.client.RestClientException;

/**
 * The shared reading of a failed provider call. The clients' own tests drive both helpers through a
 * stubbed provider, including the HTML gateway page that arrives as UnknownContentTypeException.
 */
class ProviderResponsesTest {

    @Test
    @DisplayName("a body that could not be converted counts as an answer that arrived")
    void conversionFailureIsUnreadable() {
        RestClientException e = new RestClientException("Error while extracting response",
                new HttpMessageConversionException("not JSON"));

        assertThat(ProviderResponses.isUnreadable(e)).isTrue();
    }

    @Test
    @DisplayName("a failure with no answer behind it is not unreadable, so it may be retried")
    void transportFailureIsNotUnreadable() {
        assertThat(ProviderResponses.isUnreadable(new RestClientException("I/O error"))).isFalse();
    }

    @Test
    @DisplayName("a null or blank body is named rather than passed on empty")
    void missingBodyIsNamed() {
        assertThat(ProviderResponses.firstLine(null)).isEqualTo("(no body)");
        assertThat(ProviderResponses.firstLine("  \n ")).isEqualTo("(no body)");
    }

    @Test
    @DisplayName("only the first line of the body is kept, trimmed")
    void keepsTheFirstLine() {
        assertThat(ProviderResponses.firstLine("  {\"error\":\"bad key\"}\nsecond line"))
                .isEqualTo("{\"error\":\"bad key\"}");
    }

    @Test
    @DisplayName("a first line past 300 characters is cut and marked")
    void cutsALongLine() {
        String line = ProviderResponses.firstLine("x".repeat(400));

        assertThat(line).hasSize(301).endsWith("…");
    }
}
