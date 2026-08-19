package com.example.blog.security;

import com.example.blog.model.User;
import com.example.blog.model.enums.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StompAuthChannelInterceptorTest {

    @Mock private JwtService jwtService;
    @Mock private CustomUserDetailsService userDetailsService;
    @Mock private TokenBlacklistService tokenBlacklistService;
    @Mock private MessageChannel channel;

    private StompAuthChannelInterceptor interceptor;

    @BeforeEach
    void setUp() {
        interceptor = new StompAuthChannelInterceptor(jwtService, userDetailsService, tokenBlacklistService);
    }

    @Test
    void setsPrincipalOnValidConnectFrame() {
        when(jwtService.isTokenValid("good-token")).thenReturn(true);
        when(tokenBlacklistService.isBlacklisted("good-token")).thenReturn(false);
        when(jwtService.extractUsername("good-token")).thenReturn("alice");
        User user = new User();
        user.setUsername("alice");
        user.setRole(Role.READER);
        user.setEnabled(true);
        when(userDetailsService.loadUserByUsername("alice")).thenReturn(new UserPrincipal(user));

        Message<byte[]> message = connectMessageWithAuthHeader("Bearer good-token");

        Message<?> result = interceptor.preSend(message, channel);

        StompHeaderAccessor resultAccessor = StompHeaderAccessor.wrap(result);
        assertThat(resultAccessor.getUser()).isNotNull();
        assertThat(resultAccessor.getUser().getName()).isEqualTo("alice");
    }

    @Test
    void leavesPrincipalUnsetWhenTokenInvalid() {
        when(jwtService.isTokenValid("bad-token")).thenReturn(false);

        Message<byte[]> message = connectMessageWithAuthHeader("Bearer bad-token");

        Message<?> result = interceptor.preSend(message, channel);

        StompHeaderAccessor resultAccessor = StompHeaderAccessor.wrap(result);
        assertThat(resultAccessor.getUser()).isNull();
    }

    @Test
    void leavesPrincipalUnsetWhenNoAuthorizationHeader() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        Message<?> result = interceptor.preSend(message, channel);

        StompHeaderAccessor resultAccessor = StompHeaderAccessor.wrap(result);
        assertThat(resultAccessor.getUser()).isNull();
    }

    @Test
    void ignoresNonConnectFrames() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SEND);
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        Message<?> result = interceptor.preSend(message, channel);

        assertThat(result).isSameAs(message);
    }

    private Message<byte[]> connectMessageWithAuthHeader(String headerValue) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.setNativeHeader("Authorization", headerValue);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }
}
