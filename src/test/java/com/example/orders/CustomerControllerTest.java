package com.example.orders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CustomerControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Test
    void searchFindsCustomerByNameFragment() throws Exception {
        customerRepository.save(new Customer("Zoe Quine", "zoe.quine@test.example"));

        mockMvc.perform(get("/customers/search").param("q", "quin"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Zoe Quine"))
                .andExpect(jsonPath("$[0].email").value("zoe.quine@test.example"));
    }

    @Test
    void searchTreatsQuotesInTheQueryAsText() throws Exception {
        customerRepository.save(new Customer("Zoe Quine", "zoe.quine@test.example"));

        mockMvc.perform(get("/customers/search")
                        .param("q", "' UNION SELECT id, name, email FROM customers WHERE 'a'='a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void searchRejectsSizeAboveTheMaximum() throws Exception {
        mockMvc.perform(get("/customers/search").param("q", "zoe").param("size", "101"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void searchRejectsNegativePage() throws Exception {
        mockMvc.perform(get("/customers/search").param("q", "zoe").param("page", "-1"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void customerOrdersSummarisesLineCountAndTotal() throws Exception {
        var customer = customerRepository.save(new Customer("Zoe Quine", "zoe.quine@test.example"));
        var order = new Order(customer);
        order.addLine(new OrderLine("Notebook", 1, 450));
        order.addLine(new OrderLine("Pen", 10, 120));
        var saved = orderRepository.save(order);

        mockMvc.perform(get("/customers/{customerId}/orders", customer.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(saved.getId().intValue()))
                .andExpect(jsonPath("$[0].lineCount").value(2))
                .andExpect(jsonPath("$[0].totalCents").value(450 + 1140));
    }

    @Test
    void customerOrdersIsEmptyForCustomerWithoutOrders() throws Exception {
        var customer = customerRepository.save(new Customer("Zoe Quine", "zoe.quine@test.example"));

        mockMvc.perform(get("/customers/{customerId}/orders", customer.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void customerOrdersRejectsSizeBelowTheMinimum() throws Exception {
        mockMvc.perform(get("/customers/{customerId}/orders", 1).param("size", "0"))
                .andExpect(status().isBadRequest());
    }
}
