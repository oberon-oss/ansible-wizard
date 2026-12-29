package eu.oberon.oss.app.aw;

import eu.oberon.oss.app.aw.auth.AuthApiClient;
import eu.oberon.oss.app.aw.auth.AuthApiClient.*;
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

import java.util.List;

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
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data-open-profile-settings")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("id=\"profile-settings-dialog\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"firstName\" type=\"text\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("value=\"Ada\"")))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("admin-sidebar"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("Sign out"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("regular-token"))));
        verify(authApiClient).login(USERNAME, "password");

        UserProfile updatedProfile = new UserProfile("Augusta", "King", "augusta@example.org");
        when(authApiClient.updateProfile("regular-token", updatedProfile)).thenReturn(updatedProfile);
        mockMvc.perform(post("/profile/settings")
                        .session(authenticatedSession)
                        .param("firstName", updatedProfile.firstName())
                        .param("lastName", updatedProfile.lastName())
                        .param("email", updatedProfile.email())
                        .param(CSRF_TOKEN, (String) authenticatedSession.getAttribute(CSRF_TOKEN)))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", org.hamcrest.Matchers.endsWith("/")));
        verify(authApiClient).updateProfile("regular-token", updatedProfile);

        mockMvc.perform(post("/admin/settings/argon")
                        .session(authenticatedSession)
                        .param("argon2_type", "Argon2id")
                        .param("argon2_version", "v1.3")
                        .param("argon2_iterations", "20")
                        .param("argon2_memory_limit", "1024")
                        .param("argon2_parallelism", "8")
                        .param("argon2_salt_length", "16")
                        .param("argon2_hash_length", "32")
                        .param("argon2_character_set", "UTF-8")
                        .param(CSRF_TOKEN, (String) authenticatedSession.getAttribute(CSRF_TOKEN)))
                .andExpect(status().isForbidden());
        verify(authApiClient, never()).updateArgon2Settings(anyString(), any(Argon2Settings.class));

        mockMvc.perform(post("/admin/users/create")
                        .session(authenticatedSession)
                        .param(CSRF_TOKEN, (String) authenticatedSession.getAttribute(CSRF_TOKEN)))
                .andExpect(status().isForbidden());
        verify(authApiClient, never()).createUser(anyString(), anyString(), anyString(), any(CreateUserRequest.class));

        mockMvc.perform(post("/logout")
                        .session(authenticatedSession)
                        .param(CSRF_TOKEN, (String) authenticatedSession.getAttribute(CSRF_TOKEN)))
                .andExpect(status().isSeeOther())
                .andExpect(header().string("Location", org.hamcrest.Matchers.endsWith("/")));
        assertTrue(authenticatedSession.isInvalid());
    }

    @Test
    void userAdminSeesSidebarOptionsAndSettingsDialogs() throws Exception {
        when(authApiClient.login(USERNAME, "password"))
                .thenReturn(new TokenResponse("admin-token", "Bearer", 900, false));
        when(authApiClient.hasUserAdminRole("admin-token")).thenReturn(true);
        Argon2Settings argon2Settings = new Argon2Settings("Argon2id", "v1.3", 20,
                1024, 8, 16, 32, "UTF-8");
        PasswordValidatorParameters passwordValidationSettings = new PasswordValidatorParameters(
                8, 64, 1, 1, 1, 1, "abcdefghijklmnopqrstuvwxyz", "ABCDEFGHIJKLMNOPQRSTUVWXYZ",
                "0123456789", "!@#$%^&*()");
        when(authApiClient.getArgon2Settings("admin-token")).thenReturn(argon2Settings);
        when(authApiClient.getPasswordValidatorParameters("admin-token")).thenReturn(passwordValidationSettings);
        when(authApiClient.listUsers("admin-token")).thenReturn(List.of(
                new AdminUser("aw-admin", true, false, List.of("user-admin"), "Admin", "User", "admin@example.org"),
                new AdminUser("bob", true, true, List.of("user"), "Bob", "Example", "bob@example.org"),
                new AdminUser("inactive", false, true, List.of("user"), "Inactive", "User", "inactive@example.org")));
        when(authApiClient.listRoles("admin-token")).thenReturn(List.of(
                new AdminRole("user", "Standard user", 2),
                new AdminRole("user-admin", "Manages users and authentication settings", 1),
                new AdminRole("operator", "Can operate the system", 0)));
        MvcResult loginPage = mockMvc.perform(get("/login")).andReturn();
        MvcResult loginResult = mockMvc.perform(post("/login")
                        .session(session(loginPage))
                        .param("username", USERNAME)
                        .param("password", "password")
                        .param(CSRF_TOKEN, csrfToken(loginPage)))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        MockHttpSession authenticatedSession = session(loginResult);
        assertTrue((Boolean) authenticatedSession.getAttribute("userAdmin"));
        MvcResult homePage = mockMvc.perform(get("/").session(authenticatedSession))
                .andExpect(status().isOk())
                .andReturn();
        String renderedHome = homePage.getResponse().getContentAsString();
        assertAdminHomeMarkup(renderedHome);
        assertUserAndRoleDialogDetails(renderedHome);

        verifyAdminSettingsOperations(authenticatedSession);
        verifyAdminUserOperations(authenticatedSession);
        verifyAdminRoleOperations(authenticatedSession);
    }

    private void verifyAdminSettingsOperations(MockHttpSession authenticatedSession) throws Exception {
        mockMvc.perform(post("/admin/settings/argon")
                        .session(authenticatedSession)
                        .param("argon2_type", "Argon2id")
                        .param("argon2_version", "v1.3")
                        .param("argon2_iterations", "21")
                        .param("argon2_memory_limit", "2048")
                        .param("argon2_parallelism", "4")
                        .param("argon2_salt_length", "20")
                        .param("argon2_hash_length", "32")
                        .param("argon2_character_set", "UTF-8")
                        .param(CSRF_TOKEN, (String) authenticatedSession.getAttribute(CSRF_TOKEN)))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", org.hamcrest.Matchers.endsWith("/")));
        verify(authApiClient).updateArgon2Settings("admin-token",
                new Argon2Settings("Argon2id", "v1.3", 21, 2048, 4, 20, 32, "UTF-8"));

        mockMvc.perform(post("/admin/settings/password-validation")
                        .session(authenticatedSession)
                        .param("minimum_password_length", "10")
                        .param("maximum_password_length", "64")
                        .param("minimum_lowercase_characters", "1")
                        .param("minimum_uppercase_characters", "1")
                        .param("minimum_numeric_characters", "1")
                        .param("minimum_special_characters", "1")
                        .param("lower_case_characters", "abcdefghijklmnopqrstuvwxyz")
                        .param("upper_case_characters", "ABCDEFGHIJKLMNOPQRSTUVWXYZ")
                        .param("digits_characters", "0123456789")
                        .param("symbols_characters", "!@#$%^&*()")
                        .param(CSRF_TOKEN, (String) authenticatedSession.getAttribute(CSRF_TOKEN)))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", org.hamcrest.Matchers.endsWith("/")));
        verify(authApiClient).savePasswordValidatorParameters("admin-token",
                new PasswordValidatorParameters(10, 64, 1, 1, 1, 1, "abcdefghijklmnopqrstuvwxyz",
                        "ABCDEFGHIJKLMNOPQRSTUVWXYZ", "0123456789", "!@#$%^&*()"));
    }

    private void verifyAdminUserOperations(MockHttpSession authenticatedSession) throws Exception {
        mockMvc.perform(post("/admin/users/create")
                        .session(authenticatedSession)
                        .param("username", "new-user")
                        .param("password", "Initial-password1!")
                        .param("firstName", "New")
                        .param("lastName", "User")
                        .param("email", "new-user@example.org")
                        .param("enabled", "true")
                        .param("roles", "user", "user-admin")
                        .param(CSRF_TOKEN, (String) authenticatedSession.getAttribute(CSRF_TOKEN)))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", org.hamcrest.Matchers.endsWith("/?showUsersDialog=true")));
        verify(authApiClient).createUser("admin-token", "new-user", "Initial-password1!",
                new CreateUserRequest("New", "User", "new-user@example.org", true, List.of("user", "user-admin")));

        mockMvc.perform(post("/admin/users/create")
                        .session(authenticatedSession)
                        .param("username", "new-disabled-user")
                        .param("password", "Initial-password1!")
                        .param("firstName", "New")
                        .param("lastName", "User")
                        .param("email", "new-disabled-user@example.org")
                        .param(CSRF_TOKEN, (String) authenticatedSession.getAttribute(CSRF_TOKEN)))
                .andExpect(status().is3xxRedirection());
        verify(authApiClient).createUser("admin-token", "new-disabled-user", "Initial-password1!",
                new CreateUserRequest("New", "User", "new-disabled-user@example.org", false));

        mockMvc.perform(post("/admin/users/update")
                        .session(authenticatedSession)
                        .param("username", "bob")
                        .param("firstName", "Robert")
                        .param("lastName", "Example")
                        .param("email", "robert@example.org")
                        .param("enabled", "true")
                        .param("roles", "user", "user-admin")
                        .param(CSRF_TOKEN, (String) authenticatedSession.getAttribute(CSRF_TOKEN)))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", org.hamcrest.Matchers.endsWith("/?showUsersDialog=true")));
        verify(authApiClient).updateUser("admin-token", "bob",
                new UpdateUserRequest("Robert", "Example", "robert@example.org", true, List.of("user", "user-admin")));

        mockMvc.perform(post("/admin/users/update")
                        .session(authenticatedSession)
                        .param("username", "bob")
                        .param("firstName", "Robert")
                        .param("lastName", "Example")
                        .param("email", "robert@example.org")
                        .param("enabled", "false")
                        .param(CSRF_TOKEN, (String) authenticatedSession.getAttribute(CSRF_TOKEN)))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", org.hamcrest.Matchers.endsWith("/?showUsersDialog=true")));
        verify(authApiClient).updateUser("admin-token", "bob",
                new UpdateUserRequest("Robert", "Example", "robert@example.org", false));

        mockMvc.perform(get("/").session(authenticatedSession).param("showUsersDialog", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("id=\"users-dialog\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data-show-on-load=\"true\"")));

        mockMvc.perform(post("/admin/users/delete")
                        .session(authenticatedSession)
                        .param("username", "bob")
                        .param("firstName", "Bob")
                        .param("lastName", "Example")
                        .param("email", "bob@example.org")
                        .param("enabled", "true")
                        .param(CSRF_TOKEN, (String) authenticatedSession.getAttribute(CSRF_TOKEN)))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", org.hamcrest.Matchers.endsWith("/?showUsersDialog=true")));
        verify(authApiClient).deleteUser("admin-token", "bob");

        mockMvc.perform(post("/admin/users/delete")
                        .session(authenticatedSession)
                        .param("username", "aw-admin")
                        .param("firstName", "Admin")
                        .param("lastName", "User")
                        .param("email", "admin@example.org")
                        .param("enabled", "true")
                        .param(CSRF_TOKEN, (String) authenticatedSession.getAttribute(CSRF_TOKEN)))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data-show-on-load=\"true\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("id=\"delete-user-dialog\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "The bootstrap administrator account cannot be deleted.")));
        verify(authApiClient, never()).deleteUser("admin-token", "aw-admin");
    }

    private void verifyAdminRoleOperations(MockHttpSession authenticatedSession) throws Exception {
        mockMvc.perform(post("/admin/roles/create")
                        .session(authenticatedSession)
                        .param("name", "auditor")
                        .param("description", "Audit access")
                        .param(CSRF_TOKEN, (String) authenticatedSession.getAttribute(CSRF_TOKEN)))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", org.hamcrest.Matchers.endsWith("/?showRolesDialog=true")));
        verify(authApiClient).createRole("admin-token", new RoleRequest("auditor", "Audit access"));

        mockMvc.perform(post("/admin/roles/update")
                        .session(authenticatedSession)
                        .param("originalName", "operator")
                        .param("name", "operator-team")
                        .param("description", "Updated operations role")
                        .param(CSRF_TOKEN, (String) authenticatedSession.getAttribute(CSRF_TOKEN)))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", org.hamcrest.Matchers.endsWith("/?showRolesDialog=true")));
        verify(authApiClient).updateRole("admin-token", "operator",
                new RoleRequest("operator-team", "Updated operations role"));

        mockMvc.perform(post("/admin/roles/update")
                        .session(authenticatedSession)
                        .param("originalName", "user")
                        .param("name", "user")
                        .param("description", "Updated default role description")
                        .param(CSRF_TOKEN, (String) authenticatedSession.getAttribute(CSRF_TOKEN)))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", org.hamcrest.Matchers.endsWith("/?showRolesDialog=true")));
        verify(authApiClient).updateRole("admin-token", "user",
                new RoleRequest("user", "Updated default role description"));

        mockMvc.perform(post("/admin/roles/delete")
                        .session(authenticatedSession)
                        .param("roleName", "operator")
                        .param(CSRF_TOKEN, (String) authenticatedSession.getAttribute(CSRF_TOKEN)))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", org.hamcrest.Matchers.endsWith("/?showRolesDialog=true")));
        verify(authApiClient).deleteRole("admin-token", "operator");

        mockMvc.perform(get("/").session(authenticatedSession).param("showRolesDialog", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("id=\"roles-dialog\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data-show-on-load=\"true\"")));

        mockMvc.perform(post("/admin/roles/update")
                        .session(authenticatedSession)
                        .param("originalName", "user")
                        .param("name", "member")
                        .param("description", "Changed")
                        .param(CSRF_TOKEN, (String) authenticatedSession.getAttribute(CSRF_TOKEN)))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "The default user role name cannot be changed.")));
        verify(authApiClient, never()).updateRole("admin-token", "user", new RoleRequest("member", "Changed"));

        mockMvc.perform(post("/admin/roles/delete")
                        .session(authenticatedSession)
                        .param("roleName", "user")
                        .param(CSRF_TOKEN, (String) authenticatedSession.getAttribute(CSRF_TOKEN)))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "The default user role cannot be deleted.")));
        verify(authApiClient, never()).deleteRole("admin-token", "user");
        verify(authApiClient).hasUserAdminRole("admin-token");
    }

    private static void assertAdminHomeMarkup(String renderedHome) {
        assertContains(renderedHome,
                "aria-label=\"Administration\"", "data-open-admin-dialog=\"users\">Users</button>",
                "data-open-admin-dialog=\"roles\">Roles</button>", "data-toggle-admin-config", "Config",
                "id=\"admin-config-subitems\" hidden", "data-open-admin-dialog=\"argon2-settings\">Argon2 settings</button>",
                "data-open-admin-dialog=\"password-rules\"", "id=\"users-dialog\"",
                "id=\"users-dialog-title\">Users</h2>", "<th scope=\"col\">Username</th>",
                "<th scope=\"col\">First name</th>", "<th scope=\"col\">Last name</th>",
                "<th scope=\"col\">Email address</th>", "<th scope=\"col\">Enabled</th>",
                "data-username=\"bob\"", "data-email=\"bob@example.org\"", "aria-label=\"Edit bob\"",
                "title=\"Edit bob\"", "aria-label=\"Delete user bob\"", "title=\"Delete user bob\"",
                "aria-label=\"Disable user bob\"", "title=\"Disable user bob\"",
                "aria-label=\"Enable user inactive\"", "title=\"Enable user inactive\"",
                "user-row-enabled", "user-row-disabled", "id=\"roles-dialog\"",
                "id=\"roles-dialog-title\">Roles</h2>", "<th scope=\"col\">Users</th>",
                "id=\"role-users-dialog\"", "data-show-role-users", "data-role-users-list",
                "data-no-role-users hidden", "data-close-role-users>Close</button>", "Standard user",
                "aria-label=\"Edit role user\"", "aria-label=\"2 users assigned to user\"",
                "aria-label=\"Edit role user-admin\"",
                "title=\"Delete role operator\"", "id=\"create-role-dialog\"", "id=\"edit-role-dialog\"",
                "id=\"delete-role-dialog\"", "data-cancel-role-form>Cancel</button>",
                "data-cancel-role-delete>Cancel</button>", "id=\"argon2-settings-dialog\"",
                "id=\"argon2-settings-dialog-title\">Argon2 settings</h2>", "class=\"settings-form\"",
                "id=\"password-rules-dialog\"", "id=\"password-rules-dialog-title\">Password Rules</h2>",
                "name=\"minimum_password_length\" type=\"number\"", "name=\"argon2_memory_limit\" type=\"number\"",
                "value=\"1024\"", "value=\"64\"", "data-cancel-settings>Cancel</button>",
                "id=\"unsaved-changes-dialog\"", "data-keep-editing>Keep editing</button>",
                "data-discard-settings>Discard changes</button>", ">Save</button>");
        assertNotContains(renderedHome, "aria-label=\"Delete user aw-admin\"",
                "aria-label=\"Disable user aw-admin\"", "aria-label=\"Enable user aw-admin\"", ";</span>");
    }

    private static void assertUserAndRoleDialogDetails(String renderedHome) {
        assertEquals(2, renderedHome.split("data-cancel-user-form", -1).length - 1);
        String editDialog = dialogMarkup(renderedHome, "edit-user-dialog");
        assertNotContains(editDialog, "data-delete-user", "name=\"enabled\"");
        assertContains(editDialog, "closedby=\"closerequest\"");

        String createDialog = dialogMarkup(renderedHome, "create-user-dialog");
        assertNotContains(createDialog,
                "id=\"new-user-enabled\" name=\"enabled\" type=\"checkbox\" value=\"true\" checked");
        assertContains(createDialog, "closedby=\"closerequest\"");

        String rolesDialog = dialogMarkup(renderedHome, "roles-dialog");
        assertContains(rolesDialog, "aria-label=\"Edit role user\"", "data-show-on-load=\"false\"",
                "data-role-user-count=\"2\"", "<button class=\"role-user-count\" type=\"button\" data-show-role-users",
                ">2</button>");
        assertNotContains(rolesDialog, "aria-label=\"Delete role user\"");

        String defaultRoleRow = rowMarkup(renderedHome, "data-role-name=\"user\"");
        int deletePlaceholder = defaultRoleRow.indexOf("class=\"role-delete-placeholder\"");
        int roleName = defaultRoleRow.indexOf(">user</td>");
        assertTrue(deletePlaceholder >= 0 && roleName > deletePlaceholder);

        String assignedRoleRow = rowMarkup(renderedHome, "data-role-name=\"user-admin\"");
        assertContains(assignedRoleRow, "data-role-user-count=\"1\"", "disabled", "user-row-delete-disabled");
        String unusedRoleRow = rowMarkup(renderedHome, "data-role-name=\"operator\"");
        assertContains(unusedRoleRow, "data-role-user-count=\"0\"");
        assertNotContains(unusedRoleRow, "disabled");
    }

    private static String dialogMarkup(String renderedHome, String dialogId) {
        int start = renderedHome.indexOf("id=\"" + dialogId + "\"");
        int end = renderedHome.indexOf("</dialog>", start);
        assertTrue(start >= 0 && end > start, "Expected dialog markup for " + dialogId);
        return renderedHome.substring(start, end);
    }

    private static String rowMarkup(String renderedHome, String rowAttribute) {
        int rowStart = renderedHome.lastIndexOf("<tr class=\"user-list-row role-list-row\"",
                renderedHome.indexOf(rowAttribute));
        int rowEnd = renderedHome.indexOf("</tr>", rowStart);
        assertTrue(rowStart >= 0 && rowEnd > rowStart, "Expected role row for " + rowAttribute);
        return renderedHome.substring(rowStart, rowEnd);
    }

    private static void assertContains(String rendered, String... fragments) {
        for (String fragment : fragments) {
            assertTrue(rendered.contains(fragment), "Expected rendered HTML to contain: " + fragment);
        }
    }

    private static void assertNotContains(String rendered, String... fragments) {
        for (String fragment : fragments) {
            assertFalse(rendered.contains(fragment), "Expected rendered HTML not to contain: " + fragment);
        }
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
