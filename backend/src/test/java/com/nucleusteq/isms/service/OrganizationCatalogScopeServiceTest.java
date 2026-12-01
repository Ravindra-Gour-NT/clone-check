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
        when(controlRepository.findAllWithAssociations())
                .thenReturn(List.of(globalControl, organizationControl));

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

        assertFalse(scopeService.canViewPolicy(organizationPolicy));
        assertFalse(scopeService.canViewControl(organizationControl));
        assertFalse(scopeService.canViewCriteria(organizationCriteria));
        assertFalse(scopeService.canViewFamily(organizationFamily));
        assertFalse(scopeService.canManagePolicy(organizationPolicy));
        assertFalse(scopeService.canManageControl(organizationControl));
        assertFalse(scopeService.canManageCriteria(organizationCriteria));
        assertFalse(scopeService.canManageFamily(organizationFamily));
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
        verify(criteriaRepository, never()).findByPolicyIdsWithAssociations(anyCollection());
        verify(controlFamiliesRepository, never()).findByPolicyIdsWithAssociations(anyCollection());
        verify(controlsLibraryRepository, never())
                .findByOrganization_IdOrderByCodeAsc(1L);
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
}
