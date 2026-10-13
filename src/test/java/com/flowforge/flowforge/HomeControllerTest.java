package com.flowforge.flowforge;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.view.InternalResourceViewResolver;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

class HomeControllerTest {

    private final HomeController controller = new HomeController();
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        InternalResourceViewResolver viewResolver = new InternalResourceViewResolver();
        viewResolver.setPrefix("/templates/");
        viewResolver.setSuffix(".html");

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setViewResolvers(viewResolver)
                .build();
    }

    @Test
    void rootEndpointShouldReturnHomeView() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("home"));
    }

    @Test
    void homeEndpointShouldReturnHomeView() throws Exception {
        mockMvc.perform(get("/home"))
                .andExpect(status().isOk())
                .andExpect(view().name("home"));
    }

    @Test
    void loginEndpointShouldReturnLogInView() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(view().name("Log-In"));
    }

    @Test
    void dashboardEndpointShouldReturnRepoDashboardView() throws Exception {
        mockMvc.perform(get("/dashboard"))
                .andExpect(status().isOk())
                .andExpect(view().name("Repo-Dashboard"));
    }

    @Test
    void reposEndpointShouldReturnRepoManagementView() throws Exception {
        mockMvc.perform(get("/repos"))
                .andExpect(status().isOk())
                .andExpect(view().name("Repo-Management"));
    }

    @Test
    void branchesEndpointShouldReturnBranchManagementView() throws Exception {
        mockMvc.perform(get("/branches"))
                .andExpect(status().isOk())
                .andExpect(view().name("Branch-Management"));
    }

    @Test
    void pullsEndpointShouldReturnPullRequestView() throws Exception {
        mockMvc.perform(get("/pulls"))
                .andExpect(status().isOk())
                .andExpect(view().name("Pull-RequestAndMergeSupport"));
    }
}
