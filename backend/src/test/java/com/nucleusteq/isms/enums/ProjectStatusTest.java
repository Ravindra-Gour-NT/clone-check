package com.nucleusteq.isms.enums;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ProjectStatusTest {

    @Test
    void fromStoredValueNormalizesLegacyAndUnknownStatusesToInactive() {
        assertEquals(ProjectStatus.ACTIVE, ProjectStatus.fromStoredValue("ACTIVE"));
        assertEquals(ProjectStatus.INACTIVE, ProjectStatus.fromStoredValue("ARCHIVED"));
        assertEquals(ProjectStatus.INACTIVE, ProjectStatus.fromStoredValue("SUSPENDED"));
        assertEquals(ProjectStatus.INACTIVE, ProjectStatus.fromStoredValue(null));
    }
}
