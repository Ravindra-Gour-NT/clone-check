package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.DepartmentRequestDto;
import com.nucleusteq.isms.dto.DepartmentResponseDto;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.Department;
import com.nucleusteq.isms.model.Organization;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.repository.DepartmentRepository;
import com.nucleusteq.isms.repository.OrganizationRepository;
import com.nucleusteq.isms.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class DepartmentService {

    private final DepartmentRepository departmentRepository;
    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;

    public DepartmentResponseDto createDepartment(
            DepartmentRequestDto requestDto
    ) {

        Organization organization =
                organizationRepository.findById(
                                requestDto.getOrganizationId()
                        )
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Organization not found with id: "
                                                + requestDto.getOrganizationId()
                                ));

        User headUser = null;

        if (requestDto.getHeadUserId() != null) {

            headUser = userRepository.findById(
                            requestDto.getHeadUserId()
                    )
                    .orElseThrow(() ->
                            new ResourceNotFoundException(
                                    "User not found with id: "
                                            + requestDto.getHeadUserId()
                            ));
        }

        Department department = Department.builder()
                .organization(organization)
                .name(requestDto.getName())
                .headUser(headUser)
                .build();

        Department saved =
                departmentRepository.save(department);

        return mapToDto(saved);
    }

    public List<DepartmentResponseDto> getAllDepartments() {

        return departmentRepository.findAll()
                .stream()
                .map(this::mapToDto)
                .toList();
    }

    public DepartmentResponseDto getDepartmentById(Long id) {

        Department department =
                departmentRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Department not found with id: "
                                                + id
                                ));

        return mapToDto(department);
    }

    public DepartmentResponseDto updateDepartment(
            Long id,
            DepartmentRequestDto requestDto
    ) {

        Department department =
                departmentRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Department not found with id: "
                                                + id
                                ));

        Organization organization =
                organizationRepository.findById(
                                requestDto.getOrganizationId()
                        )
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Organization not found with id: "
                                                + requestDto.getOrganizationId()
                                ));

        User headUser = null;

        if (requestDto.getHeadUserId() != null) {

            headUser = userRepository.findById(
                            requestDto.getHeadUserId()
                    )
                    .orElseThrow(() ->
                            new ResourceNotFoundException(
                                    "User not found with id: "
                                            + requestDto.getHeadUserId()
                            ));
        }

        department.setOrganization(organization);
        department.setName(requestDto.getName());
        department.setHeadUser(headUser);

        Department updated =
                departmentRepository.save(department);

        return mapToDto(updated);
    }

    public void deleteDepartment(Long id) {

        Department department =
                departmentRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Department not found with id: "
                                                + id
                                ));

        departmentRepository.delete(department);
    }

    private DepartmentResponseDto mapToDto(
            Department department
    ) {

        return DepartmentResponseDto.builder()
                .id(department.getId())
                .organizationId(
                        department.getOrganization().getId()
                )
                .organizationName(
                        department.getOrganization().getName()
                )
                .name(department.getName())
                .headUserId(
                        department.getHeadUser() != null
                                ? department.getHeadUser().getUserId()
                                : null
                )
                .headUserName(
                        department.getHeadUser() != null
                                ? department.getHeadUser().getFullName()
                                : null
                )
                .createdAt(department.getCreatedAt())
                .updatedAt(department.getUpdatedAt())
                .build();
    }
}