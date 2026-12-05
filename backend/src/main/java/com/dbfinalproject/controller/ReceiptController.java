package com.dbfinalproject.controller;

import com.dbfinalproject.security.SessionAuthHelper;
import com.dbfinalproject.service.ReceiptService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/receipts")
public class ReceiptController {
    private final ReceiptService receiptService;
    private final SessionAuthHelper sessionAuthHelper;

    public ReceiptController(ReceiptService receiptService, SessionAuthHelper sessionAuthHelper) {
        this.receiptService = receiptService;
        this.sessionAuthHelper = sessionAuthHelper;
    }

    // Scan an uploaded receipt image.
    @PostMapping(value = "/scan", consumes = "multipart/form-data")
    public ResponseEntity<Map<String, Object>> scanReceipt(
            @RequestParam("file") MultipartFile file, HttpServletRequest request) throws SQLException {
        int userId = sessionAuthHelper.requireCurrentUserId(request);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(receiptService.scanReceipt(userId, file));
    }

    // Confirm reviewed products and save them to inventory.
    @PostMapping("/{id}/confirm")
    public ResponseEntity<Map<String, Object>> confirmReceipt(
            @PathVariable("id") int receiptId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) throws SQLException {
        int userId = sessionAuthHelper.requireCurrentUserId(request);
        return ResponseEntity.ok(receiptService.confirmReceipt(userId, receiptId, body));
    }

    // Retrieve receipt history.
    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> getAllReceipts(
            @RequestParam(value = "status", required = false) String status,
            HttpServletRequest request) throws SQLException {
        int userId = sessionAuthHelper.requireCurrentUserId(request);
        return ResponseEntity.ok(receiptService.getAllReceipts(userId, status));
    }

    // Retrieve receipt details and associated products.
    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getReceiptById(
            @PathVariable("id") int receiptId, HttpServletRequest request) throws SQLException {
        int userId = sessionAuthHelper.requireCurrentUserId(request);
        return ResponseEntity.ok(receiptService.getReceiptById(userId, receiptId));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, String>> handleUploadSize(MaxUploadSizeExceededException ex) {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
            .body(Map.of("message", "Receipt image cannot exceed 5 MB."));
    }
}