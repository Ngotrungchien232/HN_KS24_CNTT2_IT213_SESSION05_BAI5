package springboot_hellocntt2.session05_bai5.dto;

/**
 * DTO yêu cầu gửi tin nhắn chat đến CRM Support Agent.
 */
public record ChatRequest(
        String conversationId,
        String message
) {}
