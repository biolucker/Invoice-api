package com.example.invoiceapi.service;

import com.example.invoiceapi.client.ProductClient;
import com.example.invoiceapi.client.StockClient;
import com.example.invoiceapi.dto.InvoiceCreateRequest;
import com.example.invoiceapi.dto.InvoiceItemRequest;
import com.example.invoiceapi.model.Invoice;
import com.example.invoiceapi.model.InvoiceItem;
import com.example.invoiceapi.model.InvoiceStatus;
import com.example.invoiceapi.repository.InvoiceRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class InvoiceService {

    private final InvoiceRepository invoiceRepository;
    private final ProductClient productClient;
    private final StockClient stockClient;
    private final double ivaRate;

    public InvoiceService(
            InvoiceRepository invoiceRepository,
            ProductClient productClient,
            StockClient stockClient,
            @Value("${iva.rate}") double ivaRate
    ) {
        this.invoiceRepository = invoiceRepository;
        this.productClient = productClient;
        this.stockClient = stockClient;
        this.ivaRate = ivaRate;
    }

    // ────────────────────────────────────────────────
    // CREATE
    // ────────────────────────────────────────────────
    @Transactional
    public Invoice createInvoice(InvoiceCreateRequest request) {
        int subtotal = 0;
        Invoice invoice = new Invoice(InvoiceStatus.UNPAID, 0, 0, 0, LocalDateTime.now());

        for (InvoiceItemRequest itemReq : request.getItems()) {
            ProductClient.ProductDto product = productClient.getProductById(itemReq.getProductId());
            if (product == null) {
                throw new RuntimeException("Product not found: " + itemReq.getProductId());
            }

            int availableStock = stockClient.getStockTotal(itemReq.getProductId());
            if (availableStock < itemReq.getQuantity()) {
                throw new IllegalStateException("Not enough stock for product: " + itemReq.getProductId());
            }

            int itemSubtotal = itemReq.getQuantity() * product.getPrice();
            subtotal += itemSubtotal;

            InvoiceItem item = new InvoiceItem(
                    itemReq.getProductId(),
                    itemReq.getQuantity(),
                    product.getPrice(),
                    itemSubtotal
            );
            invoice.addItem(item);
        }

        int iva = (int) (subtotal * ivaRate);
        int total = subtotal + iva;

        invoice.setSubtotal(subtotal);
        invoice.setIva(iva);
        invoice.setTotal(total);

        Invoice saved = invoiceRepository.save(invoice);

        // Deduct stock
        for (InvoiceItem item : saved.getItems()) {
            stockClient.sellProduct(item.getProductId(), item.getQuantity());
        }

        return saved;
    }

    // ────────────────────────────────────────────────
    // READ - Filtered & Sorted
    // ────────────────────────────────────────────────
    public List<Invoice> getFilteredInvoices(
            InvoiceStatus status,
            LocalDate fromDate,
            LocalDate toDate,
            String sortBy,
            String direction
    ) {
        Specification<Invoice> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }

            if (fromDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(
                        root.get("createdAt"),
                        fromDate.atStartOfDay()
                ));
            }

            if (toDate != null) {
                predicates.add(cb.lessThanOrEqualTo(
                        root.get("createdAt"),
                        toDate.atTime(23, 59, 59)
                ));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Sort sort = Sort.by(
                Sort.Direction.fromString(direction.toUpperCase()),
                sortBy
        );

        // Use PageRequest instead of Pageable.unpaged().withSort()
        Pageable pageable = PageRequest.of(0, Integer.MAX_VALUE, sort);

        return invoiceRepository.findAll(spec, pageable).getContent();
    }

    public Invoice getInvoiceById(Long id) {
        return invoiceRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Invoice not found with id " + id));
    }

    // ────────────────────────────────────────────────
    // UPDATE STATUS
    // ────────────────────────────────────────────────
    @Transactional
    public Invoice updateStatus(Long id, InvoiceStatus newStatus) {
        Invoice invoice = getInvoiceById(id);
        invoice.setStatus(newStatus);
        return invoiceRepository.save(invoice);
    }

    // ────────────────────────────────────────────────
    // CANCEL (recommended instead of hard delete)
    // ────────────────────────────────────────────────
    @Transactional
    public Invoice cancelInvoice(Long id) {
        Invoice invoice = getInvoiceById(id);

        if (invoice.getStatus() == InvoiceStatus.CANCELLED) {
            throw new IllegalStateException("Invoice is already cancelled");
        }

        if (invoice.getStatus() == InvoiceStatus.PAID) {
            throw new IllegalStateException("Cannot cancel a paid invoice");
        }

        invoice.setStatus(InvoiceStatus.CANCELLED);

        // Optional: refund stock
        // for (InvoiceItem item : invoice.getItems()) {
        //     stockClient.ingress(item.getProductId(), item.getQuantity());
        // }

        return invoiceRepository.save(invoice);
    }

    // ────────────────────────────────────────────────
    // SALES SUMMARY / REPORT
    // ────────────────────────────────────────────────
    public Map<String, Object> getSalesSummary(LocalDate fromDate, LocalDate toDate) {
        Specification<Invoice> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("status"), InvoiceStatus.PAID));

            if (fromDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(
                        root.get("createdAt"),
                        fromDate.atStartOfDay()
                ));
            }
            if (toDate != null) {
                predicates.add(cb.lessThanOrEqualTo(
                        root.get("createdAt"),
                        toDate.atTime(23, 59, 59)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        List<Invoice> paid = invoiceRepository.findAll(spec);

        int totalSales = paid.stream().mapToInt(Invoice::getTotal).sum();
        int count = paid.size();

        Map<InvoiceStatus, Long> byStatus = invoiceRepository.findAll().stream()
                .collect(Collectors.groupingBy(Invoice::getStatus, Collectors.counting()));

        // Safe period map
        Map<String, Object> period = new LinkedHashMap<>();
        if (fromDate != null) period.put("from", fromDate);
        if (toDate != null)   period.put("to", toDate);
        if (period.isEmpty()) period.put("range", "All available data");

        return Map.of(
                "totalSalesAmount",   totalSales,
                "paidInvoicesCount",  count,
                "invoicesByStatus",   byStatus,
                "period",             period
        );
    }
}