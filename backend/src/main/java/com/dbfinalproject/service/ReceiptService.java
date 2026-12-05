package com.dbfinalproject.service;

import com.dbfinalproject.exception.ApiException;
import com.dbfinalproject.repository.ReceiptRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class ReceiptService {
    private static final long MAX_FILE_SIZE = 5 * 1024 * 1024;
    private static final Set<String> VALID_STATUSES = Set.of(
        "PENDING", "PROCESSED", "FAILED", "APPROVED");
    private final ReceiptRepository receiptRepository;
    private final GeminiService geminiService;

    public ReceiptService(ReceiptRepository receiptRepository, GeminiService geminiService) {
        this.receiptRepository = receiptRepository;
        this.geminiService = geminiService;
    }

    // Validate and scan a receipt without saving extracted products.
    public Map<String, Object> scanReceipt(int userId, MultipartFile file) throws SQLException {
        validateFile(file);
        byte[] image;
        try {
            image = file.getBytes();
        } catch (IOException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unable to read receipt image.");
        }

        String mimeType = detectImageType(image);
        String fileName = file.getOriginalFilename();
        if (fileName == null || fileName.isBlank()) {
            fileName = "receipt";
        }
        fileName = fileName.replace('\\', '/');
        fileName = fileName.substring(fileName.lastIndexOf('/') + 1).strip();
        if (fileName.isBlank() || fileName.length() > 255) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid receipt filename.");
        }

        int receiptId = receiptRepository.createReceipt(userId, fileName);
        List<Map<String, Object>> extractedProducts;
        try {
            extractedProducts = geminiService.extractProducts(image, mimeType);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            receiptRepository.updateReceiptStatus(userId, receiptId, "FAILED");
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Receipt scanning was interrupted. Please try again.");
        } catch (IOException | RuntimeException e) {
            receiptRepository.updateReceiptStatus(userId, receiptId, "FAILED");
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Unable to scan receipt. Please try again.");
        }

        if (!receiptRepository.updateReceiptStatus(userId, receiptId, "PROCESSED")) {
            throw new ApiException(HttpStatus.CONFLICT, "Unable to update receipt status.");
        }
        Map<String, Object> receipt = receiptRepository.findReceiptById(userId, receiptId);
        if (receipt == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Receipt not found.");
        }
        receipt.put("extractedProducts", extractedProducts);
        return receipt;
    }

    // Confirm reviewed products and save them to inventory.
    public Map<String, Object> confirmReceipt(int userId, int receiptId, Map<String, Object> request) throws SQLException {
        if (request == null || !(request.get("products") instanceof List<?> products) || products.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "At least one product is required.");
        }

        List<Map<String, Object>> validatedProducts = new ArrayList<>();
        for (Object item : products) {
            if (!(item instanceof Map<?, ?> product)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid product information.");
            }
            Map<String, Object> validated = new LinkedHashMap<>();
            validated.put("productName", validateString(product.get("productName"), "productName", 500, true));
            validated.put("brand", validateString(product.get("brand"), "brand", 255, false));
            validated.put("modelNumber", validateString(product.get("modelNumber"), "modelNumber", 255, false));
            validated.put("upc", validateString(product.get("upc"), "upc", 32, false));
            validatedProducts.add(validated);
        }

        Map<String, Object> receipt = receiptRepository.confirmReceipt(userId, receiptId, validatedProducts);
        if (receipt == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Receipt not found.");
        }
        if (!receipt.containsKey("products")) {
            throw new ApiException(HttpStatus.CONFLICT, "Only processed receipts can be confirmed.");
        }
        return receipt;
    }

    // Retrieve receipt history with optional status filtering.
    public List<Map<String, Object>> getAllReceipts(int userId, String status) throws SQLException {
        if (status != null && !status.isBlank()) {
            status = status.strip();
            if (!VALID_STATUSES.contains(status)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid receipt status.");
            }
        } else {
            status = null;
        }
        return receiptRepository.findAllReceipts(userId, status);
    }

    // Retrieve an owned receipt and its associated products.
    public Map<String, Object> getReceiptById(int userId, int receiptId) throws SQLException {
        Map<String, Object> receipt = receiptRepository.findReceiptDetails(userId, receiptId);
        if (receipt == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Receipt not found.");
        }
        return receipt;
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A receipt image is required.");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "Receipt image cannot exceed 5 MB.");
        }
        String mimeType = file.getContentType();
        if (!"image/jpeg".equals(mimeType) && !"image/png".equals(mimeType)) {
            throw new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Only JPEG and PNG images are supported.");
        }
    }

    // Check image signatures instead of trusting only the supplied content type.
    private String detectImageType(byte[] image) {
        if (image.length >= 3
            && (image[0] & 0xFF) == 0xFF
            && (image[1] & 0xFF) == 0xD8
            && (image[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (image.length >= 8
            && (image[0] & 0xFF) == 0x89
            && image[1] == 0x50
            && image[2] == 0x4E
            && image[3] == 0x47
            && image[4] == 0x0D
            && image[5] == 0x0A
            && image[6] == 0x1A
            && image[7] == 0x0A) {
            return "image/png";
        }
        throw new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Invalid receipt image.");
    }

    // Apply the same product constraints as the inventory service.
    private String validateString(Object value, String fieldName, int maxLength, boolean required) {
        if (value != null && !(value instanceof String)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must be a string.");
        }
        String text = value == null ? null : ((String) value).strip();
        if (text == null || text.isBlank()) {
            if (required) {
                throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is required.");
            }
            return null;
        }
        if (text.length() > maxLength) {
            throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " cannot exceed " + maxLength + " characters.");
        }
        return text;
    }
}