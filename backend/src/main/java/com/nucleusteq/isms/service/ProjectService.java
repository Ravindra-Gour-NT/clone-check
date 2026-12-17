package com.nucleusteq.isms.service;

import com.nucleusteq.isms.dto.ProjectResponseDto;
import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.Project;
import com.nucleusteq.isms.model.Organization;
import com.nucleusteq.isms.model.ProjectTemplate;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.security.AuthorizationContext;
import com.nucleusteq.isms.enums.UserRoleType;
import com.nucleusteq.isms.enums.ProjectStatus;
import com.nucleusteq.isms.repository.ProjectRepository;
import lombok.RequiredArgsConstructor;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final AuthorizationService authorizationService;

    @Transactional(readOnly = true)
    public Page<ProjectResponseDto> getProjects(
            Long requestedOrganizationId,
            int page,
            int size,
            String searchTerm,
            String statusFilter
    ) {
        authorizationService.validateAnyRole(
                UserRoleType.PORTAL_ADMIN,
                UserRoleType.ORG_ADMIN
        );

        AuthorizationContext context = authorizationService.getCurrentContext();
        Long organizationId;
        if (context.hasRole(UserRoleType.PORTAL_ADMIN)) {
            organizationId = requestedOrganizationId;
        } else {
            organizationId = context.getOrganizationId();
            if (organizationId == null) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Organization Admin has no organization assigned"
                );
            }
            if (requestedOrganizationId != null) {
                authorizationService.validateOrganizationAccess(requestedOrganizationId);
            }
        }

        PageRequest pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "createdAt")
        );
        String normalizedSearch = searchTerm == null || searchTerm.isBlank()
                ? null
                : searchTerm.trim().toLowerCase(Locale.ROOT);
        Page<Project> projects;
        if (normalizedSearch == null && "ALL".equals(statusFilter)) {
            projects = organizationId == null
                    ? projectRepository.findAll(pageable)
                    : projectRepository.findByOrganizationId(organizationId, pageable);
        } else if (normalizedSearch == null && "ACTIVE".equals(statusFilter)) {
            projects = organizationId == null
                    ? projectRepository.findByStatus("ACTIVE", pageable)
                    : projectRepository.findByOrganizationIdAndStatus(
                            organizationId,
                            "ACTIVE",
                            pageable
                    );
        } else if (normalizedSearch == null && "INACTIVE".equals(statusFilter)) {
            projects = organizationId == null
                    ? projectRepository.findByStatusNot("ACTIVE", pageable)
                    : projectRepository.findByOrganizationIdAndStatusNot(
                            organizationId,
                            "ACTIVE",
                            pageable
                    );
        } else {
            projects = projectRepository.findAll(
                    projectFilterSpecification(organizationId, normalizedSearch, statusFilter),
                    pageable
            );
        }
        return projects.map(this::mapToDto);
    }

    private Specification<Project> projectFilterSpecification(
            Long organizationId,
            String term,
            String statusFilter
    ) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> filters = new ArrayList<>();
            if (organizationId != null) {
                filters.add(criteriaBuilder.equal(
                        root.get("organization").get("id"),
                        organizationId
                ));
            }
            if ("ACTIVE".equals(statusFilter)) {
                filters.add(criteriaBuilder.equal(root.get("status"), "ACTIVE"));
            } else if ("INACTIVE".equals(statusFilter)) {
                filters.add(criteriaBuilder.notEqual(root.get("status"), "ACTIVE"));
            }

            if (term == null) {
                return criteriaBuilder.and(filters.toArray(new Predicate[0]));
            }

            Join<Project, Organization> organization =
                    root.join("organization", JoinType.LEFT);
            Join<Project, ProjectTemplate> template =
                    root.join("template", JoinType.LEFT);
            Join<Project, User> creator =
                    root.join("createdBy", JoinType.LEFT);
            String pattern = "%" + term + "%";

            filters.add(criteriaBuilder.or(
                    criteriaBuilder.like(criteriaBuilder.lower(root.get("name")), pattern),
                    criteriaBuilder.like(criteriaBuilder.lower(root.get("status")), pattern),
                    criteriaBuilder.like(criteriaBuilder.lower(organization.get("name")), pattern),
                    criteriaBuilder.like(criteriaBuilder.lower(template.get("name")), pattern),
                    criteriaBuilder.like(criteriaBuilder.lower(creator.get("firstName")), pattern),
                    criteriaBuilder.like(criteriaBuilder.lower(creator.get("middleName")), pattern),
                    criteriaBuilder.like(criteriaBuilder.lower(creator.get("lastName")), pattern),
                    criteriaBuilder.like(
                            criteriaBuilder.lower(criteriaBuilder.concat(
                                    criteriaBuilder.concat(creator.get("firstName"), " "),
                                    creator.get("lastName")
                            )),
                            pattern
                    )
            ));

            return criteriaBuilder.and(filters.toArray(new Predicate[0]));
        };
    }

    @Transactional(readOnly = true)
    public ProjectResponseDto getProjectById(Long id) {
        authorizationService.validateAnyRole(
                UserRoleType.PORTAL_ADMIN,
                UserRoleType.ORG_ADMIN
        );

        Project project =
                projectRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Project not found with id: "
                                                + id
                                ));

        authorizationService.validateOrganizationAccess(project.getOrganization().getId());
        return mapToDto(project);
    }

    private ProjectResponseDto mapToDto(
            Project project
    ) {

        return ProjectResponseDto.builder()
                .id(project.getId())

                .organizationId(
                        project.getOrganization().getId()
                )
                .organizationName(
                        project.getOrganization().getName()
                )

                .templateId(
                        project.getTemplate() != null ? project.getTemplate().getId() : null
                )
                .templateName(
                        project.getTemplate() != null ? project.getTemplate().getName() : null
                )

                .name(project.getName())
                .status(ProjectStatus.fromStoredValue(project.getStatus()).name())

                .createdByUserId(
                        project.getCreatedBy().getUserId()
                )
                .createdByUserName(
                        project.getCreatedBy().getFullName()
                )

                .createdAt(project.getCreatedAt())
                .updatedAt(project.getUpdatedAt())
                .build();
    }
}