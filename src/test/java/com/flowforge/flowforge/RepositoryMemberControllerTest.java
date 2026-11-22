package com.flowforge.flowforge;

import com.flowforge.flowforge.model.*;
import com.flowforge.flowforge.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class RepositoryMemberControllerTest {

    private MockMvc mockMvc;
    private RepoService repoService;
    private MockHttpSession session;

    @BeforeEach
    void setUp() {
        repoService = mock(RepoService.class);
        UserService userService = mock(UserService.class);
        BranchService branchService = mock(BranchService.class);
        PullRequestService pullRequestService = mock(PullRequestService.class);
        ActivityLogService activityLogService = mock(ActivityLogService.class);
        NotificationService notificationService = mock(NotificationService.class);
        HomeController controller = new HomeController(userService, repoService, branchService,
                pullRequestService, activityLogService, notificationService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();

        User teamLead = mock(User.class);
        when(teamLead.getRole()).thenReturn(SystemRole.TEAM_LEAD);
        session = new MockHttpSession();
        session.setAttribute("user", teamLead);
    }

    @Test
    void addMemberPostReturnsSuccessRedirect() throws Exception {
        mockMvc.perform(post("/repos/10/members/add")
                        .session(session)
                        .param("username", "developer")
                        .param("role", "CONTRIBUTOR"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/repos"));

        verify(repoService).addMember(eq(10L), eq("developer"),
                eq(RepositoryRole.CONTRIBUTOR), any(User.class));
    }

    @Test
    void updateMemberRolePostReturnsSuccessRedirect() throws Exception {
        mockMvc.perform(post("/repos/10/members/20/role")
                        .session(session)
                        .param("role", "MAINTAINER"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/repos"));

        verify(repoService).updateMemberRole(eq(10L), eq(20L),
                eq(RepositoryRole.MAINTAINER), any(User.class));
    }

    @Test
    void removeMemberPostReturnsSuccessRedirect() throws Exception {
        mockMvc.perform(post("/repos/10/members/20/remove")
                        .session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/repos"));

        verify(repoService).removeMember(eq(10L), eq(20L), any(User.class));
    }

    @Test
    void unauthorizedMemberActionShowsErrorMessage() throws Exception {
        doThrow(new SecurityException("Only a TEAM_LEAD may manage repository members."))
                .when(repoService).removeMember(eq(10L), eq(20L), any(User.class));

        mockMvc.perform(post("/repos/10/members/20/remove")
                        .session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/repos"))
                .andExpect(flash().attribute("errorMessage",
                        "Only a TEAM_LEAD may manage repository members."));
    }
}
