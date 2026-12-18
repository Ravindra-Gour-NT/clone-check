package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.ControlDepartmentAssignmentDto;
import com.nucleusteq.isms.enums.UserRoleType;
import com.nucleusteq.isms.model.*;
import com.nucleusteq.isms.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Resolves catalog visibility from the authenticated user's organization and role assignments.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OrganizationCatalogScopeService {

    private final AuthorizationService authorizationService;
    private final ProjectControlRepository projectControlRepository;
    private final PolicyRepository policyRepository;
    private final ControlRepository controlRepository;
    private final TrustServicesCriteriaRepository criteriaRepository;
    private final ControlFamiliesRepository controlFamiliesRepository;
    private final ControlsLibraryRepository controlsLibraryRepository;

    public void requireCatalogRole() {
        authorizationService.validateAnyRole(
                UserRoleType.PORTAL_ADMIN,
                UserRoleType.ORG_ADMIN,
                UserRoleType.DEPT_HEAD
        );
    }

    public boolean isPortalAdmin() {
        return authorizationService.getCurrentContext().hasRole(UserRoleType.PORTAL_ADMIN);
    }

    public boolean isOrganizationAdmin() {
        return authorizationService.getCurrentContext().hasRole(UserRoleType.ORG_ADMIN);
    }

    public boolean isDepartmentHead() {
        return authorizationService.getCurrentContext().hasRole(UserRoleType.DEPT_HEAD);
    }

    public boolean isDepartmentHeadOnly() {
        return isDepartmentHead() && !isOrganizationAdmin() && !isPortalAdmin();
    }

    public void requirePortalAdmin() {
        authorizationService.validateRole(UserRoleType.PORTAL_ADMIN);
    }

    public Long currentOrganizationId() {
        return authorizationService.getCurrentContext().getOrganizationId();
    }

    public Long currentUserId() {
        return authorizationService.getCurrentUserId();
    }

    public Set<Long> currentDepartmentIds() {
        Set<Long> ids = authorizationService.getCurrentContext().getDepartmentIds();
        return ids == null ? Set.of() : Set.copyOf(ids);
    }

    private List<ProjectControl> assignedProjectControls() {
        if (isPortalAdmin()) {
            return List.of();
        }
        Long organizationId = currentOrganizationId();
        if (organizationId == null) {
            return List.of();
        }
        if (isDepartmentHeadOnly()) {
            Set<Long> departmentIds =
                    authorizationService.getCurrentContext().getDepartmentIds();
            if (departmentIds == null || departmentIds.isEmpty()) {
                return List.of();
            }
            return projectControlRepository.findCatalogScopeForDepartments(
                    organizationId, departmentIds);
        }
        return projectControlRepository.findCatalogScopeForOrganization(organizationId);
    }

    private List<Policy> customPolicies() {
        if (isPortalAdmin() || currentOrganizationId() == null) {
            return List.of();
        }
        List<Policy> policies =
                policyRepository.findByOrganization_Id(currentOrganizationId());
        if (isDepartmentHeadOnly()) {
            Long userId = currentUserId();
            return policies.stream()
                    .filter(policy -> policy.getCreatedBy() != null
                            && userId.equals(policy.getCreatedBy().getUserId()))
                    .toList();
        }
        return policies;
    }

    private Set<Long> customPolicyIds() {
        if (isDepartmentHeadOnly()) {
            return Set.of();
        }
        Set<Long> ids = new LinkedHashSet<>();
        customPolicies().forEach(policy -> ids.add(policy.getPolicyId()));
        return ids;
    }

    private Set<Long> visiblePolicyIds() {
        return visiblePolicyIds(assignedProjectControls(), customPolicyIds());
    }

    private Set<Long> visiblePolicyIds(List<ProjectControl> assignedControls) {
        return visiblePolicyIds(assignedControls, customPolicyIds());
    }

    private Set<Long> visiblePolicyIds(
            List<ProjectControl> assignedControls,
            Set<Long> customPolicyIds
    ) {
        Set<Long> ids = new LinkedHashSet<>(customPolicyIds);
        Set<String> assignedControlCodes = new LinkedHashSet<>();
        for (ProjectControl projectControl : assignedControls) {
            assignedControlCodes.add(projectControl.getControlLibrary().getCode());
            Policy policy = projectControl.getPolicy() != null
                    ? projectControl.getPolicy()
                    : projectControl.getControlLibrary().getPolicy();
            if (policy != null) {
                ids.add(policy.getPolicyId());
            }
        }
        if (!assignedControlCodes.isEmpty()) {
            controlRepository.findByControlCodesWithAssociations(assignedControlCodes)
                    .stream()
                    .filter(control -> !Boolean.TRUE.equals(control.getIsDeleted()))
                    .filter(control -> control.getDepartmentScopes() == null
                            || control.getDepartmentScopes().isEmpty())
                    .map(Control::getPolicy)
                    .filter(java.util.Objects::nonNull)
                    .map(Policy::getPolicyId)
                    .forEach(ids::add);
        }
        if (isDepartmentHeadOnly() && !currentDepartmentIds().isEmpty()) {
            controlRepository.findByDepartmentScopesWithAssociations(currentDepartmentIds())
                    .stream()
                    .map(Control::getPolicy)
                    .filter(java.util.Objects::nonNull)
                    .map(Policy::getPolicyId)
                    .forEach(ids::add);
        }
        return ids;
    }

    /** Loads only the scalar fields needed to build role-scoped dashboard metrics. */
    public VisibleDashboardCatalog visibleDashboardCatalog() {
        long startedAt = System.nanoTime();
        requireCatalogRole();
        if (isPortalAdmin()) {
            List<DashboardControlProjection> controls =
                    controlRepository.findPortalDashboardRows();
            long controlsLoadedAt = System.nanoTime();
            long policyCount = policyRepository.countPortalDashboardPolicies();
            long policiesCountedAt = System.nanoTime();
            List<DashboardCatalogProjection> criteria =
                    criteriaRepository.findPortalDashboardEntries();
            List<DashboardCatalogProjection> families =
                    controlFamiliesRepository.findPortalDashboardEntries();
            long catalogLoadedAt = System.nanoTime();
            log.info(
                    "Dashboard scope timings role=PORTAL_ADMIN controls={}ms policyCount={}ms catalog={}ms total={}ms",
                    elapsedMillis(startedAt, controlsLoadedAt),
                    elapsedMillis(controlsLoadedAt, policiesCountedAt),
                    elapsedMillis(policiesCountedAt, catalogLoadedAt),
                    elapsedMillis(startedAt, catalogLoadedAt)
            );
            return new VisibleDashboardCatalog(controls, policyCount, criteria, families);
        }

        Long organizationId = currentOrganizationId();
        Set<Long> customIds = isDepartmentHeadOnly() || organizationId == null
                ? Set.of()
                : new LinkedHashSet<>(
                        policyRepository.findDashboardPolicyIdsByOrganizationId(organizationId));
        long policiesLoadedAt = System.nanoTime();
        Set<String> controlCodes = new LinkedHashSet<>();
        Set<Long> policyIds = new LinkedHashSet<>(customIds);
        if (organizationId != null) {
            List<ProjectControlCatalogProjection> assignedControls =
                    isDepartmentHeadOnly()
                            ? currentDepartmentIds().isEmpty()
                                ? List.of()
                                : projectControlRepository.findDashboardCatalogScopeForDepartments(
                                        organizationId, currentDepartmentIds())
                            : projectControlRepository.findDashboardCatalogScopeForOrganization(
                                    organizationId);
            for (ProjectControlCatalogProjection assigned : assignedControls) {
                if (assigned.getControlCode() != null) {
                    controlCodes.add(assigned.getControlCode());
                }
                if (assigned.getPolicyId() != null) {
                    policyIds.add(assigned.getPolicyId());
                }
            }
        }
        long assignmentsLoadedAt = System.nanoTime();
        Set<Long> departmentIds = currentDepartmentIds();

        Map<Long, DashboardControlProjection> controls = new LinkedHashMap<>();
        if (!customIds.isEmpty()) {
            addDashboardControls(
                    controls, controlRepository.findDashboardRowsByPolicyIds(customIds));
        }
        if (!controlCodes.isEmpty()) {
            addDashboardControls(
                    controls, controlRepository.findDashboardRowsByOrganizationAndControlCodes(
                            organizationId, controlCodes));
        }
        if (isDepartmentHeadOnly() && !departmentIds.isEmpty()) {
            addDashboardControls(
                    controls, controlRepository.findDashboardRowsByDepartmentIds(departmentIds));
        }
        controls.values().stream()
                .map(DashboardControlProjection::getPolicyId)
                .filter(java.util.Objects::nonNull)
                .forEach(policyIds::add);
        if (isOrganizationAdmin() && organizationId != null && !policyIds.isEmpty()) {
            addDashboardControls(
                    controls,
                    controlRepository.findOrganizationDashboardRows(organizationId, policyIds));
        }
        long controlsLoadedAt = System.nanoTime();

        Set<Long> controlCriteriaIds = new LinkedHashSet<>();
        Set<Long> controlFamilyIds = new LinkedHashSet<>();
        controls.values().forEach(control -> {
            if (control.getCriteriaId() != null) {
                controlCriteriaIds.add(control.getCriteriaId());
            }
            if (control.getFamilyId() != null) {
                controlFamilyIds.add(control.getFamilyId());
            }
        });

        List<DashboardCatalogProjection> criteria = dashboardCriteria(
                controlCriteriaIds, customIds, policyIds);
        List<DashboardCatalogProjection> families = dashboardFamilies(
                controlFamilyIds, customIds, policyIds);
        long catalogLoadedAt = System.nanoTime();
        long policyCount = policyIds.isEmpty()
                ? 0
                : policyRepository.countByPolicyIdIn(policyIds);
        long finishedAt = System.nanoTime();
        log.info(
                "Dashboard scope timings role={} policies={}ms assignments={}ms controls={}ms catalog={}ms policyCount={}ms total={}ms",
                isDepartmentHeadOnly() ? "DEPT_HEAD" : "ORG_ADMIN",
                elapsedMillis(startedAt, policiesLoadedAt),
                elapsedMillis(policiesLoadedAt, assignmentsLoadedAt),
                elapsedMillis(assignmentsLoadedAt, controlsLoadedAt),
                elapsedMillis(controlsLoadedAt, catalogLoadedAt),
                elapsedMillis(catalogLoadedAt, finishedAt),
                elapsedMillis(startedAt, finishedAt)
        );

        return new VisibleDashboardCatalog(
                new ArrayList<>(controls.values()), policyCount, criteria, families);
    }

    private long elapsedMillis(long start, long end) {
        return (end - start) / 1_000_000;
    }

    private void addDashboardControls(
            Map<Long, DashboardControlProjection> controls,
            List<DashboardControlProjection> rows
    ) {
        rows.forEach(row -> controls.put(row.getControlId(), row));
    }

    private List<DashboardCatalogProjection> dashboardCriteria(
            Set<Long> controlCriteriaIds,
            Set<Long> customPolicyIds,
            Set<Long> visiblePolicyIds
    ) {
        Map<Long, DashboardCatalogProjection> criteria = new LinkedHashMap<>();
        if (!controlCriteriaIds.isEmpty()) {
            criteriaRepository.findDashboardEntriesByIds(controlCriteriaIds)
                    .forEach(row -> criteria.put(row.getId(), row));
        }
        if (!customPolicyIds.isEmpty()) {
            criteriaRepository.findDashboardEntriesByPolicyIds(customPolicyIds).stream()
                    .filter(this::isDashboardCatalogCreatorVisible)
                    .forEach(row -> criteria.put(row.getId(), row));
        }
        if (isDepartmentHeadOnly() && !visiblePolicyIds.isEmpty()) {
            criteriaRepository.findDashboardEntriesByPolicyIds(visiblePolicyIds).stream()
                    .filter(row -> java.util.Objects.equals(
                            currentUserId(), row.getCreatedByUserId()))
                    .forEach(row -> criteria.put(row.getId(), row));
        }
        return new ArrayList<>(criteria.values());
    }

    private List<DashboardCatalogProjection> dashboardFamilies(
            Set<Long> controlFamilyIds,
            Set<Long> customPolicyIds,
            Set<Long> visiblePolicyIds
    ) {
        Map<Long, DashboardCatalogProjection> families = new LinkedHashMap<>();
        if (!controlFamilyIds.isEmpty()) {
            controlFamiliesRepository.findDashboardEntriesByIds(controlFamilyIds)
                    .forEach(row -> families.put(row.getId(), row));
        }
        if (!customPolicyIds.isEmpty()) {
            controlFamiliesRepository.findDashboardEntriesByPolicyIds(customPolicyIds).stream()
                    .filter(this::isDashboardCatalogCreatorVisible)
                    .forEach(row -> families.put(row.getId(), row));
        }
        if (isDepartmentHeadOnly() && !visiblePolicyIds.isEmpty()) {
            controlFamiliesRepository.findDashboardEntriesByPolicyIds(visiblePolicyIds).stream()
                    .filter(row -> java.util.Objects.equals(
                            currentUserId(), row.getCreatedByUserId()))
                    .forEach(row -> families.put(row.getId(), row));
        }
        return new ArrayList<>(families.values());
    }

    private boolean isDashboardCatalogCreatorVisible(DashboardCatalogProjection row) {
        return !isDepartmentHeadOnly()
                || java.util.Objects.equals(currentUserId(), row.getCreatedByUserId());
    }

    public List<Policy> visiblePolicies() {
        requireCatalogRole();
        if (isPortalAdmin()) {
            return policyRepository.findAllWithAssociations().stream()
                    .filter(this::isPortalVisiblePolicy)
                    .toList();
        }
        Set<Long> ids = visiblePolicyIds();
        if (ids.isEmpty()) {
            return List.of();
        }
        return policyRepository.findByPolicyIdInWithAssociations(ids);
    }

    public boolean canViewPolicy(Policy policy) {
        requireCatalogRole();
        if (isPortalAdmin()) {
            return isPortalVisiblePolicy(policy);
        }
        return policy != null && visiblePolicyIds().contains(policy.getPolicyId());
    }

    private boolean isPortalVisiblePolicy(Policy policy) {
        return policy != null
                && policy.getOrganization() == null
                && !isCreatedByOrganizationUser(policy.getCreatedBy());
    }

    private boolean isCreatedByOrganizationUser(User user) {
        return user != null && user.getOrganization() != null;
    }

    public boolean canManagePolicy(Policy policy) {
        requireCatalogRole();
        if (isPortalAdmin()) {
            return isPortalVisiblePolicy(policy);
        }
        if (policy == null || policy.getOrganization() == null
                || !java.util.Objects.equals(
                        currentOrganizationId(), policy.getOrganization().getId())) {
            return false;
        }
        return !isDepartmentHeadOnly()
                || (policy.getCreatedBy() != null
                    && currentUserId().equals(policy.getCreatedBy().getUserId()));
    }

    public void requireManagePolicy(Policy policy) {
        if (!canManagePolicy(policy)) {
            throw new com.nucleusteq.isms.exceptionhandler.AccessDeniedException(
                    "You cannot manage this organization's policy");
        }
    }

    public boolean canUsePolicyForCustomControl(Policy policy) {
        requireCatalogRole();
        return policy != null
                && canViewPolicy(policy)
                && (canManagePolicy(policy)
                    || isOrganizationAdmin()
                    || isDepartmentHeadOnly());
    }

    public void requireCanUsePolicyForCustomControl(Policy policy) {
        if (!canUsePolicyForCustomControl(policy)) {
            throw new com.nucleusteq.isms.exceptionhandler.AccessDeniedException(
                    "You cannot use this policy for a custom control");
        }
    }

    public List<Control> visibleControls() {
        requireCatalogRole();
        if (isPortalAdmin()) {
            return controlRepository.findAllWithAssociations().stream()
                    .filter(this::isPortalVisibleControl)
                    .toList();
        }

        List<ProjectControl> assignedControls = assignedProjectControls();
        Set<Long> customIds = customPolicyIds();
        Set<Long> visiblePolicies = visiblePolicyIds(assignedControls, customIds);
        return visibleControls(assignedControls, customIds, visiblePolicies);
    }

    private List<Control> visibleControls(
            List<ProjectControl> assignedControls,
            Set<Long> customIds,
            Set<Long> visiblePolicies
    ) {
        Set<String> projectControlCodes = new LinkedHashSet<>();
        assignedControls.forEach(projectControl ->
                projectControlCodes.add(projectControl.getControlLibrary().getCode()));

        Map<Long, Control> visible = new LinkedHashMap<>();
        if (!customIds.isEmpty()) {
            controlRepository.findByPolicyIdsWithAssociations(customIds)
                    .stream()
                    .filter(control -> control.getSourceControl() == null)
                    .filter(control -> control.getDepartmentScopes() == null
                            || control.getDepartmentScopes().isEmpty())
                    .filter(this::isCurrentCreatorRecord)
                    .forEach(control -> visible.put(control.getControlId(), control));
        }
        if (!projectControlCodes.isEmpty()) {
            Map<String, Control> assignedCatalog = new LinkedHashMap<>();
            List<Control> matchingControls =
                    controlRepository.findByControlCodesWithAssociations(projectControlCodes);
            matchingControls.stream()
                    .filter(control -> isOwnedByCurrentOrganization(control))
                    .filter(control -> !Boolean.TRUE.equals(control.getIsDeleted()))
                    .forEach(control -> assignedCatalog.put(control.getControlCode(), control));
            matchingControls.stream()
                    .filter(control -> control.getOrganization() == null)
                    .filter(control -> !Boolean.TRUE.equals(control.getIsDeleted()))
                    .filter(control -> !assignedCatalog.containsKey(control.getControlCode()))
                    .forEach(control -> assignedCatalog.put(control.getControlCode(), control));
            assignedCatalog.values().stream()
                    .filter(control -> control.getDepartmentScopes() == null
                            || control.getDepartmentScopes().isEmpty())
                    .forEach(control -> visible.put(control.getControlId(), control));
        }
        Set<Long> departmentIds = currentDepartmentIds();
        if (isDepartmentHeadOnly() && !departmentIds.isEmpty()) {
            controlRepository.findByDepartmentScopesWithAssociations(departmentIds)
                    .stream()
                    .filter(control -> control.getOrganization() == null
                            || isOwnedByCurrentOrganization(control))
                    .filter(control -> !Boolean.TRUE.equals(control.getIsDeleted()))
                    .forEach(control -> visible.put(control.getControlId(), control));
        }
        if (isOrganizationAdmin() && currentOrganizationId() != null
                && !visiblePolicies.isEmpty()) {
            controlRepository.findOrganizationCreatedControlsByPolicyIdsWithAssociations(
                            currentOrganizationId(), visiblePolicies)
                    .stream()
                    .filter(control -> control.getSourceControl() == null)
                    .forEach(control -> visible.put(control.getControlId(), control));
        }
        return new ArrayList<>(visible.values());
    }

    private boolean isPortalVisibleControl(Control control) {
        return control != null
                && !Boolean.TRUE.equals(control.getIsDeleted())
                && control.getOrganization() == null
                && (control.getPolicy() == null
                    || isPortalVisiblePolicy(control.getPolicy()))
                && (control.getDepartmentScopes() == null
                    || control.getDepartmentScopes().isEmpty())
                && !isCreatedByOrganizationUser(control.getCreatedBy());
    }

    private boolean isCurrentCreatorRecord(Control control) {
        if (!isDepartmentHeadOnly() || control.getPolicy() == null
                || control.getPolicy().getOrganization() == null) {
            return true;
        }
        return control.getCreatedBy() != null
                && currentUserId().equals(control.getCreatedBy().getUserId());
    }

    public boolean canViewControl(Control control) {
        requireCatalogRole();
        if (isPortalAdmin()) {
            return isPortalVisibleControl(control);
        }
        return control != null && visibleControls().stream()
                .anyMatch(visible -> visible.getControlId().equals(control.getControlId()));
    }

    public boolean canManageControl(Control control) {
        requireCatalogRole();
        if (isPortalAdmin()) {
            return isPortalVisibleControl(control);
        }
        if (control == null) {
            return false;
        }
        if (Boolean.TRUE.equals(control.getIsDeleted())) {
            return false;
        }
        if (isDepartmentHeadOnly()) {
            return false;
        }
        if (isOrganizationAdmin() && isOwnedByCurrentOrganization(control)) {
            return true;
        }
        if (canManagePolicy(control.getPolicy())) {
            return true;
        }
        if (!isOrganizationAdmin()
                || control.getCreatedBy() == null
                || control.getCreatedBy().getOrganization() == null
                || !java.util.Objects.equals(
                        currentOrganizationId(),
                        control.getCreatedBy().getOrganization().getId())
                || !canViewPolicy(control.getPolicy())) {
            return false;
        }
        return true;
    }

    public boolean canCreateOrganizationCopy(Control control) {
        requireCatalogRole();
        return isOrganizationAdmin()
                && !isPortalAdmin()
                && control != null
                && control.getOrganization() == null
                && control.getSourceControl() == null
                && canViewControl(control);
    }

    public void requireManageControl(Control control) {
        if (!canManageControl(control)) {
            throw new com.nucleusteq.isms.exceptionhandler.AccessDeniedException(
                    "You cannot manage this control");
        }
    }

    private boolean isOwnedByCurrentOrganization(Control control) {
        return control != null
                && control.getOrganization() != null
                && java.util.Objects.equals(
                        currentOrganizationId(), control.getOrganization().getId());
    }

    public Map<String, List<String>> projectNamesByControlCodes(
            Collection<String> controlCodes
    ) {
        if (controlCodes == null || controlCodes.isEmpty()) {
            return Map.of();
        }

        List<Object[]> rows;
        if (isPortalAdmin()) {
            rows = projectControlRepository.findProjectNamesByControlCodes(controlCodes);
        } else if (isDepartmentHeadOnly()) {
            Set<Long> departments = currentDepartmentIds();
            if (departments.isEmpty() || currentOrganizationId() == null) {
                return Map.of();
            }
            rows = projectControlRepository.findProjectNamesByDepartmentAndControlCodes(
                    currentOrganizationId(), departments, controlCodes);
        } else if (currentOrganizationId() != null) {
            rows = projectControlRepository.findProjectNamesByOrganizationAndControlCodes(
                    currentOrganizationId(), controlCodes);
        } else {
            return Map.of();
        }

        Map<String, Set<String>> namesByCode = new LinkedHashMap<>();
        for (Object[] row : rows) {
            if (row[0] != null && row[1] != null) {
                namesByCode.computeIfAbsent(
                        row[0].toString(), ignored -> new LinkedHashSet<>())
                        .add(row[1].toString());
            }
        }
        Map<String, List<String>> result = new LinkedHashMap<>();
        namesByCode.forEach((code, names) -> result.put(code, List.copyOf(names)));
        return result;
    }

    public List<ControlDepartmentAssignmentDto> departmentAssignmentsByControlCode(
            String controlCode
    ) {
        if (controlCode == null || controlCode.isBlank()) {
            return List.of();
        }
        if (isPortalAdmin()) {
            return projectControlRepository.findDepartmentAssignmentsByControlCode(controlCode);
        }

        Long organizationId = currentOrganizationId();
        if (organizationId == null) {
            return List.of();
        }
        if (isDepartmentHeadOnly()) {
            Set<Long> departments = currentDepartmentIds();
            if (departments.isEmpty()) {
                return List.of();
            }
            return projectControlRepository.findDepartmentAssignmentsByDepartmentAndControlCode(
                    organizationId, departments, controlCode);
        }
        return projectControlRepository.findDepartmentAssignmentsByOrganizationAndControlCode(
                organizationId, controlCode);
    }

    public List<TrustServicesCriteria> visibleCriteria() {
        requireCatalogRole();
        if (isPortalAdmin()) {
            return criteriaRepository.findAllWithAssociations().stream()
                    .filter(this::isPortalVisibleCriteria)
                    .toList();
        }
        return visibleCriteria(visibleControls(), customPolicyIds(), visiblePolicyIds());
    }

    private List<TrustServicesCriteria> visibleCriteria(
            List<Control> controls,
            Set<Long> customIds,
            Set<Long> visiblePolicyIds
    ) {
        Set<Long> visibleIds = new LinkedHashSet<>();
        controls.stream()
                .map(Control::getTrustServicesCriteria)
                .filter(java.util.Objects::nonNull)
                .map(TrustServicesCriteria::getTrustServicesCriteriaId)
                .forEach(visibleIds::add);

        Map<Long, TrustServicesCriteria> visible = new LinkedHashMap<>();
        if (!visibleIds.isEmpty()) {
            criteriaRepository.findByIdsWithAssociations(visibleIds)
                    .forEach(criteria -> visible.put(
                            criteria.getTrustServicesCriteriaId(), criteria));
        }
        if (!customIds.isEmpty()) {
            criteriaRepository.findByPolicyIdsWithAssociations(customIds).stream()
                    .filter(this::isCurrentCreatorRecord)
                    .forEach(criteria -> visible.put(
                            criteria.getTrustServicesCriteriaId(), criteria));
        }
        if (isDepartmentHeadOnly()) {
            if (!visiblePolicyIds.isEmpty()) {
                criteriaRepository.findByPolicyIdsWithAssociations(visiblePolicyIds).stream()
                        .filter(criteria -> criteria.getCreatedBy() != null
                                && currentUserId().equals(criteria.getCreatedBy().getUserId()))
                        .forEach(criteria -> visible.put(
                                criteria.getTrustServicesCriteriaId(), criteria));
            }
        }
        return new ArrayList<>(visible.values());
    }

    private boolean isPortalVisibleCriteria(TrustServicesCriteria criteria) {
        return criteria != null
                && isPortalVisiblePolicy(criteria.getPolicy())
                && !isCreatedByOrganizationUser(criteria.getCreatedBy());
    }

    private boolean isCurrentCreatorRecord(TrustServicesCriteria criteria) {
        return !isDepartmentHeadOnly()
                || (criteria.getCreatedBy() != null
                    && currentUserId().equals(criteria.getCreatedBy().getUserId()));
    }

    public boolean canViewCriteria(TrustServicesCriteria criteria) {
        requireCatalogRole();
        if (isPortalAdmin()) {
            return isPortalVisibleCriteria(criteria);
        }
        return criteria != null && visibleCriteria().stream()
                .anyMatch(visible -> visible.getTrustServicesCriteriaId()
                        .equals(criteria.getTrustServicesCriteriaId()));
    }

    public boolean canManageCriteria(TrustServicesCriteria criteria) {
        requireCatalogRole();
        if (isPortalAdmin()) {
            return isPortalVisibleCriteria(criteria);
        }
        if (isDepartmentHeadOnly()) {
            return criteria != null
                    && criteria.getCreatedBy() != null
                    && currentUserId().equals(criteria.getCreatedBy().getUserId())
                    && canViewPolicy(criteria.getPolicy());
        }
        return criteria != null && canManagePolicy(criteria.getPolicy());
    }

    public void requireManageCriteria(TrustServicesCriteria criteria) {
        if (!canManageCriteria(criteria)) {
            throw new com.nucleusteq.isms.exceptionhandler.AccessDeniedException(
                    "Only criteria under your custom policy can be managed");
        }
    }

    public List<ControlFamilies> visibleFamilies() {
        requireCatalogRole();
        if (isPortalAdmin()) {
            return controlFamiliesRepository.findAllWithAssociations().stream()
                    .filter(this::isPortalVisibleFamily)
                    .toList();
        }
        return visibleFamilies(visibleControls(), customPolicyIds(), visiblePolicyIds());
    }

    private List<ControlFamilies> visibleFamilies(
            List<Control> controls,
            Set<Long> customIds,
            Set<Long> visiblePolicyIds
    ) {
        Set<Long> visibleIds = new LinkedHashSet<>();
        controls.stream()
                .map(Control::getControlFamilies)
                .filter(java.util.Objects::nonNull)
                .map(ControlFamilies::getControlFamilyId)
                .forEach(visibleIds::add);

        Map<Long, ControlFamilies> visible = new LinkedHashMap<>();
        if (!visibleIds.isEmpty()) {
            controlFamiliesRepository.findByIdsWithAssociations(visibleIds)
                    .forEach(family -> visible.put(family.getControlFamilyId(), family));
        }
        if (!customIds.isEmpty()) {
            controlFamiliesRepository.findByPolicyIdsWithAssociations(customIds).stream()
                    .filter(this::isCurrentCreatorRecord)
                    .forEach(family -> visible.put(family.getControlFamilyId(), family));
        }
        if (isDepartmentHeadOnly()) {
            if (!visiblePolicyIds.isEmpty()) {
                controlFamiliesRepository.findByPolicyIdsWithAssociations(visiblePolicyIds).stream()
                        .filter(family -> family.getCreatedBy() != null
                                && currentUserId().equals(family.getCreatedBy().getUserId()))
                        .forEach(family -> visible.put(family.getControlFamilyId(), family));
            }
        }
        return new ArrayList<>(visible.values());
    }

    private boolean isPortalVisibleFamily(ControlFamilies family) {
        return family != null
                && isPortalVisiblePolicy(family.getPolicy())
                && !isCreatedByOrganizationUser(family.getCreatedBy());
    }

    private boolean isCurrentCreatorRecord(ControlFamilies family) {
        return !isDepartmentHeadOnly()
                || (family.getCreatedBy() != null
                    && currentUserId().equals(family.getCreatedBy().getUserId()));
    }

    public boolean canViewFamily(ControlFamilies family) {
        requireCatalogRole();
        if (isPortalAdmin()) {
            return isPortalVisibleFamily(family);
        }
        return family != null && visibleFamilies().stream()
                .anyMatch(visible -> visible.getControlFamilyId()
                        .equals(family.getControlFamilyId()));
    }

    public boolean canManageFamily(ControlFamilies family) {
        requireCatalogRole();
        if (isPortalAdmin()) {
            return isPortalVisibleFamily(family);
        }
        if (isDepartmentHeadOnly()) {
            return family != null
                    && family.getCreatedBy() != null
                    && currentUserId().equals(family.getCreatedBy().getUserId())
                    && canViewPolicy(family.getPolicy());
        }
        return family != null && canManagePolicy(family.getPolicy());
    }

    public void requireManageFamily(ControlFamilies family) {
        if (!canManageFamily(family)) {
            throw new com.nucleusteq.isms.exceptionhandler.AccessDeniedException(
                    "Only control families under your custom policy can be managed");
        }
    }

    public List<ControlsLibrary> visibleLibraryControls() {
        requireCatalogRole();
        if (isPortalAdmin()) {
            return controlsLibraryRepository.findByOrganizationIsNullOrderByCodeAsc();
        }
        Map<Long, ControlsLibrary> visible = new LinkedHashMap<>();
        List<ProjectControl> assignedControls = assignedProjectControls();
        assignedControls.stream()
                .map(ProjectControl::getControlLibrary)
                .forEach(control -> visible.put(control.getId(), control));
        Set<Long> accessiblePolicyIds = isOrganizationAdmin()
                ? visiblePolicyIds(assignedControls)
                : customPolicyIds();
        if (isOrganizationAdmin() && !accessiblePolicyIds.isEmpty()) {
            controlsLibraryRepository.findByOrganizationIsNullOrderByCodeAsc()
                    .stream()
                    .filter(control -> control.getPolicy() != null
                            && accessiblePolicyIds.contains(control.getPolicy().getPolicyId()))
                    .forEach(control -> visible.put(control.getId(), control));
        }
        if (!accessiblePolicyIds.isEmpty()) {
            controlsLibraryRepository.findByOrganization_IdOrderByCodeAsc(currentOrganizationId())
                    .stream()
                    .filter(control -> control.getPolicy() != null
                            && accessiblePolicyIds.contains(control.getPolicy().getPolicyId()))
                    .forEach(control -> visible.put(control.getId(), control));
        }
        return new ArrayList<>(visible.values());
    }

    public boolean canUseLibraryControl(ControlsLibrary control) {
        requireCatalogRole();
        if (isPortalAdmin()) {
            return true;
        }
        if (control == null || control.getPolicy() == null) {
            return false;
        }
        if (control.getOrganization() == null) {
            return isOrganizationAdmin() && canViewPolicy(control.getPolicy());
        }
        if (!java.util.Objects.equals(currentOrganizationId(), control.getOrganization().getId())) {
            return false;
        }
        return canManagePolicy(control.getPolicy())
                || (isOrganizationAdmin() && canViewPolicy(control.getPolicy()));
    }

    public void requireCanCreateCustomRecord() {
        authorizationService.validateAnyRole(
                UserRoleType.PORTAL_ADMIN, UserRoleType.ORG_ADMIN);
        if (currentOrganizationId() == null && !isPortalAdmin()) {
            throw new com.nucleusteq.isms.exceptionhandler.AccessDeniedException(
                    "An organization is required to create custom catalog records");
        }
    }
}
