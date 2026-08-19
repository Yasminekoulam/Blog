package com.example.blog.integration;

import com.example.blog.dto.MessageResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.RequestEntity;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import java.lang.reflect.Type;
import java.net.URI;
import java.util.Map;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class MessagingRealtimeIntegrationTest {

    @LocalServerPort
    private int port;

    private final TestRestTemplate restTemplate = new TestRestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @Test
    void messageSentByRestArrivesOverStompForConnectedRecipient() throws Exception {
        String senderUsername = "rt-sender-" + System.nanoTime();
        String recipientUsername = "rt-recipient-" + System.nanoTime();
        String senderToken = registerAndLogin(senderUsername);
        String recipientToken = registerAndLogin(recipientUsername);

        WebSocketStompClient stompClient = new WebSocketStompClient(new StandardWebSocketClient());
        MappingJackson2MessageConverter messageConverter = new MappingJackson2MessageConverter();
        messageConverter.getObjectMapper().findAndRegisterModules();
        stompClient.setMessageConverter(messageConverter);

        LinkedBlockingQueue<MessageResponse> received = new LinkedBlockingQueue<>();
        StompHeaders connectHeaders = new StompHeaders();
        connectHeaders.add("Authorization", "Bearer " + recipientToken);

        StompSession session = stompClient
                .connectAsync("ws://localhost:" + port + "/ws", (WebSocketHttpHeaders) null, connectHeaders,
                        new StompSessionHandlerAdapter() {
                            @Override
                            public void handleException(
                                    StompSession s, StompCommand command, StompHeaders headers, byte[] payload, Throwable exception) {
                                exception.printStackTrace();
                            }

                            @Override
                            public void handleTransportError(StompSession s, Throwable exception) {
                                exception.printStackTrace();
                            }
                        })
                .get(5, TimeUnit.SECONDS);

        session.subscribe("/user/queue/messages", new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return MessageResponse.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                received.add((MessageResponse) payload);
            }
        });

        Thread.sleep(500); // let the SUBSCRIBE frame land before we send

        Long conversationId = startConversation(senderToken, recipientUsername);
        sendMessage(senderToken, conversationId, "hello over the wire");

        MessageResponse delivered = received.poll(10, TimeUnit.SECONDS);
        assertThat(delivered).isNotNull();
        assertThat(delivered.content()).isEqualTo("hello over the wire");
        assertThat(delivered.senderUsername()).isEqualTo(senderUsername);

        session.disconnect();
    }

    private String registerAndLogin(String username) throws Exception {
        Map<String, String> registerBody = Map.of(
                "username", username, "email", username + "@example.com", "password", "Password123!");
        restTemplate.postForEntity(url("/api/auth/register"), registerBody, String.class);

        Map<String, String> loginBody = Map.of("username", username, "password", "Password123!");
        String loginResponse = restTemplate.postForObject(url("/api/auth/login"), loginBody, String.class);
        return objectMapper.readTree(loginResponse).get("accessToken").asText();
    }

    private Long startConversation(String senderToken, String recipientUsername) throws Exception {
        RequestEntity<Map<String, String>> request = RequestEntity
                .post(URI.create(url("/api/conversations")))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + senderToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("recipientUsername", recipientUsername));
        String responseBody = restTemplate.exchange(request, String.class).getBody();
        return objectMapper.readTree(responseBody).get("id").asLong();
    }

    private void sendMessage(String senderToken, Long conversationId, String content) {
        RequestEntity<Map<String, String>> request = RequestEntity
                .post(URI.create(url("/api/conversations/" + conversationId + "/messages")))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + senderToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("content", content));
        restTemplate.exchange(request, String.class);
    }

    private String url(String path) {
        return "http://localhost:" + port + path;
    }
}
