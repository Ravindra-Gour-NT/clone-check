package com.nucleusteq.isms.service;

import com.nucleusteq.isms.enums.UserRoleType;
import com.nucleusteq.isms.model.*;
import com.nucleusteq.isms.repository.*;
import com.nucleusteq.isms.security.AuthorizationContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrganizationCatalogScopeServiceTest {

    @Mock private AuthorizationService authorizationService;
    @Mock private ProjectControlRepository projectControlRepository;
    @Mock private PolicyRepository policyRepository;
    @Mock private ControlRepository controlRepository;
    @Mock private TrustServicesCriteriaRepository criteriaRepository;
    @Mock private ControlFamiliesRepository controlFamiliesRepository;
    @Mock private ControlsLibraryRepository controlsLibraryRepository;

    @InjectMocks
    private OrganizationCatalogScopeService scopeService;

    @Test
    void organizationWithoutProjectsOrCustomPoliciesSeesNoPolicies() {
        setContext(UserRoleType.ORG_ADMIN, 10L, 1L, Set.of());
        when(policyRepository.findByOrganization_Id(1L)).thenReturn(List.of());
        when(projectControlRepository.findCatalogScopeForOrganization(1L))
                .thenReturn(List.of());

        assertTrue(scopeService.visiblePolicies().isEmpty());
        verify(policyRepository, never())
                .findByPolicyIdInWithAssociations(anyCollection());
    }

    @Test
    void organizationSeesPolicyMappedToDetailedAssignedControl() {
        setContext(UserRoleType.ORG_ADMIN, 10L, 1L, Set.of());
        when(policyRepository.findByOrganization_Id(1L)).thenReturn(List.of());
        ControlsLibrary libraryControl = ControlsLibrary.builder()
                .id(100L)
                .code("CC1.1")
                .build();
        ProjectControl projectControl = ProjectControl.builder()
                .controlLibrary(libraryControl)
                .build();
        when(projectControlRepository.findCatalogScopeForOrganization(1L))
                .thenReturn(List.of(projectControl));

        Policy mappedPolicy = new Policy();
        mappedPolicy.setPolicyId(42L);
        Control detailedControl = new Control();
        detailedControl.setPolicy(mappedPolicy);
        when(controlRepository.findByControlCodesWithAssociations(Set.of("CC1.1")))
                .thenReturn(List.of(detailedControl));
        when(policyRepository.findByPolicyIdInWithAssociations(Set.of(42L)))
                .thenReturn(List.of(mappedPolicy));

        assertEquals(List.of(mappedPolicy), scopeService.visiblePolicies());
    }

    @Test
    void portalAdminSeesGlobalCatalogButNotOrganizationOwnedRecords() {
        setContext(UserRoleType.PORTAL_ADMIN, 1L, null, Set.of());
        Organization organization = Organization.builder().id(10L).build();
        User portalCreator = User.builder().userId(1L).build();
        User organizationCreator = User.builder().userId(2L)
                .organization(organization)
                .build();

        Policy globalPolicy = new Policy();
        globalPolicy.setPolicyId(100L);
        globalPolicy.setCreatedBy(portalCreator);
        Policy organizationPolicy = new Policy();
        organizationPolicy.setPolicyId(200L);
        organizationPolicy.setOrganization(organization);
        organizationPolicy.setCreatedBy(organizationCreator);
        when(policyRepository.findAllWithAssociations())
                .thenReturn(List.of(globalPolicy, organizationPolicy));

        Control globalControl = new Control();
        globalControl.setControlId(101L);
        globalControl.setPolicy(globalPolicy);
        globalControl.setCreatedBy(portalCreator);
        Control organizationControl = new Control();
        organizationControl.setControlId(201L);
        organizationControl.setPolicy(organizationPolicy);
        organizationControl.setCreatedBy(organizationCreator);
        Control organizationControlUnderGlobalPolicy = new Control();
        organizationControlUnderGlobalPolicy.setControlId(202L);
        organizationControlUnderGlobalPolicy.setPolicy(globalPolicy);
        organizationControlUnderGlobalPolicy.setCreatedBy(organizationCreator);
        when(controlRepository.findAllWithAssociations())
                .thenReturn(List.of(
                        globalControl, organizationControl, organizationControlUnderGlobalPolicy));

        TrustServicesCriteria globalCriteria = new TrustServicesCriteria();
        globalCriteria.setTrustServicesCriteriaId(102L);
        globalCriteria.setPolicy(globalPolicy);
        globalCriteria.setCreatedBy(portalCreator);
        TrustServicesCriteria organizationCriteria = new TrustServicesCriteria();
        organizationCriteria.setTrustServicesCriteriaId(202L);
        organizationCriteria.setPolicy(organizationPolicy);
        organizationCriteria.setCreatedBy(organizationCreator);
        when(criteriaRepository.findAllWithAssociations())
                .thenReturn(List.of(globalCriteria, organizationCriteria));

        ControlFamilies globalFamily = new ControlFamilies();
        globalFamily.setControlFamilyId(103L);
        globalFamily.setPolicy(globalPolicy);
        globalFamily.setCreatedBy(portalCreator);
        ControlFamilies organizationFamily = new ControlFamilies();
        organizationFamily.setControlFamilyId(203L);
        organizationFamily.setPolicy(organizationPolicy);
        organizationFamily.setCreatedBy(organizationCreator);
        when(controlFamiliesRepository.findAllWithAssociations())
                .thenReturn(List.of(globalFamily, organizationFamily));

        assertEquals(List.of(globalPolicy), scopeService.visiblePolicies());
        assertEquals(List.of(globalControl), scopeService.visibleControls());
        assertEquals(List.of(globalCriteria), scopeService.visibleCriteria());
        assertEquals(List.of(globalFamily), scopeService.visibleFamilies());

        DashboardControlProjection dashboardControl =
                mock(DashboardControlProjection.class);
        DashboardCatalogProjection dashboardCriteria = mock(DashboardCatalogProjection.class);
        DashboardCatalogProjection dashboardFamily = mock(DashboardCatalogProjection.class);
        when(policyRepository.countPortalDashboardPolicies()).thenReturn(1L);
        when(controlRepository.findPortalDashboardRows()).thenReturn(List.of(dashboardControl));
        when(criteriaRepository.findPortalDashboardEntries())
                .thenReturn(List.of(dashboardCriteria));
        when(controlFamiliesRepository.findPortalDashboardEntries())
                .thenReturn(List.of(dashboardFamily));

        VisibleDashboardCatalog dashboardCatalog = scopeService.visibleDashboardCatalog();
        assertEquals(List.of(dashboardControl), dashboardCatalog.controls());
        assertEquals(1L, dashboardCatalog.policyCount());
        assertEquals(List.of(dashboardCriteria), dashboardCatalog.criteria());
        assertEquals(List.of(dashboardFamily), dashboardCatalog.families());

        assertFalse(scopeService.canViewPolicy(organizationPolicy));
        assertFalse(scopeService.canViewControl(organizationControl));
        assertFalse(scopeService.canViewControl(organizationControlUnderGlobalPolicy));
        assertFalse(scopeService.canViewCriteria(organizationCriteria));
        assertFalse(scopeService.canViewFamily(organizationFamily));
        assertFalse(scopeService.canManagePolicy(organizationPolicy));
        assertFalse(scopeService.canManageControl(organizationControl));
        assertFalse(scopeService.canManageCriteria(organizationCriteria));
        assertFalse(scopeService.canManageFamily(organizationFamily));
    }

    @Test
    void organizationDashboardScopeUsesNarrowProjectionsAndKeepsVisiblePolicyScope() {
        setContext(UserRoleType.ORG_ADMIN, 10L, 1L, Set.of());
        ProjectControlCatalogProjection assignment =
                mock(ProjectControlCatalogProjection.class);
        when(assignment.getControlCode()).thenReturn("GLOBAL-1");
        when(assignment.getPolicyId()).thenReturn(20L);
        when(policyRepository.findDashboardPolicyIdsByOrganizationId(1L))
                .thenReturn(List.of(10L));
        when(projectControlRepository.findDashboardCatalogScopeForOrganization(1L))
                .thenReturn(List.of(assignment));
        DashboardControlProjection customControl = dashboardControlRow(101L, 40L, 30L);
        DashboardControlProjection assignedControl =
                dashboardControlRow(102L, 41L, 31L, 20L);
        when(controlRepository.findDashboardRowsByPolicyIds(Set.of(10L)))
                .thenReturn(List.of(customControl));
        when(controlRepository.findDashboardRowsByOrganizationAndControlCodes(
                1L, Set.of("GLOBAL-1")))
                .thenReturn(List.of(assignedControl));
        when(controlRepository.findOrganizationDashboardRows(1L, Set.of(10L, 20L)))
                .thenReturn(List.of());
        DashboardCatalogProjection criterionOne = dashboardCatalogEntry(40L);
        DashboardCatalogProjection criterionTwo = dashboardCatalogEntry(41L);
        DashboardCatalogProjection familyOne = dashboardCatalogEntry(30L);
        DashboardCatalogProjection familyTwo = dashboardCatalogEntry(31L);
        when(criteriaRepository.findDashboardEntriesByIds(Set.of(40L, 41L)))
                .thenReturn(List.of(criterionOne, criterionTwo));
        when(criteriaRepository.findDashboardEntriesByPolicyIds(Set.of(10L)))
                .thenReturn(List.of());
        when(controlFamiliesRepository.findDashboardEntriesByIds(Set.of(30L, 31L)))
                .thenReturn(List.of(familyOne, familyTwo));
        when(controlFamiliesRepository.findDashboardEntriesByPolicyIds(Set.of(10L)))
                .thenReturn(List.of());
        when(policyRepository.countByPolicyIdIn(Set.of(10L, 20L))).thenReturn(2L);

        VisibleDashboardCatalog catalog = scopeService.visibleDashboardCatalog();

        assertEquals(2, catalog.controls().size());
        assertEquals(2L, catalog.policyCount());
        assertEquals(Set.of(40L, 41L), catalog.criteria().stream()
                .map(DashboardCatalogProjection::getId)
                .collect(java.util.stream.Collectors.toSet()));
        assertEquals(Set.of(30L, 31L), catalog.families().stream()
                .map(DashboardCatalogProjection::getId)
                .collect(java.util.stream.Collectors.toSet()));
        verify(controlRepository, never()).findAllWithAssociations();
        verify(policyRepository, never()).findByPolicyIdInWithAssociations(anyCollection());
        verify(criteriaRepository, never()).findAllWithAssociations();
        verify(controlFamiliesRepository, never()).findAllWithAssociations();
    }

    @Test
    void departmentDashboardIncludesAssignedRecordsAndOnlyOwnPolicyCatalogEntries() {
        setContext(UserRoleType.DEPT_HEAD, 11L, 1L, Set.of(20L));
        ProjectControlCatalogProjection assignment =
                mock(ProjectControlCatalogProjection.class);
        when(assignment.getControlCode()).thenReturn("DEPT-C-1");
        when(assignment.getPolicyId()).thenReturn(42L);
        when(projectControlRepository.findDashboardCatalogScopeForDepartments(
                1L, Set.of(20L))).thenReturn(List.of(assignment));

        DashboardControlProjection assigned = dashboardControlRow(501L, 50L, 60L, 42L);
        DashboardControlProjection departmentScoped = dashboardControlRow(502L, 51L, 61L, 42L);
        when(controlRepository.findDashboardRowsByOrganizationAndControlCodes(
                1L, Set.of("DEPT-C-1")))
                .thenReturn(List.of(assigned));
        when(controlRepository.findDashboardRowsByDepartmentIds(Set.of(20L)))
                .thenReturn(List.of(departmentScoped));

        DashboardCatalogProjection mappedCriteria = dashboardCatalogEntry(50L);
        DashboardCatalogProjection ownCriteria = dashboardCatalogEntryWithCreator(51L, 11L);
        DashboardCatalogProjection otherCriteria = dashboardCatalogCreator(99L);
        DashboardCatalogProjection criteriaEntryWithOtherCreator = dashboardCatalogEntry(51L);
        DashboardCatalogProjection familyEntryWithOtherCreator = dashboardCatalogEntry(61L);
        when(criteriaRepository.findDashboardEntriesByIds(Set.of(50L, 51L)))
                .thenReturn(List.of(mappedCriteria, criteriaEntryWithOtherCreator));
        when(criteriaRepository.findDashboardEntriesByPolicyIds(Set.of(42L)))
                .thenReturn(List.of(ownCriteria, otherCriteria));

        DashboardCatalogProjection mappedFamily = dashboardCatalogEntry(60L);
        DashboardCatalogProjection ownFamily = dashboardCatalogEntryWithCreator(61L, 11L);
        DashboardCatalogProjection otherFamily = dashboardCatalogCreator(99L);
        when(controlFamiliesRepository.findDashboardEntriesByIds(Set.of(60L, 61L)))
                .thenReturn(List.of(mappedFamily, familyEntryWithOtherCreator));
        when(controlFamiliesRepository.findDashboardEntriesByPolicyIds(Set.of(42L)))
                .thenReturn(List.of(ownFamily, otherFamily));
        when(policyRepository.countByPolicyIdIn(Set.of(42L))).thenReturn(1L);

        VisibleDashboardCatalog catalog = scopeService.visibleDashboardCatalog();

        assertEquals(2, catalog.controls().size());
        assertEquals(1L, catalog.policyCount());
        assertEquals(Set.of(50L, 51L), catalog.criteria().stream()
                .map(DashboardCatalogProjection::getId)
                .collect(java.util.stream.Collectors.toSet()));
        assertEquals(Set.of(60L, 61L), catalog.families().stream()
                .map(DashboardCatalogProjection::getId)
                .collect(java.util.stream.Collectors.toSet()));
        verify(projectControlRepository, never())
                .findDashboardCatalogScopeForOrganization(anyLong());
        verify(controlRepository, never()).findAllWithAssociations();
    }

    @Test
    void departmentHeadSeesControlsAssignedToAnyOfTheirDepartments() {
        setContext(UserRoleType.DEPT_HEAD, 11L, 1L, Set.of(20L, 21L));
        ControlsLibrary libraryControl = ControlsLibrary.builder()
                .id(100L)
                .code("ORG-C-1")
                .build();
        ProjectControl projectControl = ProjectControl.builder()
                .controlLibrary(libraryControl)
                .build();
        when(projectControlRepository.findCatalogScopeForDepartments(1L, Set.of(20L, 21L)))
                .thenReturn(List.of(projectControl));

        Control visibleControl = new Control();
        visibleControl.setControlId(500L);
        visibleControl.setControlCode("ORG-C-1");
        when(controlRepository.findByControlCodesWithAssociations(Set.of("ORG-C-1")))
                .thenReturn(List.of(visibleControl));

        List<Control> result = scopeService.visibleControls();

        assertEquals(List.of(visibleControl), result);
        verify(projectControlRepository)
                .findCatalogScopeForDepartments(1L, Set.of(20L, 21L));
        verify(projectControlRepository, never()).findCatalogScopeForOrganization(anyLong());
    }

    @Test
    void departmentHeadCanViewButCannotManageControlScopedToTheirDepartment() {
        setContext(UserRoleType.DEPT_HEAD, 11L, 1L, Set.of(20L));
        Department department = Department.builder().id(20L).build();
        Organization organization = Organization.builder().id(1L).build();
        User creator = User.builder().userId(11L).organization(organization).build();
        Policy assignedPolicy = new Policy();
        assignedPolicy.setPolicyId(42L);
        Control departmentControl = new Control();
        departmentControl.setControlId(500L);
        departmentControl.setPolicy(assignedPolicy);
        departmentControl.setCreatedBy(creator);
        departmentControl.setDepartmentScopes(List.of(department));
        TrustServicesCriteria ownedCriteria = new TrustServicesCriteria();
        ownedCriteria.setTrustServicesCriteriaId(502L);
        ownedCriteria.setPolicy(assignedPolicy);
        ownedCriteria.setCreatedBy(creator);
        ControlFamilies ownedFamily = new ControlFamilies();
        ownedFamily.setControlFamilyId(503L);
        ownedFamily.setPolicy(assignedPolicy);
        ownedFamily.setCreatedBy(creator);
        departmentControl.setTrustServicesCriteria(ownedCriteria);
        departmentControl.setControlFamilies(ownedFamily);

        when(projectControlRepository.findCatalogScopeForDepartments(1L, Set.of(20L)))
                .thenReturn(List.of());
        when(controlRepository.findByDepartmentScopesWithAssociations(Set.of(20L)))
                .thenReturn(List.of(departmentControl));
        when(criteriaRepository.findByPolicyIdsWithAssociations(Set.of(42L)))
                .thenReturn(List.of(ownedCriteria));
        when(controlFamiliesRepository.findByPolicyIdsWithAssociations(Set.of(42L)))
                .thenReturn(List.of(ownedFamily));

        assertTrue(scopeService.canUsePolicyForCustomControl(assignedPolicy));
        assertTrue(scopeService.visibleControls().contains(departmentControl));
        assertFalse(scopeService.canManageControl(departmentControl));
        assertTrue(scopeService.visibleCriteria().contains(ownedCriteria));
        assertTrue(scopeService.canManageCriteria(ownedCriteria));
        assertTrue(scopeService.visibleFamilies().contains(ownedFamily));
        assertTrue(scopeService.canManageFamily(ownedFamily));

        Policy organizationPolicy = new Policy();
        organizationPolicy.setPolicyId(77L);
        organizationPolicy.setOrganization(organization);
        departmentControl.setPolicy(organizationPolicy);
        setContext(UserRoleType.ORG_ADMIN, 12L, 1L, Set.of());
        when(policyRepository.findByOrganization_Id(1L)).thenReturn(List.of(organizationPolicy));
        when(controlRepository.findByPolicyIdsWithAssociations(Set.of(77L)))
                .thenReturn(List.of(departmentControl));
        when(projectControlRepository.findCatalogScopeForOrganization(1L))
                .thenReturn(List.of());

        assertFalse(scopeService.visibleControls().contains(departmentControl));

        setContext(UserRoleType.PORTAL_ADMIN, 1L, null, Set.of());
        when(controlRepository.findAllWithAssociations())
                .thenReturn(List.of(departmentControl));
        assertFalse(scopeService.visibleControls().contains(departmentControl));
    }

    @Test
    void departmentHeadSeesOnlyAssignedControlsAndTheirMappedCatalogRecords() {
        setContext(UserRoleType.DEPT_HEAD, 11L, 1L, Set.of(20L));

        User departmentHead = User.builder().userId(11L).build();
        Policy mappedPolicy = new Policy();
        mappedPolicy.setPolicyId(42L);
        Policy unrelatedPolicy = new Policy();
        unrelatedPolicy.setPolicyId(43L);
        unrelatedPolicy.setOrganization(Organization.builder().id(1L).build());
        unrelatedPolicy.setCreatedBy(departmentHead);

        ControlsLibrary libraryControl = ControlsLibrary.builder()
                .id(100L)
                .code("CC1.1")
                .build();
        ProjectControl projectControl = ProjectControl.builder()
                .controlLibrary(libraryControl)
                .policy(mappedPolicy)
                .build();
        when(projectControlRepository.findCatalogScopeForDepartments(1L, Set.of(20L)))
                .thenReturn(List.of(projectControl));

        TrustServicesCriteria mappedCriteria = new TrustServicesCriteria();
        mappedCriteria.setTrustServicesCriteriaId(52L);
        mappedCriteria.setPolicy(mappedPolicy);
        TrustServicesCriteria unrelatedCriteria = new TrustServicesCriteria();
        unrelatedCriteria.setTrustServicesCriteriaId(53L);
        unrelatedCriteria.setPolicy(unrelatedPolicy);

        ControlFamilies mappedFamily = new ControlFamilies();
        mappedFamily.setControlFamilyId(62L);
        mappedFamily.setPolicy(mappedPolicy);
        ControlFamilies unrelatedFamily = new ControlFamilies();
        unrelatedFamily.setControlFamilyId(63L);
        unrelatedFamily.setPolicy(unrelatedPolicy);

        Control assignedControl = new Control();
        assignedControl.setControlId(500L);
        assignedControl.setControlCode("CC1.1");
        assignedControl.setPolicy(mappedPolicy);
        assignedControl.setTrustServicesCriteria(mappedCriteria);
        assignedControl.setControlFamilies(mappedFamily);
        Control unrelatedControl = new Control();
        unrelatedControl.setControlId(501L);
        unrelatedControl.setPolicy(unrelatedPolicy);

        when(controlRepository.findByControlCodesWithAssociations(Set.of("CC1.1")))
                .thenReturn(List.of(assignedControl));
        when(policyRepository.findByPolicyIdInWithAssociations(Set.of(42L)))
                .thenReturn(List.of(mappedPolicy));
        when(criteriaRepository.findByIdsWithAssociations(Set.of(52L)))
                .thenReturn(List.of(mappedCriteria));
        when(controlFamiliesRepository.findByIdsWithAssociations(Set.of(62L)))
                .thenReturn(List.of(mappedFamily));
        assertEquals(List.of(mappedPolicy), scopeService.visiblePolicies());
        assertEquals(List.of(assignedControl), scopeService.visibleControls());
        assertEquals(List.of(mappedCriteria), scopeService.visibleCriteria());
        assertEquals(List.of(mappedFamily), scopeService.visibleFamilies());
        assertEquals(List.of(libraryControl), scopeService.visibleLibraryControls());

        assertFalse(scopeService.canViewPolicy(unrelatedPolicy));
        assertFalse(scopeService.canViewControl(unrelatedControl));
        assertFalse(scopeService.canViewCriteria(unrelatedCriteria));
        assertFalse(scopeService.canViewFamily(unrelatedFamily));
        verify(policyRepository, never()).findByOrganization_Id(1L);
        verify(controlRepository, never()).findByPolicyIdsWithAssociations(anyCollection());
        verify(criteriaRepository, atLeastOnce())
                .findByPolicyIdsWithAssociations(Set.of(42L));
        verify(controlFamiliesRepository, atLeastOnce())
                .findByPolicyIdsWithAssociations(Set.of(42L));
        verify(controlsLibraryRepository, never())
                .findByOrganization_IdOrderByCodeAsc(1L);
    }

    @Test
    void organizationAdminCanUseAssignedGlobalPolicyForOwnedCustomControls() {
        setContext(UserRoleType.ORG_ADMIN, 10L, 1L, Set.of());
        Policy assignedPolicy = new Policy();
        assignedPolicy.setPolicyId(42L);
        ControlsLibrary libraryControl = ControlsLibrary.builder()
                .id(100L)
                .code("CC1.1")
                .policy(assignedPolicy)
                .build();
        ProjectControl projectControl = ProjectControl.builder()
                .controlLibrary(libraryControl)
                .policy(assignedPolicy)
                .build();
        when(projectControlRepository.findCatalogScopeForOrganization(1L))
                .thenReturn(List.of(projectControl));
        when(policyRepository.findByOrganization_Id(1L)).thenReturn(List.of());
        Control assignedControl = new Control();
        assignedControl.setControlId(500L);
        assignedControl.setControlCode("CC1.1");
        assignedControl.setPolicy(assignedPolicy);
        when(controlRepository.findByControlCodesWithAssociations(Set.of("CC1.1")))
                .thenReturn(List.of(assignedControl));
        assertTrue(scopeService.canUsePolicyForCustomControl(assignedPolicy));

        Organization organization = Organization.builder().id(1L).build();
        User creator = User.builder().userId(10L).organization(organization).build();
        Control customControl = new Control();
        customControl.setControlId(501L);
        customControl.setPolicy(assignedPolicy);
        customControl.setCreatedBy(creator);
        ControlsLibrary customLibraryControl = ControlsLibrary.builder()
                .id(101L)
                .code("ORG-CUSTOM-1")
                .organization(organization)
                .policy(assignedPolicy)
                .build();
        when(controlRepository.findOrganizationCreatedControlsByPolicyIdsWithAssociations(
                1L, Set.of(42L)))
                .thenReturn(List.of(customControl));
        when(controlsLibraryRepository.findByOrganization_IdOrderByCodeAsc(1L))
                .thenReturn(List.of(customLibraryControl));

        assertTrue(scopeService.visibleControls().contains(customControl));
        assertTrue(scopeService.canManageControl(customControl));
        assertTrue(scopeService.visibleLibraryControls().contains(customLibraryControl));
        assertTrue(scopeService.canUseLibraryControl(customLibraryControl));
    }

    @Test
    void organizationAdminCanCustomizeAssignedOriginalWithoutManagingItDirectly() {
        setContext(UserRoleType.ORG_ADMIN, 10L, 1L, Set.of());
        ControlsLibrary libraryControl = ControlsLibrary.builder()
                .id(100L)
                .code("CC1.1")
                .build();
        ProjectControl projectControl = ProjectControl.builder()
                .controlLibrary(libraryControl)
                .build();
        Control original = new Control();
        original.setControlId(500L);
        original.setControlCode("CC1.1");
        when(projectControlRepository.findCatalogScopeForOrganization(1L))
                .thenReturn(List.of(projectControl));
        when(policyRepository.findByOrganization_Id(1L)).thenReturn(List.of());
        when(controlRepository.findByControlCodesWithAssociations(Set.of("CC1.1")))
                .thenReturn(List.of(original));

        assertTrue(scopeService.canViewControl(original));
        assertFalse(scopeService.canManageControl(original));
        assertTrue(scopeService.canCreateOrganizationCopy(original));

        Control organizationCopy = new Control();
        organizationCopy.setControlId(501L);
        organizationCopy.setControlCode("CC1.1");
        organizationCopy.setOrganization(Organization.builder().id(1L).build());
        organizationCopy.setSourceControl(original);
        assertTrue(scopeService.canManageControl(organizationCopy));

        Control otherOrganizationCopy = new Control();
        otherOrganizationCopy.setOrganization(Organization.builder().id(2L).build());
        otherOrganizationCopy.setSourceControl(original);
        assertFalse(scopeService.canManageControl(otherOrganizationCopy));
    }

    @Test
    void organizationAndAssignedDepartmentsSeeTheOrganizationCopyInsteadOfTheOriginal() {
        setContext(UserRoleType.ORG_ADMIN, 10L, 1L, Set.of());
        ControlsLibrary libraryControl = ControlsLibrary.builder()
                .id(100L)
                .code("CC1.1")
                .build();
        ProjectControl projectControl = ProjectControl.builder()
                .controlLibrary(libraryControl)
                .build();
        Control original = new Control();
        original.setControlId(500L);
        original.setControlCode("CC1.1");
        Control copy = new Control();
        copy.setControlId(501L);
        copy.setControlCode("CC1.1");
        copy.setOrganization(Organization.builder().id(1L).build());
        copy.setSourceControl(original);
        when(projectControlRepository.findCatalogScopeForOrganization(1L))
                .thenReturn(List.of(projectControl));
        when(policyRepository.findByOrganization_Id(1L)).thenReturn(List.of());
        when(controlRepository.findByControlCodesWithAssociations(Set.of("CC1.1")))
                .thenReturn(List.of(original, copy));

        assertEquals(List.of(copy), scopeService.visibleControls());
    }

    @Test
    void departmentSeesTheOrganizationCopyFromItsAssignedProject() {
        setContext(UserRoleType.DEPT_HEAD, 11L, 1L, Set.of(20L));
        ControlsLibrary libraryControl = ControlsLibrary.builder()
                .id(100L)
                .code("CC1.1")
                .build();
        ProjectControl projectControl = ProjectControl.builder()
                .controlLibrary(libraryControl)
                .build();
        Control original = new Control();
        original.setControlId(500L);
        original.setControlCode("CC1.1");
        Control copy = new Control();
        copy.setControlId(501L);
        copy.setControlCode("CC1.1");
        copy.setOrganization(Organization.builder().id(1L).build());
        copy.setSourceControl(original);
        when(projectControlRepository.findCatalogScopeForDepartments(1L, Set.of(20L)))
                .thenReturn(List.of(projectControl));
        when(controlRepository.findByControlCodesWithAssociations(Set.of("CC1.1")))
                .thenReturn(List.of(original, copy));

        assertEquals(List.of(copy), scopeService.visibleControls());
        assertFalse(scopeService.canManageControl(copy));
    }

    @Test
    void organizationAdminCanAddGlobalLibraryControlUnderAssignedPolicy() {
        setContext(UserRoleType.ORG_ADMIN, 10L, 1L, Set.of());
        Policy assignedPolicy = new Policy();
        assignedPolicy.setPolicyId(42L);
        ControlsLibrary assignedLibraryControl = ControlsLibrary.builder()
                .id(100L)
                .code("CC1.1")
                .policy(assignedPolicy)
                .build();
        ControlsLibrary supplementalLibraryControl = ControlsLibrary.builder()
                .id(101L)
                .code("CC1.2")
                .policy(assignedPolicy)
                .build();
        ProjectControl projectControl = ProjectControl.builder()
                .controlLibrary(assignedLibraryControl)
                .policy(assignedPolicy)
                .build();
        when(projectControlRepository.findCatalogScopeForOrganization(1L))
                .thenReturn(List.of(projectControl));
        when(policyRepository.findByOrganization_Id(1L)).thenReturn(List.of());
        when(controlRepository.findByControlCodesWithAssociations(Set.of("CC1.1")))
                .thenReturn(List.of());
        when(controlsLibraryRepository.findByOrganizationIsNullOrderByCodeAsc())
                .thenReturn(List.of(assignedLibraryControl, supplementalLibraryControl));

        assertTrue(scopeService.visibleLibraryControls().contains(supplementalLibraryControl));
        assertTrue(scopeService.canUseLibraryControl(supplementalLibraryControl));
    }

    @Test
    void departmentHeadCannotUseAssignedGlobalPolicyToCreateOrganizationControls() {
        setContext(UserRoleType.DEPT_HEAD, 11L, 1L, Set.of(20L));
        Policy assignedPolicy = new Policy();
        assignedPolicy.setPolicyId(42L);

        assertFalse(scopeService.canUsePolicyForCustomControl(assignedPolicy));
    }

    @Test
    void organizationAdminCannotManageAnotherOrganizationsPolicy() {
        setContext(UserRoleType.ORG_ADMIN, 10L, 1L, Set.of());
        Organization otherOrganization = Organization.builder().id(2L).build();
        Policy policy = new Policy();
        policy.setOrganization(otherOrganization);

        assertFalse(scopeService.canManagePolicy(policy));
    }

    @Test
    void departmentHeadCanManageOnlyTheirOwnOrganizationPolicy() {
        setContext(UserRoleType.DEPT_HEAD, 11L, 1L, Set.of(20L));
        Organization organization = Organization.builder().id(1L).build();
        User creator = User.builder().userId(11L).build();
        Policy ownPolicy = new Policy();
        ownPolicy.setOrganization(organization);
        ownPolicy.setCreatedBy(creator);

        User otherCreator = User.builder().userId(12L).build();
        Policy otherPolicy = new Policy();
        otherPolicy.setOrganization(organization);
        otherPolicy.setCreatedBy(otherCreator);

        assertTrue(scopeService.canManagePolicy(ownPolicy));
        assertFalse(scopeService.canManagePolicy(otherPolicy));
    }

    private void setContext(
            UserRoleType role,
            Long userId,
            Long organizationId,
            Set<Long> departmentIds
    ) {
        AuthorizationContext context = AuthorizationContext.builder()
                .roles(EnumSet.of(role))
                .userId(userId)
                .organizationId(organizationId)
                .departmentIds(departmentIds)
                .active(true)
                .build();
        when(authorizationService.getCurrentContext()).thenReturn(context);
        lenient().when(authorizationService.getCurrentUserId()).thenReturn(userId);
    }

    private DashboardControlProjection dashboardControlRow(
            Long controlId, Long criteriaId, Long familyId
    ) {
        return dashboardControlRow(controlId, criteriaId, familyId, null);
    }

    private DashboardControlProjection dashboardControlRow(
            Long controlId, Long criteriaId, Long familyId, Long policyId
    ) {
        DashboardControlProjection row = mock(DashboardControlProjection.class);
        when(row.getControlId()).thenReturn(controlId);
        when(row.getCriteriaId()).thenReturn(criteriaId);
        when(row.getFamilyId()).thenReturn(familyId);
        when(row.getPolicyId()).thenReturn(policyId);
        return row;
    }

    private DashboardCatalogProjection dashboardCatalogEntry(Long id) {
        DashboardCatalogProjection entry = mock(DashboardCatalogProjection.class);
        when(entry.getId()).thenReturn(id);
        return entry;
    }

    private DashboardCatalogProjection dashboardCatalogEntryWithCreator(
            Long id, Long creatorId
    ) {
        DashboardCatalogProjection entry = dashboardCatalogEntry(id);
        when(entry.getCreatedByUserId()).thenReturn(creatorId);
        return entry;
    }

    private DashboardCatalogProjection dashboardCatalogCreator(Long creatorId) {
        DashboardCatalogProjection entry = mock(DashboardCatalogProjection.class);
        when(entry.getCreatedByUserId()).thenReturn(creatorId);
        return entry;
    }
}
