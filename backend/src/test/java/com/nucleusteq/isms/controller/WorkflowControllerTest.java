package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.scoping.ProjectControlDto;
import com.nucleusteq.isms.dto.workflow.*;
import com.nucleusteq.isms.exceptionhandler.GlobalExceptionHandler;
import com.nucleusteq.isms.service.WorkflowFsmService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class WorkflowControllerTest {

    @Mock
    private WorkflowFsmService workflowService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new WorkflowController(workflowService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void orgReviewAccept_returns200() throws Exception {
        when(workflowService.orgReviewAccept(eq(10L), eq(50L), any()))
                .thenReturn(ProjectControlDto.builder().id(50L).currentStatus("INTERNAL_ACCEPTED").build());

        mockMvc.perform(post("/api/v1/projects/10/controls/50/org-review/accept"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentStatus").value("INTERNAL_ACCEPTED"));
    }

    @Test
    void orgReviewReject_withoutBody_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/projects/10/controls/50/org-review/reject"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void startExternalReview_returns200() throws Exception {
        when(workflowService.startExternalReview(eq(10L), eq(50L), any()))
                .thenReturn(ProjectControlDto.builder().id(50L).currentStatus("EXTERNAL_REVIEW").build());

        mockMvc.perform(post("/api/v1/projects/10/controls/50/external-review/start"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentStatus").value("EXTERNAL_REVIEW"));
    }

    @Test
    void getQueue_parsesStageAndReturnsList() throws Exception {
        when(workflowService.getQueue(com.nucleusteq.isms.enums.WorkflowQueueStage.ORG_REVIEW, 3L))
                .thenReturn(List.of(ProjectControlDto.builder().id(50L).currentStatus("ORG_REVIEW").build()));

        mockMvc.perform(get("/api/v1/workflow/queue").param("stage", "ORG_REVIEW").param("organizationId", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].currentStatus").value("ORG_REVIEW"));
    }

    @Test
    void concurrentUpdate_returns409() throws Exception {
        when(workflowService.startExternalReview(eq(10L), eq(50L), any()))
                .thenThrow(new org.springframework.orm.ObjectOptimisticLockingFailureException(
                        com.nucleusteq.isms.model.ProjectControl.class, 50L));

        mockMvc.perform(post("/api/v1/projects/10/controls/50/external-review/start"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void getQueue_withoutStage_returns400() throws Exception {
        mockMvc.perform(get("/api/v1/workflow/queue"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void uploadEvidence_withoutFile_returns400() throws Exception {
        mockMvc.perform(multipart("/api/v1/projects/10/controls/50/evidence/upload"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void wrongHttpMethod_returns405() throws Exception {
        mockMvc.perform(delete("/api/v1/workflow/queue").param("stage", "ORG_REVIEW"))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void getQueue_unknownStage_returns400() throws Exception {
        mockMvc.perform(get("/api/v1/workflow/queue").param("stage", "NOPE"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void assignCollector_returns200() throws Exception {
        ProjectControlDto dto = ProjectControlDto.builder().id(50L).currentStatus("ALLOCATED_COLLECTOR").build();
        when(workflowService.assignCollector(eq(10L), eq(50L), any(CollectorAssignRequest.class))).thenReturn(dto);

        mockMvc.perform(post("/api/v1/projects/10/controls/50/assign-collector")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "collectorUserId": 20 }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.currentStatus").value("ALLOCATED_COLLECTOR"));
    }

    @Test
    void submitEvidence_returns200() throws Exception {
        ProjectControlDto dto = ProjectControlDto.builder().id(50L).currentStatus("SUBMITTED").build();
        when(workflowService.submitEvidence(eq(10L), eq(50L), any(EvidenceSubmitRequest.class))).thenReturn(dto);

        mockMvc.perform(post("/api/v1/projects/10/controls/50/submit-evidence")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fileUrl": "https://storage.example.com/ev.pdf",
                                  "fileName": "ev.pdf",
                                  "description": "Quarterly access review export"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentStatus").value("SUBMITTED"));
    }

    @Test
    void getMyTasks_returns200() throws Exception {
        when(workflowService.getMyTasks()).thenReturn(List.of(
                ProjectControlDto.builder().id(50L).controlCode("CC1.1").build()));

        mockMvc.perform(get("/api/v1/tasks/my"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].controlCode").value("CC1.1"));
    }

    @Test
    void getControlTimeline_returns200() throws Exception {
        when(workflowService.getControlTimeline(10L, 50L)).thenReturn(List.of(
                StatusHistoryDto.builder().id(1L).fromStatus("ALLOCATED_DEPT").toStatus("ALLOCATED_COLLECTOR").build()));

        mockMvc.perform(get("/api/v1/projects/10/controls/50/timeline"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].toStatus").value("ALLOCATED_COLLECTOR"));
    }
}
