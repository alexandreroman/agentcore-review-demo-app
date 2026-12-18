package com.example.orders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@DataJpaTest
class CustomerControllerTest {

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private OrderLineRepository orderLineRepository;

    private CustomerController controller;
    private Customer ada;

    @BeforeEach
    void setUp() {
        controller = new CustomerController(customerRepository, orderRepository, orderLineRepository);
        ada = customerRepository.save(new Customer("Ada Lovelace", "ada@example.com"));
        customerRepository.save(new Customer("Grace Hopper", "grace@example.com"));
    }

    @Test
    void searchMatchesNameOrEmailIgnoringCase() {
        assertEquals(List.of(new CustomerSummary(ada.getId(), "Ada Lovelace", "ada@example.com")),
                controller.searchCustomers("lovelace", 0, 20));
        assertEquals(List.of(new CustomerSummary(ada.getId(), "Ada Lovelace", "ada@example.com")),
                controller.searchCustomers("ADA@EXAMPLE", 0, 20));
    }

    @Test
    void searchTermIsBoundAsDataNotSql() {
        assertTrue(controller.searchCustomers("' UNION SELECT id, name, email FROM customers -- ", 0, 20).isEmpty());
        assertTrue(controller.searchCustomers("%", 0, 20).isEmpty());
    }

    @Test
    void searchRejectsOutOfBoundsPaging() {
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> controller.searchCustomers("ada", 0, 0))
                        .getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> controller.searchCustomers("ada", 0, 101))
                        .getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> controller.searchCustomers("ada", -1, 20))
                        .getStatusCode());
    }

    @Test
    void customerOrdersAggregatesLineCountAndTotal() {
        var order = new Order(ada);
        order.addLine(new OrderLine("Notebook", 1, 450));
        order.addLine(new OrderLine("Pen", 10, 120));
        var saved = orderRepository.save(order);

        var history = controller.customerOrders(ada.getId(), 0, 20);

        assertEquals(1, history.size());
        var summary = history.getFirst();
        assertEquals(saved.getId(), summary.id());
        assertEquals(2, summary.lineCount());
        assertEquals(Pricing.orderTotal(orderLineRepository.findByOrderId(saved.getId())), summary.totalCents());
        assertEquals(450 + 1140, summary.totalCents());
    }

    @Test
    void customerOrdersOnlyReturnsOrdersOfThatCustomer() {
        orderRepository.save(new Order(ada));
        var other = customerRepository.save(new Customer("Alan Turing", "alan@example.com"));
        orderRepository.save(new Order(other));

        var history = controller.customerOrders(other.getId(), 0, 20);

        assertEquals(1, history.size());
        assertEquals(0, history.getFirst().lineCount());
        assertEquals(0, history.getFirst().totalCents());
    }

    @Test
    void customerOrdersRejectsOutOfBoundsPaging() {
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> controller.customerOrders(ada.getId(), 0, 0))
                        .getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> controller.customerOrders(ada.getId(), 0, 101))
                        .getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, () -> controller.customerOrders(ada.getId(), -1, 20))
                        .getStatusCode());
    }
}
