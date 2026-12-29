package com.nucleusteq.isms.dto.workflow;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request payload for importing a file picked from Google Drive into a project control's evidence drafts.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GoogleDriveImportRequest {

    @NotNull(message = "Evidence point ID is required")
    private Long evidencePointId;

    @NotBlank(message = "Google Drive file ID is required")
    private String fileId;

    @NotBlank(message = "Google Drive access token is required")
    private String accessToken;

    @NotBlank(message = "Evidence comment is required")
    @Size(min = 5, max = 1000, message = "Evidence comment must be between 5 and 1000 characters")
    private String comment;
}
