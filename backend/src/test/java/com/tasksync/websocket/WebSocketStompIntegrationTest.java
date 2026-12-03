package com.tasksync.websocket;

import com.tasksync.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:tasksyncws;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "server.port=0"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WebSocketStompIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @org.springframework.boot.test.web.server.LocalServerPort int port;

    @Test
    void jwtConnectAuthorizesProjectSubscriptionsAndDeliversCommittedEvents() throws Exception {
        String ownerToken = registerAndLogin("ws-owner@example.com", "WS Owner");
        String memberToken = registerAndLogin("ws-member@example.com", "WS Member");
        String outsiderToken = registerAndLogin("ws-outsider@example.com", "WS Outsider");
        long ownerId = users.findByEmailIgnoreCase("ws-owner@example.com").orElseThrow().getId();
        long memberId = users.findByEmailIgnoreCase("ws-member@example.com").orElseThrow().getId();

        long teamId = id(mvc.perform(post("/api/teams").header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"WebSocket Team\"}"))
                .andExpect(status().isCreated()).andReturn());
        mvc.perform(post("/api/teams/" + teamId + "/members").header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"userId\":" + memberId + "}"))
                .andExpect(status().isCreated());
        long projectId = id(mvc.perform(post("/api/projects").header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"teamId\":" + teamId + ",\"name\":\"WebSocket Project\"}"))
                .andExpect(status().isCreated()).andReturn());

        StompClient owner = connect(ownerToken);
        StompClient member = connect(memberToken);
        StompClient outsider = connect(outsiderToken);
        try {
            owner.subscribe("owner-project", "/topic/projects/" + projectId);
            owner.subscribe("owner-notifications", "/user/queue/notifications");
            member.subscribe("member-project", "/topic/projects/" + projectId);
            outsider.subscribe("outsider-project", "/topic/projects/" + projectId);
            Thread.sleep(250);
            String denied = outsider.next(5);
            assertThat(denied).satisfiesAnyOf(
                    frame -> assertThat(frame).contains("ERROR"),
                    frame -> assertThat(frame).startsWith("[CLOSE"));

            long taskId = id(mvc.perform(post("/api/tasks").header("Authorization", bearer(ownerToken))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"projectId\":" + projectId + ",\"title\":\"Realtime task\",\"assigneeIds\":[" + ownerId + "," + memberId + "]}"))
                    .andExpect(status().isCreated()).andReturn());
            assertThat(owner.awaitEvents(Set.of("TASK_CREATED"), Duration.ofSeconds(5))).contains("TASK_CREATED");
            assertThat(member.awaitEvents(Set.of("TASK_CREATED"), Duration.ofSeconds(5))).contains("TASK_CREATED");

            mvc.perform(put("/api/tasks/" + taskId).header("Authorization", bearer(ownerToken))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"title\":\"Realtime task updated\",\"description\":\"event test\",\"priority\":\"HIGH\",\"version\":0}"))
                    .andExpect(status().isOk());
            assertThat(owner.awaitEvents(Set.of("TASK_UPDATED"), Duration.ofSeconds(5))).contains("TASK_UPDATED");
            assertThat(member.awaitEvents(Set.of("TASK_UPDATED"), Duration.ofSeconds(5))).contains("TASK_UPDATED");

            mvc.perform(post("/api/tasks/" + taskId + "/comments").header("Authorization", bearer(memberToken))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"realtime comment\"}"))
                    .andExpect(status().isCreated());
            assertThat(owner.awaitEvents(Set.of("COMMENT_CREATED", "NOTIFICATION_CREATED"), Duration.ofSeconds(5)))
                    .contains("COMMENT_CREATED", "NOTIFICATION_CREATED");
            assertThat(member.awaitEvents(Set.of("COMMENT_CREATED"), Duration.ofSeconds(5))).contains("COMMENT_CREATED");

            mvc.perform(patch("/api/tasks/" + taskId + "/status").header("Authorization", bearer(memberToken))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"IN_PROGRESS\",\"version\":1}"))
                    .andExpect(status().isOk());
            assertThat(owner.awaitEvents(Set.of("TASK_STATUS_CHANGED", "NOTIFICATION_CREATED"), Duration.ofSeconds(5)))
                    .contains("TASK_STATUS_CHANGED", "NOTIFICATION_CREATED");
            assertThat(member.awaitEvents(Set.of("TASK_STATUS_CHANGED"), Duration.ofSeconds(5))).contains("TASK_STATUS_CHANGED");
        } finally {
            owner.close(); member.close(); outsider.close();
        }
    }

    private String registerAndLogin(String email, String name) throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"email\":\"" + email + "\",\"password\":\"Password123\"}"))
                .andExpect(status().isCreated());
        MvcResult result = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"Password123\"}"))
                .andExpect(status().isOk()).andReturn();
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

    private StompClient connect(String token) throws Exception {
        StompClient client = new StompClient();
        client.socket = HttpClient.newHttpClient().newWebSocketBuilder()
                .connectTimeout(Duration.ofSeconds(5)).header("Origin", "http://localhost:5173")
                .subprotocols("v12.stomp")
                .buildAsync(URI.create("ws://localhost:" + port + "/ws"), client).get(8, TimeUnit.SECONDS);
        client.send("CONNECT\naccept-version:1.2\nhost:localhost\nAuthorization:Bearer " + token + "\nheart-beat:0,0\n\n");
        assertThat(client.next(5)).contains("CONNECTED");
        return client;
    }

    private static final class StompClient implements WebSocket.Listener {
        private final BlockingQueue<String> frames = new LinkedBlockingQueue<>();
        private final StringBuilder pending = new StringBuilder();
        private WebSocket socket;

        @Override public void onOpen(WebSocket webSocket) { webSocket.request(1); }
        @Override public synchronized java.util.concurrent.CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            pending.append(data);
            if (last) { frames.offer(pending.toString()); pending.setLength(0); }
            webSocket.request(1);
            return null;
        }
        @Override public java.util.concurrent.CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            frames.offer("[CLOSE " + statusCode + " " + reason + "]");
            return null;
        }
        @Override public void onError(WebSocket webSocket, Throwable error) { frames.offer("[WSERROR]"); }

        private void send(String frame) { socket.sendText(frame + "\0", true).join(); }
        private void subscribe(String id, String destination) {
            send("SUBSCRIBE\nid:" + id + "\ndestination:" + destination + "\nack:auto\n\n");
        }
        private String next(int seconds) throws InterruptedException { return frames.poll(seconds, TimeUnit.SECONDS); }
        private Set<String> awaitEvents(Set<String> expected, Duration timeout) throws InterruptedException {
            Set<String> found = new HashSet<>();
            long end = System.nanoTime() + timeout.toNanos();
            while (!found.containsAll(expected) && System.nanoTime() < end) {
                String frame = frames.poll(1, TimeUnit.SECONDS);
                if (frame == null) continue;
                for (String event : expected) if (frame.contains(event)) found.add(event);
                if (frame.startsWith("[CLOSE") || frame.startsWith("[WSERROR")) break;
            }
            return found;
        }
        private void close() {
            if (socket != null && !socket.isOutputClosed()) {
                try { socket.sendClose(WebSocket.NORMAL_CLOSURE, "test complete").get(2, TimeUnit.SECONDS); }
                catch (Exception ignored) { }
            }
        }
    }
}
