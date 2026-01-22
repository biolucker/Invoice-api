package com.example.invoiceapi.controller;

import com.example.invoiceapi.dto.InvoiceCreateRequest;
import com.example.invoiceapi.model.Invoice;
import com.example.invoiceapi.model.InvoiceStatus;
import com.example.invoiceapi.service.InvoiceService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.springframework.format.annotation.DateTimeFormat.ISO.DATE;

@RestController
@RequestMapping("/invoices")
public class InvoiceController {

    private final InvoiceService invoiceService;

    public InvoiceController(InvoiceService invoiceService) {
        this.invoiceService = invoiceService;
    }

    // CREATE
    @PostMapping
    public ResponseEntity<Invoice> create(@RequestBody InvoiceCreateRequest request) {
        Invoice created = invoiceService.createInvoice(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    // READ - filtered list
    @GetMapping
    public List<Invoice> getInvoices(
            @RequestParam(required = false) InvoiceStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DATE) LocalDate toDate,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {

        return invoiceService.getFilteredInvoices(status, fromDate, toDate, sortBy, direction);
    }

    // READ - single
    @GetMapping("/{id}")
    public Invoice getById(@PathVariable Long id) {
        return invoiceService.getInvoiceById(id);
    }

    // UPDATE status
    @PutMapping("/{id}/status")
    public Invoice updateStatus(
            @PathVariable Long id,
            @RequestParam InvoiceStatus status) {
        return invoiceService.updateStatus(id, status);
    }

    // CANCEL
    @PutMapping("/{id}/cancel")
    public Invoice cancel(@PathVariable Long id) {
        return invoiceService.cancelInvoice(id);
    }

    // SUMMARY / REPORT
    @GetMapping("/summary")
    public Map<String, Object> getSummary(
            @RequestParam(required = false) @DateTimeFormat(iso = DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DATE) LocalDate to) {
        return invoiceService.getSalesSummary(from, to);
    }
}