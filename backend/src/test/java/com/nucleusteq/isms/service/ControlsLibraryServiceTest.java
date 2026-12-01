package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.template.ControlSummaryDto;
import com.nucleusteq.isms.model.Control;
import com.nucleusteq.isms.model.ControlFamilies;
import com.nucleusteq.isms.model.ControlsLibrary;
import com.nucleusteq.isms.model.Department;
import com.nucleusteq.isms.model.Organization;
import com.nucleusteq.isms.model.Policy;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.repository.ControlsLibraryRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ControlsLibraryServiceTest {

    @Mock
    private ControlsLibraryRepository controlsLibraryRepository;

    @Mock
    private OrganizationCatalogScopeService catalogScope;

    @InjectMocks
    private ControlsLibraryService controlsLibraryService;

    @Test
    void listGlobalWithoutFrameworkReturnsWholeGlobalCatalog() {
        when(catalogScope.visibleLibraryControls())
                .thenReturn(List.of(control(1L, null)));

        List<ControlSummaryDto> result = controlsLibraryService.listGlobal(" ");

        assertEquals(1, result.size());
        assertEquals("CC-1", result.get(0).getCode());
        verify(controlsLibraryRepository, never()).findAll();
    }

    @Test
    void listGlobalFiltersByFramework() {
        when(catalogScope.visibleLibraryControls())
                .thenReturn(List.of(control(1L, null)));

        assertEquals(1, controlsLibraryService.listGlobal(" SOC2 ").size());
    }

    @Test
    void resolveReturnsControlsWhenAllIdsAreGlobal() {
        when(controlsLibraryRepository.findAllById(Set.of(1L, 2L)))
                .thenReturn(List.of(control(1L, null), control(2L, null)));

        assertEquals(2, controlsLibraryService.resolveGlobalControls(List.of(1L, 2L, 2L)).size());
    }

    @Test
    void resolveRejectsUnknownIds() {
        when(controlsLibraryRepository.findAllById(Set.of(1L, 999L)))
                .thenReturn(List.of(control(1L, null)));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> controlsLibraryService.resolveGlobalControls(List.of(1L, 999L)));
        assertTrue(ex.getMessage().contains("999"));
    }

    @Test
    void resolveRejectsOrganizationSpecificControls() {
        Organization org = new Organization();
        when(controlsLibraryRepository.findAllById(Set.of(5L)))
                .thenReturn(List.of(control(5L, org)));

        assertThrows(IllegalArgumentException.class,
                () -> controlsLibraryService.resolveGlobalControls(List.of(5L)));
    }

    @Test
    void resolveEmptyListDoesNotQuery() {
        assertTrue(controlsLibraryService.resolveGlobalControls(List.of()).isEmpty());
        verify(controlsLibraryRepository, never()).findAllById(any());
    }

    @Test
    void syncAddsNewActiveControlToGlobalCatalog() {
        when(controlsLibraryRepository.findByCode("CC1.1")).thenReturn(Optional.empty());

        controlsLibraryService.syncFromControl(mvp1Control("CC1.1", true, "Def"));

        ArgumentCaptor<ControlsLibrary> saved = ArgumentCaptor.forClass(ControlsLibrary.class);
        verify(controlsLibraryRepository).save(saved.capture());
        assertEquals("CC1.1", saved.getValue().getCode());
        assertEquals("SOC2", saved.getValue().getFramework());
        assertEquals("Statement CC1.1", saved.getValue().getName());
        assertEquals("Def", saved.getValue().getDescription());
        assertEquals("Control Environment", saved.getValue().getCategory());
    }

    @Test
    void syncKeepsTenantCreatedControlUnderGlobalPolicyOrganizationOwned() {
        Organization organization = Organization.builder().id(10L).build();
        User creator = User.builder().userId(20L).organization(organization).build();
        Policy globalPolicy = new Policy();
        globalPolicy.setPolicyId(30L);
        Control control = mvp1Control("ORG-CC1", true, null);
        control.setPolicy(globalPolicy);
        control.setCreatedBy(creator);
        when(controlsLibraryRepository.findByCode("ORG-CC1")).thenReturn(Optional.empty());

        controlsLibraryService.syncFromControl(control);

        ArgumentCaptor<ControlsLibrary> saved = ArgumentCaptor.forClass(ControlsLibrary.class);
        verify(controlsLibraryRepository).save(saved.capture());
        assertSame(organization, saved.getValue().getOrganization());
        assertSame(globalPolicy, saved.getValue().getPolicy());
    }

    @Test
    void syncDoesNotPublishDepartmentOwnedControlToOrganizationLibrary() {
        Control control = mvp1Control("DEPT-CC1", true, null);
        control.setDepartmentScopes(List.of(Department.builder().id(10L).build()));

        controlsLibraryService.syncFromControl(control);

        verify(controlsLibraryRepository, never()).findByCode("DEPT-CC1");
        verify(controlsLibraryRepository, never()).save(any());
    }

    @Test
    void syncUpdatesExistingEntryInsteadOfDuplicating() {
        ControlsLibrary existing = control(7L, null);
        existing.setCode("CC1.1");
        when(controlsLibraryRepository.findByCode("CC1.1")).thenReturn(Optional.of(existing));

        controlsLibraryService.syncFromControl(mvp1Control("CC1.1", true, null));

        ArgumentCaptor<ControlsLibrary> saved = ArgumentCaptor.forClass(ControlsLibrary.class);
        verify(controlsLibraryRepository).save(saved.capture());
        assertSame(existing, saved.getValue());
        assertEquals("Statement CC1.1", existing.getDescription());
    }

    @Test
    void syncKeepsExistingEntryWhenControlIsDeactivated() {
        ControlsLibrary existing = control(7L, null);
        when(controlsLibraryRepository.findByCode("CC1.1")).thenReturn(Optional.of(existing));

        controlsLibraryService.syncFromControl(mvp1Control("CC1.1", false, null));

        verify(controlsLibraryRepository).save(existing);
        verify(controlsLibraryRepository, never()).delete(any());
    }

    @Test
    void syncSkipsInactiveControlNotYetInCatalog() {
        when(controlsLibraryRepository.findByCode("CC9.9")).thenReturn(Optional.empty());

        controlsLibraryService.syncFromControl(mvp1Control("CC9.9", false, null));

        verify(controlsLibraryRepository, never()).save(any());
    }

    @Test
    void syncTruncatesLongStatementToNameColumnLength() {
        when(controlsLibraryRepository.findByCode("CC1.2")).thenReturn(Optional.empty());
        Control control = mvp1Control("CC1.2", true, null);
        control.setControlStatement("x".repeat(400));

        controlsLibraryService.syncFromControl(control);

        ArgumentCaptor<ControlsLibrary> saved = ArgumentCaptor.forClass(ControlsLibrary.class);
        verify(controlsLibraryRepository).save(saved.capture());
        assertEquals(255, saved.getValue().getName().length());
        assertEquals(400, saved.getValue().getDescription().length());
    }

    private Control mvp1Control(String code, boolean active, String definition) {
        ControlFamilies family = new ControlFamilies();
        family.setName("Control Environment");
        Control control = new Control();
        control.setControlCode(code);
        control.setControlStatement("Statement " + code);
        control.setControlDefinition(definition);
        control.setControlFamilies(family);
        control.setIsActive(active);
        return control;
    }

    private ControlsLibrary control(Long id, Organization org) {
        return ControlsLibrary.builder()
                .id(id)
                .code("CC-" + id)
                .name("Control " + id)
                .framework("SOC2")
                .organization(org)
                .build();
    }
}
