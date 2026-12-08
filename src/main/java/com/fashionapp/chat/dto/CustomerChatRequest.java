package com.fashionapp.chat.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
public class CustomerChatRequest {

    @NotEmpty(message = "Send a message to start the conversation.")
    @Size(max = 12, message = "Please start a new chat to continue.")
    @Valid
    private List<ChatMessageRequest> messages;

    @NotNull
    @Size(max = 40, message = "The product context is too large.")
    @Valid
    private List<ChatProductContext> products;
}
