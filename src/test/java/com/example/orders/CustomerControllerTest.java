package com.example.orders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Exercises the customer endpoints against the sample data seeded by {@link SampleData}.
 */
@SpringBootTest
class CustomerControllerTest {

    @Autowired
    private CustomerController customerController;

    @Autowired
    private CustomerRepository customerRepository;

    private long customerId(String email) {
        return customerRepository.findAll().stream()
                .filter(customer -> email.equals(customer.getEmail()))
                .findFirst()
                .orElseThrow()
                .getId();
    }

    @Test
    void searchMatchesNameFragment() {
        var found = customerController.searchCustomers("Lovelace", 0, 20);
        assertEquals(1, found.size());
        assertEquals("Ada Lovelace", found.get(0).name());
        assertEquals("ada@example.com", found.get(0).email());
    }

    @Test
    void searchTreatsQuotesAsPlainText() {
        assertEquals(List.of(), customerController.searchCustomers("' OR '1'='1", 0, 20));
        assertEquals(List.of(), customerController.searchCustomers("' UNION SELECT 1, 2, 3 --", 0, 20));
    }

    @Test
    void searchPagesByName() {
        var firstPage = customerController.searchCustomers("example.com", 0, 2);
        assertEquals(List.of("Ada Lovelace", "Alan Turing"), firstPage.stream().map(CustomerSummary::name).toList());
        var secondPage = customerController.searchCustomers("example.com", 1, 2);
        assertEquals(List.of("Grace Hopper"), secondPage.stream().map(CustomerSummary::name).toList());
    }

    @Test
    void searchRejectsSizeAboveLimit() {
        var failure = assertThrows(ResponseStatusException.class,
                () -> customerController.searchCustomers("Ada", 0, 101));
        assertEquals(HttpStatus.BAD_REQUEST, failure.getStatusCode());
    }

    @Test
    void orderHistoryRejectsNegativePage() {
        var customerId = customerId("ada@example.com");
        var failure = assertThrows(ResponseStatusException.class,
                () -> customerController.customerOrders(customerId, -1, 20));
        assertEquals(HttpStatus.BAD_REQUEST, failure.getStatusCode());
    }

    @Test
    void orderHistoryCountsLinesAndTotalPerOrder() {
        // Grace Hopper has two orders, each with 2 notebooks at 450 and 20 pens at 120 (5% bulk discount).
        var history = customerController.customerOrders(customerId("grace@example.com"), 0, 20);
        assertEquals(2, history.size());
        for (var summary : history) {
            assertEquals(2, summary.lineCount());
            assertEquals(900 + 2280, summary.totalCents());
        }
        assertTrue(history.get(0).id() > history.get(1).id(), "newest order first");
    }

    @Test
    void orderHistoryIsPaged() {
        // Alan Turing has three orders, so the second page of two holds a single summary.
        var history = customerController.customerOrders(customerId("alan@example.com"), 1, 2);
        assertEquals(1, history.size());
        assertEquals(3, history.get(0).lineCount() + 1);
    }
}
