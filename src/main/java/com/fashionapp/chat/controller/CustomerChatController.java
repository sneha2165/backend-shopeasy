package com.fashionapp.chat.controller;

import com.fashionapp.chat.dto.CustomerChatRequest;
import com.fashionapp.chat.dto.CustomerChatResponse;
import com.fashionapp.chat.service.CustomerChatService;
import com.fashionapp.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@Tag(name = "Customer Chat", description = "AI shopping assistance for authenticated customers")
public class CustomerChatController {

    private final CustomerChatService customerChatService;

    @PostMapping("/api/customer/chat")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Ask the ShopEasy shopping assistant")
    public ResponseEntity<ApiResponse<CustomerChatResponse>> chat(
            @Valid @RequestBody CustomerChatRequest request) {
        CustomerChatResponse response = customerChatService.reply(request);
        return ResponseEntity.ok(ApiResponse.success("Shopping assistant reply generated", response));
    }
}
