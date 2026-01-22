package com.example.invoiceapi.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

@Entity
@Table(name = "invoice_items")
public class InvoiceItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "invoice_id")
    @JsonIgnore
    private Invoice invoice;

    @Column(name = "product_id")
    private Long productId;

    private int quantity;

    @Column(name = "price_at_purchase")
    private int priceAtPurchase;

    private int subtotal;

    // Required by JPA
    protected InvoiceItem() {}

    public InvoiceItem(Long productId, int quantity, int priceAtPurchase, int subtotal) {
        this.productId = productId;
        this.quantity = quantity;
        this.priceAtPurchase = priceAtPurchase;
        this.subtotal = subtotal;
    }

    // Getters and Setters
    public Long getId() {
        return id;
    }

    public Invoice getInvoice() {
        return invoice;
    }

    public void setInvoice(Invoice invoice) {
        this.invoice = invoice;
    }

    public Long getProductId() {
        return productId;
    }

    public int getQuantity() {
        return quantity;
    }

    public int getPriceAtPurchase() {
        return priceAtPurchase;
    }

    public int getSubtotal() {
        return subtotal;
    }
}
