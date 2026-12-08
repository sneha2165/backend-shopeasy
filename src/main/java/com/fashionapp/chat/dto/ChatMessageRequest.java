package com.fashionapp.chat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class ChatMessageRequest {

    @NotBlank(message = "Chat message role is required.")
    @Pattern(regexp = "user|assistant", message = "Chat message role must be user or assistant.")
    private String role;

    @NotBlank(message = "Chat message content is required.")
    @Size(max = 1200, message = "Chat messages must be 1,200 characters or fewer.")
    private String content;
}
