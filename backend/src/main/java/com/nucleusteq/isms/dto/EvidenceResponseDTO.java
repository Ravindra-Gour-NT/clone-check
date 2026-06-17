package com.nucleusteq.isms.dto;

import lombok.Builder;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@Builder
public class EvidenceResponseDTO {
    private Long id;
    private String fileName;
    private String fileUrl;
    private String description;
    private OffsetDateTime uploadedAt;
}
