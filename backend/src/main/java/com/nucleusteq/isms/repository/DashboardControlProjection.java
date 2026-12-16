package com.nucleusteq.isms.repository;

public interface DashboardControlProjection {
    Long getControlId();

    String getControlCode();

    Boolean getIsActive();

    Long getPolicyId();

    Long getFamilyId();

    Long getCriteriaId();
}
