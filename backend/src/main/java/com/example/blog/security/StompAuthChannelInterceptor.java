package com.example.blog.security;

import io.jsonwebtoken.JwtException;
import org.springframework.core.Ordered;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

@Component
public class StompAuthChannelInterceptor implements ChannelInterceptor, Ordered {

    private final JwtService jwtService;
    private final CustomUserDetailsService userDetailsService;
    private final TokenBlacklistService tokenBlacklistService;

    public StompAuthChannelInterceptor(
            JwtService jwtService,
            CustomUserDetailsService userDetailsService,
            TokenBlacklistService tokenBlacklistService) {
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
        this.tokenBlacklistService = tokenBlacklistService;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor candidate = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        boolean mutableInPlace = candidate != null && candidate.isMutable();
        StompHeaderAccessor accessor = mutableInPlace ? candidate : StompHeaderAccessor.wrap(message);
        if (accessor.getCommand() != StompCommand.CONNECT) {
            return message;
        }

        String authHeader = accessor.getFirstNativeHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return message;
        }

        String token = authHeader.substring("Bearer ".length());
        try {
            if (jwtService.isTokenValid(token) && !tokenBlacklistService.isBlacklisted(token)) {
                String username = jwtService.extractUsername(token);
                UserDetails userDetails = userDetailsService.loadUserByUsername(username);
                if (userDetails.isEnabled()) {
                    accessor.setUser(new UsernamePasswordAuthenticationToken(
                            userDetails, null, userDetails.getAuthorities()));
                }
            }
        } catch (UsernameNotFoundException | JwtException e) {
            // Token references a user that no longer exists, or is otherwise unusable.
            // Leave the principal unset; the CONNECT is silently unauthenticated.
        }

        // If the message's headers were already mutable (the real runtime path, where
        // StompSubProtocolHandler builds the CONNECT message with leaveMutable=true),
        // the mutation above is already visible to the same Message instance flowing
        // downstream, which is required for Spring's session/user registry to pick it
        // up. Only rebuild a new Message when we had to fall back to a detached wrap.
        if (mutableInPlace) {
            return message;
        }
        return MessageBuilder.createMessage(message.getPayload(), accessor.getMessageHeaders());
    }

    @Override
    public int getOrder() {
        return 0;
    }
}
