package com.areumz.devqueue.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class GoogleClientConfigTest {

    private static final String PREFIX = "spring.security.oauth2.client.registration.google.";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(GoogleClientConfig.class)
            .withPropertyValues("app.base-url=https://devqueue.test");

    @Test
    void startsWithBothValues() {
        runner.withPropertyValues(PREFIX + "client-id=id", PREFIX + "client-secret=secret")
                .run(context -> assertThat(context).hasNotFailed());
    }

    @Test
    void failsWhenTheBaseUrlEndsWithASlash() {
        runner.withPropertyValues(PREFIX + "client-id=id", PREFIX + "client-secret=secret",
                        "app.base-url=https://devqueue.test/")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).rootCause().hasMessageContaining("app.base-url");
                });
    }

    @Test
    void failsWhenAValueIsMissing() {
        runner.withPropertyValues(PREFIX + "client-id=id")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void failsWhenAValueIsBlank() {
        runner.withPropertyValues(PREFIX + "client-id=id", PREFIX + "client-secret=")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void failsWhenAPlaceholderWasNotResolved() {
        runner.withPropertyValues(PREFIX + "client-id=${NOT_SET_ANYWHERE}", PREFIX + "client-secret=secret")
                .run(context -> assertThat(context).hasFailed());
    }
}
