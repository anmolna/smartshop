package com.shopsmart.shop;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<CustomerOrder, Long> {
    List<CustomerOrder> findTop50ByUserIdOrderByIdDesc(Long userId);
}
