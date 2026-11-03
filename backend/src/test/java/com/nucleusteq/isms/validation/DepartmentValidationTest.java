package com.nucleusteq.isms.validation;

import com.nucleusteq.isms.exceptionhandler.DuplicateResourceException;
import com.nucleusteq.isms.repository.DepartmentRepository;
import com.nucleusteq.isms.repository.OrganizationDepartmentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DepartmentValidationTest {

    @Mock
    private DepartmentRepository departmentRepository;

    @Mock
    private OrganizationDepartmentRepository organizationDepartmentRepository;

    @InjectMocks
    private DepartmentValidation departmentValidation;

    @Test
    void allowsAvailableGlobalName() {
        when(departmentRepository.existsGlobalName("IT")).thenReturn(false);
        when(departmentRepository.existsCustomNameAnywhere("IT")).thenReturn(false);

        departmentValidation.validateGlobalNameAvailable("IT");

        verify(departmentRepository).existsGlobalName("IT");
        verify(departmentRepository).existsCustomNameAnywhere("IT");
    }

    @Test
    void rejectsGlobalNameUsedByAnotherDepartment() {
        when(departmentRepository.existsGlobalNameExcludingId("HR", 4L))
                .thenReturn(true);

        assertThrows(
                DuplicateResourceException.class,
                () -> departmentValidation.validateGlobalRename(4L, "HR")
        );
        verify(organizationDepartmentRepository, never())
                .existsCustomNameConflictForGlobalRename(anyLong(), anyString());
    }

    @Test
    void rejectsCustomNameUsedInOrganization() {
        when(organizationDepartmentRepository
                .existsDepartmentNameForOrganization(9L, "Finance"))
                .thenReturn(true);

        assertThrows(
                DuplicateResourceException.class,
                () -> departmentValidation.validateCustomNameAvailable(9L, "Finance")
        );
    }

    @Test
    void rejectsCustomRenameToAnotherMappedDepartmentName() {
        when(organizationDepartmentRepository
                .existsOtherDepartmentNameForOrganization(9L, 4L, "it"))
                .thenReturn(true);

        assertThrows(
                DuplicateResourceException.class,
                () -> departmentValidation.validateCustomRename(9L, 4L, "it")
        );
    }

    @Test
    void rejectsGlobalRenameConflictingWithCustomDepartmentInMappedOrganization() {
        when(departmentRepository.existsGlobalNameExcludingId("Operations", 4L))
                .thenReturn(false);
        when(organizationDepartmentRepository
                .existsCustomNameConflictForGlobalRename(4L, "Operations"))
                .thenReturn(true);

        assertThrows(
                DuplicateResourceException.class,
                () -> departmentValidation.validateGlobalRename(4L, "Operations")
        );
    }
}
