package eu.oberon.oss.app.aw;

import eu.oberon.oss.app.aw.auth.AuthApiClient;
import eu.oberon.oss.app.aw.auth.AuthApiClient.PasswordValidatorParameters;
import eu.oberon.oss.app.aw.auth.AuthApiClient.TokenResponse;
import eu.oberon.oss.app.aw.auth.AuthApiClient.UserProfile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.client.HttpClientErrorException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class AnsibleWizardGUITests {

    private static final String USERNAME = "alice";
    private static final String CSRF_TOKEN = "csrfToken";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthApiClient authApiClient;

    @BeforeEach
    void returnExistingProfilesByDefault() {
        when(authApiClient.getProfile(anyString())).thenReturn(new UserProfile("Ada", "Lovelace", "ada@example.org"));
    }

    @Test
    void anonymousHomeShowsLandingPageBeforeLoginIsSelected() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("welcome"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(">Login</a>")))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("Sign in with your account credentials."))))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("name=\"password\""))));
    }

    @Test
    void regularLoginStoresTokenOnlyInServerSession() throws Exception {
        when(authApiClient.login(USERNAME, "password"))
                .thenReturn(new TokenResponse("regular-token", "Bearer", 900, false));
        MvcResult loginPage = mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(view().name("login"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("V0.0.1-SNAPSHOT")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(">Login</a>")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data-password-visibility=\"password\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("title=\"Hold to show password\" tabindex=\"-1\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("password-visibility.js")))
                .andReturn();
        String csrfToken = csrfToken(loginPage);

        MvcResult loginResult = mockMvc.perform(post("/login")
                        .session(session(loginPage))
                        .param("username", USERNAME)
                        .param("password", "password")
                        .param(CSRF_TOKEN, csrfToken))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        MockHttpSession authenticatedSession = session(loginResult);
        assertNotNull(authenticatedSession);
        assertEquals("regular-token", authenticatedSession.getAttribute("accessToken"));
        assertFalse((Boolean) authenticatedSession.getAttribute("passwordChangeRequired"));
        mockMvc.perform(get("/").session(authenticatedSession))
                .andExpect(status().isOk())
                .andExpect(view().name("home"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("<summary>alice</summary>")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("id=\"logout-confirmation\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Confirm logout")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data-open-logout")))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("Sign out"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("regular-token"))));
        verify(authApiClient).login(USERNAME, "password");

        mockMvc.perform(post("/logout")
                        .session(authenticatedSession)
                        .param(CSRF_TOKEN, (String) authenticatedSession.getAttribute(CSRF_TOKEN)))
                .andExpect(status().isSeeOther())
                .andExpect(header().string("Location", org.hamcrest.Matchers.endsWith("/")));
        assertTrue(authenticatedSession.isInvalid());
    }

    @Test
    void firstLoginWithMissingProfileRequiresProfileCompletion() throws Exception {
        when(authApiClient.login(USERNAME, "password"))
                .thenReturn(new TokenResponse("regular-token", "Bearer", 900, false));
        when(authApiClient.getProfile("regular-token")).thenReturn(null);
        UserProfile profile = new UserProfile("Ada", "Lovelace", "ada@example.org");
        when(authApiClient.updateProfile("regular-token", profile)).thenReturn(profile);
        MvcResult loginPage = mockMvc.perform(get("/login")).andReturn();
        MvcResult loginResult = mockMvc.perform(post("/login")
                        .session(session(loginPage))
                        .param("username", USERNAME)
                        .param("password", "password")
                        .param(CSRF_TOKEN, csrfToken(loginPage)))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", org.hamcrest.Matchers.endsWith("/profile")))
                .andReturn();
        MockHttpSession authenticatedSession = session(loginResult);

        MvcResult profilePage = mockMvc.perform(get("/profile").session(authenticatedSession))
                .andExpect(status().isOk())
                .andExpect(view().name("user-profile"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Complete your profile")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"firstName\"")))
                .andReturn();

        mockMvc.perform(post("/profile")
                        .session(authenticatedSession)
                        .param("firstName", profile.firstName())
                        .param("lastName", profile.lastName())
                        .param("email", profile.email())
                        .param(CSRF_TOKEN, csrfToken(profilePage)))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", org.hamcrest.Matchers.endsWith("/")));

        assertFalse((Boolean) authenticatedSession.getAttribute("profileCompletionRequired"));
        mockMvc.perform(get("/").session(authenticatedSession))
                .andExpect(status().isOk())
                .andExpect(view().name("home"));
        verify(authApiClient).updateProfile("regular-token", profile);
    }

    @Test
    void regularUserCanChangePasswordFromTheAccountMenu() throws Exception {
        when(authApiClient.login(USERNAME, "password"))
                .thenReturn(new TokenResponse("regular-token", "Bearer", 900, false));
        when(authApiClient.changePassword("regular-token", "current-password", "new-password"))
                .thenReturn(new TokenResponse("replacement-token", "Bearer", 900, false));
        when(authApiClient.getPasswordValidatorParameters("regular-token"))
                .thenReturn(new PasswordValidatorParameters(8, 15, 1, 1, 1, 1,
                        "abcdefghijklmnopqrstuvwxyz", "ABCDEFGHIJKLMNOPQRSTUVWXYZ", "0123456789", "!@#"));
        MvcResult loginPage = mockMvc.perform(get("/login")).andReturn();
        MvcResult loginResult = mockMvc.perform(post("/login")
                        .session(session(loginPage))
                        .param("username", USERNAME)
                        .param("password", "password")
                        .param(CSRF_TOKEN, csrfToken(loginPage)))
                .andReturn();
        MockHttpSession authenticatedSession = session(loginResult);

        mockMvc.perform(get("/").session(authenticatedSession))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Change password")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("href=\"/password-change\"")));
        MvcResult passwordPage = mockMvc.perform(get("/password-change").session(authenticatedSession))
                .andExpect(status().isOk())
                .andExpect(view().name("password-change"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Update your account password.")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data-password-visibility=\"currentPassword\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data-password-visibility=\"newPassword\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data-password-visibility=\"confirmPassword\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("title=\"Hold to show password\" tabindex=\"-1\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("class=\"password-change-cancel\" href=\"/\">Cancel</a>")))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("password-change-logout"))))
                .andReturn();

        MvcResult changeResult = mockMvc.perform(post("/password-change")
                        .session(authenticatedSession)
                        .param("currentPassword", "current-password")
                        .param("newPassword", "new-password")
                        .param("confirmPassword", "new-password")
                        .param(CSRF_TOKEN, csrfToken(passwordPage)))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        MockHttpSession updatedSession = session(changeResult);
        assertEquals("replacement-token", updatedSession.getAttribute("accessToken"));
        assertFalse((Boolean) updatedSession.getAttribute("passwordChangeRequired"));
        verify(authApiClient).changePassword("regular-token", "current-password", "new-password");
    }

    @Test
    void forcedPasswordChangeReplacesTheRestrictedToken() throws Exception {
        when(authApiClient.login(USERNAME, "temporary"))
                .thenReturn(new TokenResponse("restricted-token", "Bearer", 900, true));
        when(authApiClient.changePassword("restricted-token", "temporary", "new-password"))
                .thenReturn(new TokenResponse("fresh-token", "Bearer", 900, false));
        when(authApiClient.getPasswordValidatorParameters("restricted-token"))
                .thenReturn(new PasswordValidatorParameters(9, 20, 2, 3, 4, 5,
                        "abcdefghijklmnopqrstuvwxyz", "ABCDEFGHIJKLMNOPQRSTUVWXYZ", "0123456789", "!@#"));
        MvcResult loginPage = mockMvc.perform(get("/login")).andReturn();
        MvcResult loginResult = mockMvc.perform(post("/login")
                        .session(session(loginPage))
                        .param("username", USERNAME)
                        .param("password", "temporary")
                        .param(CSRF_TOKEN, csrfToken(loginPage)))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        MockHttpSession restrictedSession = session(loginResult);
        assertEquals("restricted-token", restrictedSession.getAttribute("accessToken"));
        assertTrue((Boolean) restrictedSession.getAttribute("passwordChangeRequired"));

        MvcResult passwordPage = mockMvc.perform(get("/password-change").session(restrictedSession))
                .andExpect(status().isOk())
                .andExpect(view().name("password-change"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("<span>9</span> and")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("<span>20</span> characters")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Minimum lowercase characters: <span>2</span>")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Minimum uppercase characters: <span>3</span>")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Minimum numeric characters: <span>4</span>")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Minimum special characters: <span>5</span>")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("<output class=\"requirement-indicator\" aria-label=\"Not satisfied\">✗</output>")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("<summary>alice</summary>")))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("Sign out"))))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("id=\"change-password-submit\" type=\"submit\" disabled")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("class=\"secondary password-change-logout\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("type=\"button\" data-open-logout>Logout")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("</button>")))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("password-change-cancel"))))
                .andReturn();
        MvcResult passwordResult = mockMvc.perform(post("/password-change")
                        .session(restrictedSession)
                        .param("currentPassword", "temporary")
                        .param("newPassword", "new-password")
                        .param("confirmPassword", "new-password")
                        .param(CSRF_TOKEN, csrfToken(passwordPage)))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        MockHttpSession freshSession = session(passwordResult);
        assertNotNull(freshSession);
        assertEquals("fresh-token", freshSession.getAttribute("accessToken"));
        assertFalse((Boolean) freshSession.getAttribute("passwordChangeRequired"));
        mockMvc.perform(get("/").session(freshSession))
                .andExpect(status().isOk())
                .andExpect(view().name("home"));
        verify(authApiClient).changePassword("restricted-token", "temporary", "new-password");
        verify(authApiClient).getPasswordValidatorParameters("restricted-token");
    }

    @Test
    void invalidCsrfTokenDoesNotCallAuthenticationService() throws Exception {
        MvcResult loginPage = mockMvc.perform(get("/login")).andReturn();

        mockMvc.perform(post("/login")
                        .session(session(loginPage))
                        .param("username", USERNAME)
                        .param("password", "password")
                        .param(CSRF_TOKEN, "invalid"))
                .andExpect(status().isForbidden())
                .andExpect(view().name("login"));

        verifyNoInteractions(authApiClient);
    }

    @Test
    void policyFailureIsExplainedWithoutDiscardingTheForcedChangeSession() throws Exception {
        when(authApiClient.login(USERNAME, "temporary"))
                .thenReturn(new TokenResponse("restricted-token", "Bearer", 900, true));
        when(authApiClient.changePassword("restricted-token", "temporary", "weak"))
                .thenThrow(new HttpClientErrorException(HttpStatus.UNPROCESSABLE_ENTITY));
        MvcResult loginPage = mockMvc.perform(get("/login")).andReturn();
        MvcResult loginResult = mockMvc.perform(post("/login")
                        .session(session(loginPage))
                        .param("username", USERNAME)
                        .param("password", "temporary")
                        .param(CSRF_TOKEN, csrfToken(loginPage)))
                .andReturn();
        MockHttpSession restrictedSession = session(loginResult);
        MvcResult passwordPage = mockMvc.perform(get("/password-change").session(restrictedSession)).andReturn();

        mockMvc.perform(post("/password-change")
                        .session(restrictedSession)
                        .param("currentPassword", "temporary")
                        .param("newPassword", "weak")
                        .param("confirmPassword", "weak")
                        .param(CSRF_TOKEN, csrfToken(passwordPage)))
                .andExpect(status().isOk())
                .andExpect(view().name("password-change"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("does not meet the configured password policy")));

        assertEquals("restricted-token", restrictedSession.getAttribute("accessToken"));
    }

    private static MockHttpSession session(MvcResult result) {
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private static String csrfToken(MvcResult result) {
        assertNotNull(result.getModelAndView());
        return (String) result.getModelAndView().getModel().get(CSRF_TOKEN);
    }

}
