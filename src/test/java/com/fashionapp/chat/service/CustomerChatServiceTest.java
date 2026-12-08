package com.fashionapp.chat.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fashionapp.chat.dto.ChatMessageRequest;
import com.fashionapp.chat.dto.ChatProductContext;
import com.fashionapp.chat.dto.CustomerChatRequest;
import com.fashionapp.common.AppException;
import com.fashionapp.common.BadRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class CustomerChatServiceTest {

    private static final String INFERENCE_URL = "https://router.huggingface.co/v1/chat/completions";

    private MockRestServiceServer mockServer;
    private CustomerChatService customerChatService;

    @BeforeEach
    void setUp() {
        RestClient.Builder restClientBuilder = RestClient.builder();
        mockServer = MockRestServiceServer.bindTo(restClientBuilder).build();
        customerChatService = new CustomerChatService(restClientBuilder, new ObjectMapper());
        ReflectionTestUtils.setField(customerChatService, "token", "hf_test_token");
        ReflectionTestUtils.setField(customerChatService, "model", "test/chat-model");
    }

    @Test
    void sendsChatToHuggingFaceAndReturnsAssistantReply() {
        mockServer.expect(requestTo(INFERENCE_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer hf_test_token"))
                .andExpect(jsonPath("$.model").value("test/chat-model"))
                .andExpect(jsonPath("$.messages[0].role").value("system"))
                .andExpect(jsonPath("$.messages[1].content").value("Show me a cotton shirt"))
                .andRespond(withSuccess(
                        "{\"choices\":[{\"message\":{\"content\":\"Here are some cotton options.\"}}]}",
                        MediaType.APPLICATION_JSON
                ));

        var response = customerChatService.reply(validRequest());

        assertEquals("Here are some cotton options.", response.getReply());
        mockServer.verify();
    }

    @Test
    void reportsHelpfulErrorWhenHuggingFaceIsNotConfigured() {
        ReflectionTestUtils.setField(customerChatService, "token", " ");

        AppException exception = assertThrows(
                AppException.class,
                () -> customerChatService.reply(validRequest())
        );

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exception.getStatus());
        assertEquals(
                "ShopEasy chat is not configured. Set HF_TOKEN and HF_MODEL in the backend environment.",
                exception.getMessage()
        );
        mockServer.verify();
    }

    @Test
    void mapsProviderFailureToSafeRetryableMessage() {
        mockServer.expect(requestTo(INFERENCE_URL))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE)
                        .body("provider details should not be returned")
                        .contentType(MediaType.APPLICATION_JSON));

        AppException exception = assertThrows(
                AppException.class,
                () -> customerChatService.reply(validRequest())
        );

        assertEquals(HttpStatus.BAD_GATEWAY, exception.getStatus());
        assertEquals("ShopEasy chat is temporarily unavailable. Please try again shortly.", exception.getMessage());
        mockServer.verify();
    }

    @Test
    void rejectsConversationThatDoesNotEndWithCustomerMessage() {
        CustomerChatRequest request = validRequest();
        request.getMessages().get(0).setRole("assistant");

        assertThrows(BadRequestException.class, () -> customerChatService.reply(request));
        mockServer.verify();
    }

    private CustomerChatRequest validRequest() {
        ChatMessageRequest message = new ChatMessageRequest();
        message.setRole("user");
        message.setContent("Show me a cotton shirt");

        ChatProductContext product = new ChatProductContext();
        product.setTitle("Cotton shirt");
        product.setBrand("ShopEasy");
        product.setCategory("Fashion");
        product.setDescription("A breathable cotton shirt.");
        product.setPrice(new BigDecimal("799.00"));
        product.setStockQuantity(12);

        CustomerChatRequest request = new CustomerChatRequest();
        request.setMessages(List.of(message));
        request.setProducts(List.of(product));
        return request;
    }
}
