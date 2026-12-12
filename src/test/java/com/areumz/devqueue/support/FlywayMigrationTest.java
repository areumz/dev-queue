package com.areumz.devqueue.support;

import static org.assertj.core.api.Assertions.assertThat;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@IntegrationTest
class FlywayMigrationTest {

    @Autowired
    Flyway flyway;

    @Test
    void v1IsApplied() {
        assertThat(flyway.info().applied())
                .extracting((MigrationInfo m) -> m.getVersion().getVersion())
                .contains("1");
    }

    @Test
    void noMigrationIsPending() {
        assertThat(flyway.info().pending()).isEmpty();
    }
}
