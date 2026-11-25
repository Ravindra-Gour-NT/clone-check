package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.template.ControlSummaryDto;
import com.nucleusteq.isms.model.ControlsLibrary;
import com.nucleusteq.isms.model.Organization;
import com.nucleusteq.isms.repository.ControlsLibraryRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

    @InjectMocks
    private ControlsLibraryService controlsLibraryService;

    @Test
    void listGlobalWithoutFrameworkReturnsWholeGlobalCatalog() {
        when(controlsLibraryRepository.findByOrganizationIsNullOrderByCodeAsc())
                .thenReturn(List.of(control(1L, null)));

        List<ControlSummaryDto> result = controlsLibraryService.listGlobal(" ");

        assertEquals(1, result.size());
        assertEquals("CC-1", result.get(0).getCode());
        verify(controlsLibraryRepository, never())
                .findByOrganizationIsNullAndFrameworkIgnoreCaseOrderByCodeAsc(any());
    }

    @Test
    void listGlobalFiltersByFramework() {
        when(controlsLibraryRepository.findByOrganizationIsNullAndFrameworkIgnoreCaseOrderByCodeAsc("SOC2"))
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
