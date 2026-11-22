package com.flowforge.flowforge;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import com.flowforge.flowforge.model.SystemRole;
import com.flowforge.flowforge.model.User;
import com.flowforge.flowforge.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
public class WebFlowIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        if (userRepository.findByUsername("teamlead").isEmpty()) {
            userRepository.save(new User(
                    "teamlead",
                    "teamlead@flowforge.dev",
                    passwordEncoder.encode("Password123!"),
                    SystemRole.TEAM_LEAD));
        }
    }

    @Test
    void testGetLogin() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(view().name("Log-In"));
    }

    @Test
    void testGetRegister() throws Exception {
        mockMvc.perform(get("/register"))
                .andExpect(status().isOk())
                .andExpect(view().name("register"));
    }

    @Test
    void testFullAuthenticatedNavigation() throws Exception {
        // 1. Authenticate with teamlead
        MvcResult loginResult = mockMvc.perform(post("/login")
                        .param("username", "teamlead")
                        .param("password", "Password123!"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession();

        // 2. View Dashboard
        mockMvc.perform(get("/dashboard").session(session))
                .andExpect(status().isOk())
                .andExpect(view().name("Repo-Dashboard"));

        // 3. View Repositories
        mockMvc.perform(get("/repos").session(session))
                .andExpect(status().isOk())
                .andExpect(view().name("Repo-Management"));

        // 4. View Branches
        mockMvc.perform(get("/branches").session(session))
                .andExpect(status().isOk())
                .andExpect(view().name("Branch-Management"));

        // 5. View Pull Requests
        mockMvc.perform(get("/pulls").session(session))
                .andExpect(status().isOk())
                .andExpect(view().name("Pull-RequestAndMergeSupport"));
    }

    @Test
    void testRegisterNewAccount() throws Exception {
        String uniqueUser = "user_" + System.currentTimeMillis();
        mockMvc.perform(post("/register")
                        .param("username", uniqueUser)
                        .param("email", uniqueUser + "@flowforge.dev")
                        .param("password", "Password123!")
                        .param("confirmPassword", "Password123!"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?registered=true"));

        MvcResult loginResult = mockMvc.perform(post("/login")
                        .param("username", uniqueUser)
                        .param("password", "Password123!"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession();

        mockMvc.perform(get("/dashboard").session(session))
                .andExpect(status().isOk())
                .andExpect(view().name("Repo-Dashboard"));
    }
}
