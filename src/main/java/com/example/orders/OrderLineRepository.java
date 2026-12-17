package com.example.orders;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface OrderLineRepository extends JpaRepository<OrderLine, Long> {

    /**
     * Loads the lines of several orders in one statement, with their order so that grouping by order id does not
     * trigger one lazy load per line.
     */
    @Query("select l from OrderLine l join fetch l.order where l.order.id in :orderIds")
    List<OrderLine> findByOrderIdIn(@Param("orderIds") Collection<Long> orderIds);
}
