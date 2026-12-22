package com.shopsmart.shop;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderRepository extends JpaRepository<CustomerOrder, Long> {
    List<CustomerOrder> findTop50ByUserIdOrderByIdDesc(Long userId);

    List<CustomerOrder> findTop50ByOrderByIdDesc();

    /** Moves an order only if it is still in the expected step, so two clicks cannot both succeed. */
    @Modifying(clearAutomatically = true)
    @Query("update CustomerOrder o set o.delivery = :next where o.id = :id and o.delivery = :from")
    int move(@Param("id") Long id, @Param("from") String from, @Param("next") String next);
}
