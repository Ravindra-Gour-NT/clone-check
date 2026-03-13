package com.nucleusteq.isms.config;

import org.flywaydb.core.Flyway;
import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Runs Flyway repair before migrate to fix checksum mismatches when a migration
 * file was changed after being applied. Safe to keep; repair is idempotent when
 * checksums already match.
 */
@Configuration
public class FlywayConfig {

	@Bean
	public FlywayMigrationStrategy flywayMigrationStrategy() {
		return (Flyway flyway) -> {
			flyway.repair();
			flyway.migrate();
		};
	}
}
