package com.codearena.codearenabackenduserservice.config;

import com.codearena.codearenabackendmodel.model.entity.User;
import com.codearena.codearenabackendcommon.constant.UserConstant;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.*;
import org.springframework.web.socket.config.annotation.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.socket.server.support.HttpSessionHandshakeInterceptor;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Configuration
@EnableWebSocket
public class NotificationSocket extends TextWebSocketHandler implements WebSocketConfigurer {
    private final Set<WebSocketSession> sessions = ConcurrentHashMap.newKeySet();

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(this, "/ws").addInterceptors(new HttpSessionHandshakeInterceptor());
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        if (session.getAttributes().get(UserConstant.USER_LOGIN_STATE) == null) {
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }
        sessions.add(session);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.remove(session);
    }

    public void send(long id, String content) {
        for (WebSocketSession session : sessions) {
            User user = (User) session.getAttributes().get(UserConstant.USER_LOGIN_STATE);
            if (id == user.getId() && session.isOpen()) {
                try {
                    synchronized (session) {
                        session.sendMessage(new TextMessage(content));
                    }
                } catch (java.io.IOException e) {
                    sessions.remove(session);
                }
            }
        }
    }
}
