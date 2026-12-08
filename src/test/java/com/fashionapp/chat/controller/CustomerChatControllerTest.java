package com.fashionapp.chat.controller;

import com.fashionapp.chat.dto.CustomerChatRequest;
import com.fashionapp.chat.dto.CustomerChatResponse;
import com.fashionapp.chat.service.CustomerChatService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.test.context.support.WithMockUser;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:customer-chat-web;MODE=MySQL;DB_CLOSE_DELAY=-1",
                "spring.datasource.driver-class-name=org.h2.Driver",
                "spring.datasource.username=sa",
                "spring.datasource.password=",
                "spring.jpa.hibernate.ddl-auto=create-drop",
                "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
                "app.jwt.secret=shopeasy-integration-test-signing-key-32-chars"
        }
)
@AutoConfigureMockMvc
class CustomerChatControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CustomerChatService customerChatService;

    @Test
    @WithMockUser(username = "shopper", roles = "CUSTOMER")
    void postChatRouteIsScannedAndAvailableToSignedInCustomers() throws Exception {
        when(customerChatService.reply(any(CustomerChatRequest.class)))
                .thenReturn(new CustomerChatResponse("Here are a few options."));

        mockMvc.perform(post("/api/customer/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "messages": [{"role": "user", "content": "Show me cotton shirts"}],
                                  "products": []
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.reply").value("Here are a few options."));

        verify(customerChatService).reply(any(CustomerChatRequest.class));
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void chatRouteRejectsNonCustomerRoles() throws Exception {
        mockMvc.perform(post("/api/customer/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "messages": [{"role": "user", "content": "Show me cotton shirts"}],
                                  "products": []
                                }
                                """))
                .andExpect(status().isForbidden());

        verify(customerChatService, never()).reply(any(CustomerChatRequest.class));
    }

    @Test
    @WithMockUser(username = "shopper", roles = "CUSTOMER")
    void customerCanReadActiveCatalogButCannotUseAdminApis() throws Exception {
        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.length()").value(greaterThanOrEqualTo(38)));

        mockMvc.perform(get("/admin/dashboard")).andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/products")).andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/orders")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void adminCanReadDashboardProductsAndOrders() throws Exception {
        mockMvc.perform(get("/admin/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.activeProductCount").value(38));

        mockMvc.perform(get("/admin/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(greaterThanOrEqualTo(38)));

        mockMvc.perform(get("/admin/orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void adminCanCreateEditAndDeactivateProduct() throws Exception {
        String newProduct = """
                {
                  "title": "Admin Managed Test Product",
                  "description": "A test product for the admin catalog API.",
                  "price": 1200.00,
                  "discountPercent": 10,
                  "stockQuantity": 7,
                  "imageUrl": "https://images.unsplash.com/photo-1602810318383-e386cc2a3ccf?w=800",
                  "brand": "ShopEasy Test",
                  "rating": 4.5,
                  "category": "Admin Test Category"
                }
                """;
        String created = mockMvc.perform(post("/admin/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(newProduct))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.active").value(true))
                .andReturn()
                .getResponse()
                .getContentAsString();
        long productId = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(created).path("data").path("id").asLong();

        mockMvc.perform(put("/admin/products/{productId}", productId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(newProduct.replace("1200.00", "1350.00")
                                .replace("\"stockQuantity\": 7", "\"stockQuantity\": 12")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.price").value(1350.0))
                .andExpect(jsonPath("$.data.stockQuantity").value(12));

        mockMvc.perform(patch("/admin/products/{productId}/active", productId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(false));

        mockMvc.perform(get("/api/products").with(user("shopper").roles("CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Admin Managed Test Product"))));
    }
}
