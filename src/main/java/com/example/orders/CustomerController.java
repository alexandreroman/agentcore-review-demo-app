package com.example.orders;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/customers")
class CustomerController {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MIN_TERM_LENGTH = 3;
    private static final int MAX_TERM_LENGTH = 100;

    private final CustomerRepository customerRepository;
    private final OrderRepository orderRepository;
    private final OrderLineRepository orderLineRepository;

    CustomerController(CustomerRepository customerRepository, OrderRepository orderRepository,
            OrderLineRepository orderLineRepository) {
        this.customerRepository = customerRepository;
        this.orderRepository = orderRepository;
        this.orderLineRepository = orderLineRepository;
    }

    @GetMapping("/search")
    @Transactional(readOnly = true)
    List<CustomerSummary> searchCustomers(@RequestParam String q, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var term = searchTerm(q);
        var byName = pageRequest(page, size, Sort.by("name"));
        return customerRepository.searchByNameOrEmail(term, byName).stream()
                .map(CustomerSummary::from)
                .toList();
    }

    @GetMapping("/{customerId}/orders")
    @Transactional(readOnly = true)
    List<OrderSummary> customerOrders(@PathVariable long customerId, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var newestFirst = pageRequest(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        var orders = orderRepository.findByCustomerId(customerId, newestFirst);
        if (orders.isEmpty()) {
            return List.of();
        }
        var orderIds = orders.stream()
                .map(Order::getId)
                .toList();
        Map<Long, List<OrderLineSummary>> linesByOrderId = orderLineRepository.findSummariesByOrderIdIn(orderIds)
                .stream()
                .collect(Collectors.groupingBy(OrderLineSummary::getOrderId));
        return orders.stream()
                .map(order -> OrderSummary.from(order, linesByOrderId.getOrDefault(order.getId(), List.of())))
                .toList();
    }

    /**
     * Validates the search term and escapes the LIKE wildcards {@code %} and {@code _} (and the escape
     * character {@code !} itself), so that a term such as {@code %} cannot match every customer.
     */
    private static String searchTerm(String q) {
        var term = q == null ? "" : q.strip();
        if (term.length() < MIN_TERM_LENGTH || term.length() > MAX_TERM_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "q must be between " + MIN_TERM_LENGTH + " and " + MAX_TERM_LENGTH + " characters");
        }
        return term.replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
    }

    private static PageRequest pageRequest(int page, int size, Sort sort) {
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "size must be between 1 and " + MAX_PAGE_SIZE);
        }
        if (page < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "page must not be negative");
        }
        return PageRequest.of(page, size, sort);
    }
}
