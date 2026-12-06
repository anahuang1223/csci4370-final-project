package com.dbfinalproject;

import com.dbfinalproject.exception.ApiException;
import com.dbfinalproject.repository.ReceiptRepository;
import com.dbfinalproject.service.ReceiptService;
import com.dbfinalproject.service.GeminiService;
import org.junit.jupiter.api.*;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import java.io.IOException;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReceiptServiceTest {
    private ReceiptRepository repository;
    private GeminiService gemini;
    private ReceiptService service;
    private final int userId = 1;
    private final int receiptId = 10;

    @BeforeEach
    void setUp() {
        repository = mock(ReceiptRepository.class);
        gemini = mock(GeminiService.class);
        service = new ReceiptService(repository, gemini);
    }

    private MockMultipartFile image() {
        return new MockMultipartFile("file", "receipt.jpg", "image/jpeg",
            new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00});
    }

    private Map<String, Object> product() {
        Map<String, Object> product = new LinkedHashMap<>();
        product.put("productName", "Coffee Maker");
        product.put("brand", "Test Brand");
        product.put("modelNumber", null);
        product.put("upc", null);
        return product;
    }

    private Map<String, Object> receipt(String status) {
        return new LinkedHashMap<>(Map.of("receiptId", receiptId,
            "fileName", "receipt.jpg", "status", status));
    }

    private Map<String, Object> request(Map<String, Object> product) {
        return Map.of("products", List.of(product));
    }

    @Test
    void testScanReceipt() throws Exception {
        MockMultipartFile file = image();
        List<Map<String, Object>> products = List.of(product());
        when(repository.createReceipt(userId, "receipt.jpg")).thenReturn(receiptId);
        when(gemini.extractProducts(file.getBytes(), "image/jpeg")).thenReturn(products);
        when(repository.updateReceiptStatus(userId, receiptId, "PROCESSED")).thenReturn(true);
        when(repository.findReceiptById(userId, receiptId)).thenReturn(receipt("PROCESSED"));
        Map<String, Object> result = service.scanReceipt(userId, file);
        assertEquals("PROCESSED", result.get("status"));
        assertEquals(receiptId, result.get("receiptId"));
        assertEquals(products, result.get("extractedProducts"));
        verify(repository, never()).confirmReceipt(anyInt(), anyInt(), anyList());
    }

    @Test
    void testScanFailure() throws Exception {
        MockMultipartFile file = image();
        when(repository.createReceipt(userId, "receipt.jpg")).thenReturn(receiptId);
        when(gemini.extractProducts(file.getBytes(), "image/jpeg")).thenThrow(new IOException());
        ApiException error = assertThrows(ApiException.class, () -> service.scanReceipt(userId, file));
        assertEquals(HttpStatus.BAD_GATEWAY, error.getStatus());
        verify(repository).updateReceiptStatus(userId, receiptId, "FAILED");
        verify(repository, never()).confirmReceipt(anyInt(), anyInt(), anyList());
    }

    @Test
    void testInvalidFiles() {
        MockMultipartFile[] files = {
            null,
            new MockMultipartFile("file", "empty.jpg", "image/jpeg", new byte[0]),
            new MockMultipartFile("file", "large.jpg", "image/jpeg", new byte[5 * 1024 * 1024 + 1]),
            new MockMultipartFile("file", "receipt.txt", "text/plain", new byte[]{1}),
            new MockMultipartFile("file", "fake.jpg", "image/jpeg", new byte[]{1})
        };
        HttpStatus[] statuses = {
            HttpStatus.BAD_REQUEST, HttpStatus.BAD_REQUEST,
            HttpStatus.PAYLOAD_TOO_LARGE, HttpStatus.UNSUPPORTED_MEDIA_TYPE,
            HttpStatus.UNSUPPORTED_MEDIA_TYPE
        };
        for (int i = 0; i < files.length; i++) {
            MockMultipartFile file = files[i];
            ApiException error = assertThrows(ApiException.class, () -> service.scanReceipt(userId, file));
            assertEquals(statuses[i], error.getStatus());
        }
        verifyNoInteractions(repository, gemini);
    }

    @Test
    void testConfirmReceipt() throws Exception {
        List<Map<String, Object>> products = List.of(product());
        Map<String, Object> expected = receipt("APPROVED");
        expected.put("products", products);
        when(repository.confirmReceipt(userId, receiptId, products)).thenReturn(expected);
        assertEquals(expected, service.confirmReceipt(userId, receiptId, request(product())));
        verify(repository).confirmReceipt(userId, receiptId, products);
        verifyNoInteractions(gemini);
    }

    @Test
    void testInvalidProducts() {
        List<Map<String, Object>> requests = List.of(
            Map.of("products", List.of()),
            request(Map.of("brand", "Test Brand")),
            request(Map.of("productName", " ")),
            request(Map.of("productName", "Coffee Maker", "upc", 12345)),
            request(Map.of("productName", "A".repeat(501))),
            request(Map.of("productName", "Coffee Maker", "brand", "A".repeat(256))),
            request(Map.of("productName", "Coffee Maker", "modelNumber", "A".repeat(256))),
            request(Map.of("productName", "Coffee Maker", "upc", "1".repeat(33)))
        );
        for (Map<String, Object> body : requests) {
            ApiException error = assertThrows(ApiException.class,
                () -> service.confirmReceipt(userId, receiptId, body));
            assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        }
        verifyNoInteractions(repository, gemini);
    }

    @Test
    void testNormalizeProducts() throws Exception {
        Map<String, Object> input = Map.of("productName", "  Coffee Maker  ",
            "brand", "  Test Brand  ", "modelNumber", "", "upc", " ");
        List<Map<String, Object>> products = List.of(product());
        Map<String, Object> expected = receipt("APPROVED");
        expected.put("products", products);
        when(repository.confirmReceipt(userId, receiptId, products)).thenReturn(expected);
        service.confirmReceipt(userId, receiptId, request(input));
        verify(repository).confirmReceipt(userId, receiptId, products);
    }

    @Test
    void testConfirmationRestrictions() throws Exception {
        when(repository.confirmReceipt(userId, receiptId, List.of(product())))
            .thenReturn(null, receipt("APPROVED"));
        ApiException missing = assertThrows(ApiException.class,
            () -> service.confirmReceipt(userId, receiptId, request(product())));
        assertEquals(HttpStatus.NOT_FOUND, missing.getStatus());
        ApiException duplicate = assertThrows(ApiException.class,
            () -> service.confirmReceipt(userId, receiptId, request(product())));
        assertEquals(HttpStatus.CONFLICT, duplicate.getStatus());
    }

    @Test
    void testReceiptHistory() throws Exception {
        List<Map<String, Object>> receipts = List.of(receipt("APPROVED"));
        when(repository.findAllReceipts(userId, null)).thenReturn(receipts);
        when(repository.findAllReceipts(userId, "APPROVED")).thenReturn(receipts);
        assertEquals(receipts, service.getAllReceipts(userId, null));
        assertEquals(receipts, service.getAllReceipts(userId, "APPROVED"));
        assertThrows(ApiException.class, () -> service.getAllReceipts(userId, "INVALID"));
        verify(repository, never()).findAllReceipts(userId, "INVALID");
    }

    @Test
    void testReceiptDetails() throws Exception {
        Map<String, Object> expected = receipt("APPROVED");
        expected.put("products", List.of(product()));
        when(repository.findReceiptDetails(userId, receiptId)).thenReturn(expected, null);
        assertEquals(expected, service.getReceiptById(userId, receiptId));
        ApiException error = assertThrows(ApiException.class,
            () -> service.getReceiptById(userId, receiptId));
        assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
    }
}