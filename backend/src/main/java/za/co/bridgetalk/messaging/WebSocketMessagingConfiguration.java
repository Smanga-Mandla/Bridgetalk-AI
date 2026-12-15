package za.co.bridgetalk.messaging;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import tools.jackson.databind.ObjectMapper;
import za.co.bridgetalk.conversation.service.ConversationService;

@Configuration
@EnableWebSocket
public class WebSocketMessagingConfiguration implements WebSocketConfigurer {

    private final ConversationService conversationService;
    private final ObjectMapper objectMapper;

    public WebSocketMessagingConfiguration(
            ConversationService conversationService,
            ObjectMapper objectMapper
    ) {
        this.conversationService = conversationService;
        this.objectMapper = objectMapper;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(
                        new ConversationWebSocketHandler(conversationService, objectMapper),
                        "/ws/conversations/{conversationId}"
                )
                .addInterceptors(new ConversationHandshakeInterceptor(conversationService));
    }
}
