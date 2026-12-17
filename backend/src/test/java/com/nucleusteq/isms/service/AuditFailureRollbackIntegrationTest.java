package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.template.ProjectTemplateRequest;
import com.nucleusteq.isms.exceptionhandler.AuditLogWriteException;
import com.nucleusteq.isms.repository.AuditLogRepository;
import com.nucleusteq.isms.repository.ProjectTemplateRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({AuditService.class, ProjectTemplateService.class})
@EnabledIfEnvironmentVariable(named = "AUDIT_TEST_DB_URL", matches = ".+")
class AuditFailureRollbackIntegrationTest {

    @Autowired
    private ProjectTemplateService projectTemplateService;

    @Autowired
    private ProjectTemplateRepository projectTemplateRepository;

    @MockBean
    private ControlsLibraryService controlsLibraryService;

    @MockBean
    private AuditLogRepository auditLogRepository;

    @DynamicPropertySource
    static void configureDedicatedPostgres(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> requiredTestDbSetting("AUDIT_TEST_DB_URL"));
        registry.add("spring.datasource.username",
                () -> requiredTestDbSetting("AUDIT_TEST_DB_USERNAME"));
        registry.add("spring.datasource.password",
                () -> requiredTestDbSetting("AUDIT_TEST_DB_PASSWORD"));
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add("spring.flyway.enabled", () -> "true");
    }

    private static String requiredTestDbSetting(String name) {
        String value = System.getenv(name);
        if (value == null) {
            throw new IllegalStateException(name + " must point to a dedicated test database");
        }
        return value;
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void auditInsertFailureRollsBackProjectTemplateCreation() {
        String templateName = "audit-rollback-" + System.nanoTime();
        ProjectTemplateRequest request = ProjectTemplateRequest.builder()
                .name(templateName)
                .framework("SOC2")
                .version("1.0")
                .description("Audit rollback test template")
                .controlLibraryIds(null)
                .build();
        doThrow(new DataIntegrityViolationException("forced audit insert failure"))
                .when(auditLogRepository).saveAndFlush(any());

        assertThrows(AuditLogWriteException.class,
                () -> projectTemplateService.create(request));

        assertFalse(projectTemplateRepository.existsByName(templateName));
    }
}
