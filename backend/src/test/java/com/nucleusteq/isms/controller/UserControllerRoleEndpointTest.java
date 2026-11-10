package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.dto.users.RoleResponse;
import com.nucleusteq.isms.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserControllerRoleEndpointTest {

    private UserService userService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        userService = mock(UserService.class);
        mockMvc = MockMvcBuilders
                .standaloneSetup(new UserController(userService))
                .build();
    }

    @Test
    void getRolesDoesNotTreatRolesAsUserId() throws Exception {
        when(userService.getRoles(18L)).thenReturn(List.of(
                RoleResponse.builder()
                        .id(3L)
                        .name("DEPT_HEAD")
                        .description("Department Head")
                        .build()
        ));

        mockMvc.perform(get("/api/v1/organizations/18/users/roles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(3))
                .andExpect(jsonPath("$[0].name").value("DEPT_HEAD"));

        verify(userService).getRoles(18L);
    }
}
