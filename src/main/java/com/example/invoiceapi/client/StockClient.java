package com.example.invoiceapi.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

@Component
public class StockClient {
    private final RestTemplate restTemplate;
    private final String baseUrl;

    public StockClient(RestTemplate restTemplate, @Value("${stock.api.url}") String baseUrl) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl;
    }

    public int getStockTotal(Long productId) {
        // Assuming you add a GET /stock/{id}/total endpoint to StockController
        return restTemplate.getForObject(baseUrl + "/" + productId + "/total", Integer.class);
    }

    public void sellProduct(Long productId, int quantity) {
        ResponseEntity<String> response = restTemplate.postForEntity(
                baseUrl + "/" + productId + "/sell?quantity=" + quantity, null, String.class);
        if (response.getStatusCode() != HttpStatus.OK) {
            throw new HttpClientErrorException(response.getStatusCode(), "Stock deduction failed: " + response.getBody());
        }
    }
}