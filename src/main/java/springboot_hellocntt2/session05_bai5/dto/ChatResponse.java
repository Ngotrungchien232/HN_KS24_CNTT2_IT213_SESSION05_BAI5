package springboot_hellocntt2.session05_bai5.dto;

import java.time.LocalDateTime;

/**
 * DTO phản hồi tin nhắn từ CRM Support Agent.
 */
public record ChatResponse(
        String conversationId,
        String response,
        LocalDateTime timestamp
) {
    public static ChatResponse of(String conversationId, String response) {
        return new ChatResponse(conversationId, response, LocalDateTime.now());
    }
}
