package com.example.invoiceapi.dto;

import java.util.List;

public class InvoiceCreateRequest {
    private List<InvoiceItemRequest> items;

    // Getters and Setters
    public List<InvoiceItemRequest> getItems() {
        return items;
    }

    public void setItems(List<InvoiceItemRequest> items) {
        this.items = items;
    }
}
