package com.demo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.ResponseEntity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.HashMap;
import java.util.UUID;

@SpringBootApplication
public class OrderServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(OrderServiceApplication.class, args);
    }
}

@Configuration
class AppConfig {
    @Bean
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }
}

@RestController
@RequestMapping("/api/orders")
class OrderController {

    private static final Logger logger = LoggerFactory.getLogger(OrderController.class);

    @Value("${inventory.service.url:http://inventory-service:8080}")
    private String inventoryServiceUrl;

    @Autowired
    private RestTemplate restTemplate;

    @PostMapping
    public ResponseEntity<Map<String, Object>> createOrder(@RequestBody Map<String, Object> orderRequest) {
        long startTime = System.currentTimeMillis();
        String orderId = UUID.randomUUID().toString();
        
        logger.info("Creating order: {}", orderId);

        try {
            // Call inventory service to check and reserve stock
            Map<String, Object> inventoryRequest = new HashMap<>();
            inventoryRequest.put("orderId", orderId);
            inventoryRequest.put("productId", orderRequest.getOrDefault("productId", "PROD-001"));
            inventoryRequest.put("quantity", orderRequest.getOrDefault("quantity", 1));

            ResponseEntity<Map> inventoryResponse = restTemplate.postForEntity(
                inventoryServiceUrl + "/api/inventory/reserve",
                inventoryRequest,
                Map.class
            );

            long duration = System.currentTimeMillis() - startTime;
            logger.info("Order {} completed in {}ms", orderId, duration);

            Map<String, Object> response = new HashMap<>();
            response.put("orderId", orderId);
            response.put("status", "COMPLETED");
            response.put("processingTimeMs", duration);
            response.put("inventoryStatus", inventoryResponse.getBody());

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Order {} failed: {}", orderId, e.getMessage());
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("orderId", orderId);
            errorResponse.put("status", "FAILED");
            errorResponse.put("error", e.getMessage());
            return ResponseEntity.status(500).body(errorResponse);
        }
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        Map<String, String> health = new HashMap<>();
        health.put("status", "UP");
        health.put("service", "order-service");
        return ResponseEntity.ok(health);
    }
}
