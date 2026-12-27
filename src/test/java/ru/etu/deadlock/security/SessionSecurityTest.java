package ru.etu.deadlock.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class SessionSecurityTest {
    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;
    @Autowired
    WebAccountRepository accounts;
    @Autowired
    PasswordEncoder passwords;
    private static final String PWD = "test-fixture-not-a-real-password";

    @BeforeEach
    void setup() {
        for (String role : new String[]{"USER", "ADMIN"}) {
            String email = role.toLowerCase() + "@fixture.invalid";
            if (!accounts.existsById(email)) accounts.save(new WebAccount(email, passwords.encode(PWD), role));
        }
    }

    record Ticket(MockHttpSession session, String header, String value) {
    }

    Ticket token(MockHttpSession session) throws Exception {
        var request = get("/api/auth/csrf");
        if (session != null) request.session(session);
        var res = mvc.perform(request).andExpect(status().isOk()).andReturn();
        JsonNode node = json.readTree(res.getResponse().getContentAsByteArray());
        return new Ticket((MockHttpSession) res.getRequest().getSession(false),
                node.get("header").asText(), node.get("token").asText());
    }

    Ticket login(String role) throws Exception {
        return login(role, role);
    }

    Ticket login(String name, String role) throws Exception {
        Ticket before = token(null);
        String id = before.session().getId();
        var result = mvc.perform(post("/api/auth/login").session(before.session())
                        .header(before.header(), before.value()).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(new AuthController.LoginRequest(name.toLowerCase() + "@fixture.invalid", PWD))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.roles[0]").value("ROLE_" + role)).andReturn();
        var session = (MockHttpSession) result.getRequest().getSession(false);
        assertThat(session.getId()).isNotEqualTo(id);
        return token(session);
    }

    @Test
    void administratorManagesReadersAndOldSessionsExpire() throws Exception {
        var admin = login("ADMIN");
        var user = login("USER");
        String url = "/api/accounts";
        String email = "managed@fixture.invalid";
        String detail = url + "/" + email;
        var body = json.writeValueAsBytes(new AccountController.Create(email, PWD));
        mvc.perform(get(url).session(user.session())).andExpect(status().isForbidden());
        mvc.perform(post(url).session(user.session()).header(user.header(), user.value())
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isForbidden());
        mvc.perform(post(url).session(admin.session()).header(admin.header(), admin.value())
                        .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("USER")).andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist());
        mvc.perform(post(url).session(admin.session()).header(admin.header(), admin.value())
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isConflict());
        mvc.perform(get(url).session(admin.session())).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].passwordHash").doesNotExist());
        mvc.perform(get(detail).session(admin.session())).andExpect(jsonPath("$.email").value(email));
        var old = login("MANAGED", "USER");
        String changed = PWD + "-new";
        mvc.perform(put(detail).session(admin.session()).header(admin.header(), admin.value())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(new AccountController.Reset(changed))))
                .andExpect(status().isOk());
        assertThat(passwords.matches(changed, accounts.findById(email).orElseThrow().getPasswordHash())).isTrue();
        mvc.perform(get("/api/heroes").session(old.session())).andExpect(status().isUnauthorized());
        mvc.perform(delete(detail).session(admin.session()).header(admin.header(), admin.value()))
                .andExpect(status().isNoContent());
        mvc.perform(get(detail).session(admin.session())).andExpect(status().isNotFound());
        mvc.perform(delete(url + "/admin@fixture.invalid").session(admin.session()).header(admin.header(), admin.value()))
                .andExpect(status().isForbidden());
    }

    @Test
    void unauthenticatedCannotReadPrivateStatistics() throws Exception {
        mvc.perform(get("/api/stats/overview")).andExpect(status().isUnauthorized());
    }

    @Test
    void loginRequiresCorrectCredentialsAndCsrfToken() throws Exception {
        var token = token(null);
        String invalid = "{\"email\":\"user@fixture.invalid\",\"password\":\"not-correct\"}";
        mvc.perform(post("/api/auth/login").session(token.session()).contentType(MediaType.APPLICATION_JSON)
                .content(invalid)).andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/login").session(token.session()).header(token.header(), token.value())
                .contentType(MediaType.APPLICATION_JSON).content(invalid)).andExpect(status().isUnauthorized());
    }

    @Test
    void readerCanViewStatisticsButCannotCreatePlayers() throws Exception {
        var session = login("USER");
        mvc.perform(get("/api/stats/overview").session(session.session())).andExpect(status().isOk());
        mvc.perform(post("/api/players").session(session.session()).header(session.header(), session.value())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"accountId\":1234567890123}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminMustSupplyCsrfForWritesAndLogoutInvalidatesSession() throws Exception {
        var entry = login("ADMIN");
        mvc.perform(get("/api/auth/me").session(entry.session())).andExpect(jsonPath("$.email").value("admin@fixture.invalid"));
        mvc.perform(post("/api/players").session(entry.session()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"accountId\":1234567890123}")).andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/logout").session(entry.session()).header(entry.header(), entry.value()))
                .andExpect(status().isNoContent());
        assertThat(entry.session().isInvalid()).isTrue();
        mvc.perform(get("/api/players")).andExpect(status().isUnauthorized());
    }
}
