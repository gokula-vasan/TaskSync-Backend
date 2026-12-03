package com.tasksync;

import com.tasksync.entity.User;
import com.tasksync.repository.UserRepository;
import com.tasksync.service.DeadlineNotificationJob;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.jdbc.core.JdbcTemplate;
import org.flywaydb.core.Flyway;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TaskSyncIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired DeadlineNotificationJob deadlineJob;
    @Autowired JdbcTemplate jdbc;
    @Autowired Flyway flyway;

    @Test
    void flywayMigrationsRunBeforeHibernateValidationAndCreateActivityLogs() {
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("3");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM activity_logs", Long.class)).isZero();
    }

    @Test
    void registrationHashesPasswordAndRejectsDuplicateEmail() throws Exception {
        String body = "{\"name\":\"Alice\",\"email\":\"alice@example.com\",\"password\":\"Password123\"}";
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.email").value("alice@example.com"));
        User saved = users.findByEmailIgnoreCase("alice@example.com").orElseThrow();
        assertThat(saved.getPasswordHash()).isNotEqualTo("Password123");
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("CONFLICT"));
    }

    @Test
    void jwtLoginAndProtectedProfileWorkAndMissingTokenIsJson401() throws Exception {
        register("bob@example.com", "Bob");
        MvcResult login = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"bob@example.com\",\"password\":\"Password123\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.expiresIn").value(3600)).andReturn();
        String token = token(login);
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.name").value("Bob"));
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer definitely-not-a-jwt"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.success").value(false));
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"bob@example.com\",\"password\":\"incorrect\"}"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));
    }

    @Test
    void teamProjectTaskCommentWorkflowAndRoleChecksWork() throws Exception {
        String ownerToken = loginAfterRegister("owner@example.com", "Owner");
        String memberToken = loginAfterRegister("member@example.com", "Member");
        MvcResult teamResult = mvc.perform(post("/api/teams").header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Build Team\"}"))
                .andExpect(status().isCreated()).andReturn();
        long teamId = id(teamResult);
        String addMember = "{\"userId\":" + users.findByEmailIgnoreCase("member@example.com").orElseThrow().getId() + "}";
        mvc.perform(post("/api/teams/" + teamId + "/members").header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON).content(addMember))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/projects").header("Authorization", bearer(memberToken)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teamId\":" + teamId + ",\"name\":\"Denied Project\"}"))
                .andExpect(status().isForbidden());
        MvcResult projectResult = mvc.perform(post("/api/projects").header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"teamId\":" + teamId + ",\"name\":\"Backend\"}"))
                .andExpect(status().isCreated()).andReturn();
        long projectId = id(projectResult);
        long memberId = users.findByEmailIgnoreCase("member@example.com").orElseThrow().getId();
        MvcResult taskResult = mvc.perform(post("/api/tasks").header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"projectId\":" + projectId + ",\"title\":\"Build API\",\"assigneeIds\":[" + memberId + "]}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.version").value(0)).andReturn();
        long taskId = id(taskResult);
        mvc.perform(get("/api/notifications").header("Authorization", bearer(memberToken)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].type").value("TASK_ASSIGNED"));
        mvc.perform(patch("/api/tasks/" + taskId + "/status").header("Authorization", bearer(memberToken))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"IN_PROGRESS\",\"version\":0}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.version").value(1));
        mvc.perform(patch("/api/tasks/" + taskId + "/status").header("Authorization", bearer(memberToken))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"COMPLETED\",\"version\":0}"))
                .andExpect(status().isConflict());
        mvc.perform(patch("/api/tasks/" + taskId + "/assignees").header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"assigneeIds\":[" + memberId + "],\"version\":1}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.assignees[0].id").value(memberId));
        mvc.perform(post("/api/tasks/" + taskId + "/comments").header("Authorization", bearer(memberToken))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"Looks good\"}"))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/tasks/" + taskId + "/comments").header("Authorization", bearer(ownerToken)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].body").value("Looks good"));
        mvc.perform(get("/api/tasks/" + taskId + "/activities").header("Authorization", bearer(ownerToken)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(4));
        mvc.perform(get("/api/dashboard").header("Authorization", bearer(ownerToken)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.totalTasks").value(1))
                .andExpect(jsonPath("$.data.inProgressTasks").value(1));
        mvc.perform(get("/api/projects/" + projectId + "/analytics").header("Authorization", bearer(memberToken)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.completionPercentage").value(0));
    }

    @Test
    void corsPreflightAndSwaggerContractAreAvailable() throws Exception {
        mvc.perform(options("/api/tasks").header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "authorization,content-type"))
                .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andExpect(jsonPath("$.paths['/api/auth/register']").exists())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth").exists());
        assertThat(mvc.perform(get("/ws")).andReturn().getResponse().getStatus()).isNotEqualTo(401);
    }

    @Test
    void deadlineRemindersAreDurableAndDeduplicatedPerTaskUserAndDate() throws Exception {
        String ownerToken = loginAfterRegister("deadline-owner@example.com", "Owner");
        String memberToken = loginAfterRegister("deadline-member@example.com", "Member");
        long teamId = id(mvc.perform(post("/api/teams").header("Authorization", bearer(ownerToken))
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Deadline Team\"}"))
                .andExpect(status().isCreated()).andReturn());
        long memberId = users.findByEmailIgnoreCase("deadline-member@example.com").orElseThrow().getId();
        mvc.perform(post("/api/teams/" + teamId + "/members").header("Authorization", bearer(ownerToken))
                .contentType(MediaType.APPLICATION_JSON).content("{\"userId\":" + memberId + "}"))
                .andExpect(status().isCreated());
        long projectId = id(mvc.perform(post("/api/projects").header("Authorization", bearer(ownerToken))
                .contentType(MediaType.APPLICATION_JSON).content("{\"teamId\":" + teamId + ",\"name\":\"Deadline Project\"}"))
                .andExpect(status().isCreated()).andReturn());
        String dueDate = LocalDate.now(ZoneOffset.UTC).toString();
        mvc.perform(post("/api/tasks").header("Authorization", bearer(ownerToken)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"projectId\":" + projectId + ",\"title\":\"Due Today\",\"dueDate\":\"" + dueDate + "\",\"assigneeIds\":[" + memberId + "]}"))
                .andExpect(status().isCreated());

        deadlineJob.notifyDueToday();
        deadlineJob.notifyDueToday();

        mvc.perform(get("/api/notifications").header("Authorization", bearer(memberToken)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].type").value("DEADLINE"));
        mvc.perform(patch("/api/notifications/read-all").header("Authorization", bearer(memberToken)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.updated").value(2));
        mvc.perform(get("/api/notifications/unread-count").header("Authorization", bearer(memberToken)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.count").value(0));
    }

    private void register(String email, String name) throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"" + name + "\",\"email\":\"" + email + "\",\"password\":\"Password123\"}"))
                .andExpect(status().isCreated());
    }

    private String loginAfterRegister(String email, String name) throws Exception {
        register(email, name);
        return token(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"Password123\"}"))
                .andExpect(status().isOk()).andReturn());
    }

    private String token(MvcResult result) throws Exception {
        Matcher matcher = Pattern.compile("\\\"accessToken\\\":\\\"([^\\\"]+)\\\"").matcher(result.getResponse().getContentAsString());
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }

    private long id(MvcResult result) throws Exception {
        Matcher matcher = Pattern.compile("\\\"id\\\":(\\d+)").matcher(result.getResponse().getContentAsString());
        assertThat(matcher.find()).isTrue();
        return Long.parseLong(matcher.group(1));
    }

    private String bearer(String token) { return "Bearer " + token; }
}
