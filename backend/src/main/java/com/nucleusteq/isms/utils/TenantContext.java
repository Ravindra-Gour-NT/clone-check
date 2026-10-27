package com.nucleusteq.isms.utils;

import org.springframework.security.access.AccessDeniedException;

public final class TenantContext {

    private static final ThreadLocal<Long> ORGANIZATION_ID = new ThreadLocal<>();

    private TenantContext() {
    }

    public static void setOrganizationId(Long organizationId) {
        ORGANIZATION_ID.set(organizationId);
    }

    public static Long getOrganizationId() {
        return ORGANIZATION_ID.get();
    }

    public static Long requireOrganizationId() {
        Long organizationId = ORGANIZATION_ID.get();

        if (organizationId == null) {
            throw new AccessDeniedException("Organization context is required");
        }

        return organizationId;
    }

    public static void assertSameOrganization(Long resourceOrganizationId) {
        Long currentOrganizationId = requireOrganizationId();

        if (resourceOrganizationId == null
                || !currentOrganizationId.equals(resourceOrganizationId)) {
            throw new AccessDeniedException("Resource belongs to another organization");
        }
    }

    public static void clear() {
        ORGANIZATION_ID.remove();
    }
}