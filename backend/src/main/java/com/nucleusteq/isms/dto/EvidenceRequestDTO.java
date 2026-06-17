package com.nucleusteq.isms.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Data;
import org.springframework.web.multipart.MultipartFile;

@Data
@Builder
public class EvidenceRequestDTO {
    @NotNull(message = "ProjectControl Id is required")
    private Long projectControlId;
    @NotNull(message = "Organization Id is required")
    private Long organizationId;

    private String fileName;
    @NotNull(message = "File is required")
    private MultipartFile file;
    private String description;
    private Long uploadedByUserId;
}
