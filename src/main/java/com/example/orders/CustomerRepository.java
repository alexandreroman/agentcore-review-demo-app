package com.example.orders;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface CustomerRepository extends JpaRepository<Customer, Long> {

    /**
     * Case-insensitive search on name or e-mail. The term must have its {@code %}, {@code _} and {@code !}
     * characters escaped with {@code !} by the caller, see {@code CustomerController}.
     */
    @Query("""
            select c from Customer c
            where lower(c.name) like lower(concat('%', :term, '%')) escape '!'
               or lower(c.email) like lower(concat('%', :term, '%')) escape '!'
            """)
    List<Customer> searchByNameOrEmail(@Param("term") String term, Pageable pageable);
}
