package com.dbfinalproject;

import com.dbfinalproject.controller.ReceiptController;
import com.dbfinalproject.controller.GlobalExceptionHandler;
import com.dbfinalproject.exception.ApiException;
import com.dbfinalproject.security.SessionAuthHelper;
import com.dbfinalproject.service.ReceiptService;
import org.junit.jupiter.api.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.util.*;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ReceiptControllerTest {
    private ReceiptService service;
    private MockMvc mockMvc;
    private MockHttpSession session;
    private final int userId = 1;
    private final int receiptId = 10;
    private final String baseUrl = "/api/receipts";
    private final String confirmUrl = baseUrl + "/10/confirm";
    private final String confirmJson = """
        {"products":[{"productName":"Coffee Maker","brand":"Test Brand"}]}
        """;

    @BeforeEach
    void setUp() {
        service = mock(ReceiptService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new ReceiptController(service, new SessionAuthHelper()))
            .setControllerAdvice(new GlobalExceptionHandler()).build();
        session = new MockHttpSession();
        session.setAttribute(SessionAuthHelper.SESSION_USER_ID, userId);
    }

    private MockMultipartFile image() {
        return new MockMultipartFile("file", "receipt.jpg", "image/jpeg",
            new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00});
    }

    private Map<String, Object> receipt(String status) {
        return new LinkedHashMap<>(Map.of("receiptId", receiptId,
            "fileName", "receipt.jpg", "status", status,
            "uploadedAt", "2026-12-05T12:00:00"));
    }

    private Map<String, Object> receiptWithProducts(String status, String key) {
        Map<String, Object> result = receipt(status);
        result.put(key, List.of(Map.of("productName", "Coffee Maker", "brand", "Test Brand")));
        return result;
    }

    @Test
    void testScanReceipt() throws Exception {
        when(service.scanReceipt(eq(userId), any()))
            .thenReturn(receiptWithProducts("PROCESSED", "extractedProducts"));
        mockMvc.perform(multipart(baseUrl + "/scan").file(image()).session(session))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.receiptId").value(receiptId))
            .andExpect(jsonPath("$.status").value("PROCESSED"))
            .andExpect(jsonPath("$.extractedProducts.length()").value(1))
            .andExpect(jsonPath("$.extractedProducts[0].productName").value("Coffee Maker"));
        verify(service).scanReceipt(eq(userId), any());
    }

    @Test
    void testScanErrors() throws Exception {
        Map<HttpStatus, String> errors = Map.of(
            HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Invalid receipt image.",
            HttpStatus.PAYLOAD_TOO_LARGE, "Receipt image cannot exceed 5 MB.",
            HttpStatus.BAD_GATEWAY, "Unable to scan receipt. Please try again.");
        for (var error : errors.entrySet()) {
            doThrow(new ApiException(error.getKey(), error.getValue()))
                .when(service).scanReceipt(eq(userId), any());
            mockMvc.perform(multipart(baseUrl + "/scan").file(image()).session(session))
                .andExpect(status().is(error.getKey().value()))
                .andExpect(jsonPath("$.message").value(error.getValue()));
        }
    }

    @Test
    void testConfirmReceipt() throws Exception {
        when(service.confirmReceipt(eq(userId), eq(receiptId), anyMap()))
            .thenReturn(receiptWithProducts("APPROVED", "products"));
        mockMvc.perform(post(confirmUrl).session(session)
                .contentType(MediaType.APPLICATION_JSON).content(confirmJson))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("APPROVED"))
            .andExpect(jsonPath("$.products.length()").value(1))
            .andExpect(jsonPath("$.products[0].productName").value("Coffee Maker"));
        verify(service).confirmReceipt(eq(userId), eq(receiptId), anyMap());
    }

    @Test
    void testConfirmationErrors() throws Exception {
        Map<HttpStatus, String> errors = Map.of(
            HttpStatus.BAD_REQUEST, "At least one product is required.",
            HttpStatus.NOT_FOUND, "Receipt not found.",
            HttpStatus.CONFLICT, "Only processed receipts can be confirmed.");
        for (var error : errors.entrySet()) {
            doThrow(new ApiException(error.getKey(), error.getValue()))
                .when(service).confirmReceipt(eq(userId), eq(receiptId), anyMap());
            String body = error.getKey() == HttpStatus.BAD_REQUEST ? "{\"products\":[]}" : confirmJson;
            mockMvc.perform(post(confirmUrl).session(session)
                    .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is(error.getKey().value()))
                .andExpect(jsonPath("$.message").value(error.getValue()));
        }
    }

    @Test
    void testReceiptHistory() throws Exception {
        when(service.getAllReceipts(userId, null))
            .thenReturn(List.of(receipt("APPROVED")), List.of());
        when(service.getAllReceipts(userId, "FAILED"))
            .thenReturn(List.of(receipt("FAILED")));
        mockMvc.perform(get(baseUrl).session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].receiptId").value(receiptId));
        mockMvc.perform(get(baseUrl).session(session))
            .andExpect(status().isOk()).andExpect(content().json("[]"));
        mockMvc.perform(get(baseUrl).session(session).param("status", "FAILED"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].status").value("FAILED"));
        verify(service).getAllReceipts(userId, "FAILED");
    }

    @Test
    void testReceiptDetails() throws Exception {
        when(service.getReceiptById(userId, receiptId))
            .thenReturn(receiptWithProducts("APPROVED", "products"))
            .thenThrow(new ApiException(HttpStatus.NOT_FOUND, "Receipt not found."));
        mockMvc.perform(get(baseUrl + "/10").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.receiptId").value(receiptId))
            .andExpect(jsonPath("$.products[0].productName").value("Coffee Maker"));
        mockMvc.perform(get(baseUrl + "/10").session(session))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value("Receipt not found."));
    }

    @Test
    void testInvalidStatusFilter() throws Exception {
        when(service.getAllReceipts(userId, "INVALID"))
            .thenThrow(new ApiException(HttpStatus.BAD_REQUEST, "Invalid receipt status."));
        mockMvc.perform(get(baseUrl).session(session).param("status", "INVALID"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Invalid receipt status."));
    }

    @Test
    void testInvalidRequests() throws Exception {
        mockMvc.perform(multipart(baseUrl + "/scan").session(session))
            .andExpect(status().isBadRequest());
        mockMvc.perform(post(confirmUrl).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("{"))
            .andExpect(status().isBadRequest());
        mockMvc.perform(get(baseUrl + "/abc").session(session))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void testAuthentication() throws Exception {
        mockMvc.perform(multipart(baseUrl + "/scan").file(image()))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(post(confirmUrl)
                .contentType(MediaType.APPLICATION_JSON).content(confirmJson))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(get(baseUrl))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(get(baseUrl + "/10"))
            .andExpect(status().isUnauthorized());
        session.setAttribute(SessionAuthHelper.SESSION_USER_ID, "1");
        mockMvc.perform(get(baseUrl).session(session))
            .andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }
}