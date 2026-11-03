package com.nucleusteq.isms.validation;

import com.nucleusteq.isms.exceptionhandler.DuplicateResourceException;
import com.nucleusteq.isms.repository.DepartmentRepository;
import com.nucleusteq.isms.repository.OrganizationDepartmentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class DepartmentValidation {

    private final DepartmentRepository departmentRepository;
    private final OrganizationDepartmentRepository organizationDepartmentRepository;

    public void validateGlobalNameAvailable(String name) {
        if (departmentRepository.existsGlobalName(name)
                || departmentRepository.existsCustomNameAnywhere(name)) {
            log.warn("Duplicate global department name rejected");
            throw new DuplicateResourceException(
                    "A global department with this name already exists"
            );
        }
    }

    public void validateCustomNameAvailable(Long organizationId, String name) {
        if (organizationDepartmentRepository
                .existsDepartmentNameForOrganization(organizationId, name)) {
            log.warn(
                    "Duplicate custom department name rejected. organizationId={}",
                    organizationId
            );
            throw new DuplicateResourceException(
                    "A department with this name already exists in your organization"
            );
        }
    }

    public void validateGlobalRename(Long departmentId, String name) {
        if (departmentRepository.existsGlobalNameExcludingId(name, departmentId)
                || organizationDepartmentRepository
                        .existsCustomNameConflictForGlobalRename(departmentId, name)) {
            log.warn(
                    "Duplicate global department rename rejected. departmentId={}",
                    departmentId
            );
            throw new DuplicateResourceException(
                    "A department with this name already exists"
            );
        }
    }

    public void validateCustomRename(
            Long organizationId,
            Long departmentId,
            String name
    ) {
        if (organizationDepartmentRepository
                .existsOtherDepartmentNameForOrganization(
                        organizationId,
                        departmentId,
                        name
                )) {
            log.warn(
                    "Duplicate custom department rename rejected. departmentId={}, organizationId={}",
                    departmentId,
                    organizationId
            );
            throw new DuplicateResourceException(
                    "A department with this name already exists in your organization"
            );
        }
    }
}
