package com.shopsmart.shop;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {
    /** Atomic check-and-decrement: two buyers cannot both take the last item. Returns 0 if not enough stock. */
    @Modifying
    @Query("update Product p set p.stock = p.stock - :qty where p.id = :id and p.stock >= :qty")
    int reserve(@Param("id") Long id, @Param("qty") int qty);

    @Modifying
    @Query("update Product p set p.stock = p.stock + :qty where p.id = :id")
    int restock(@Param("id") Long id, @Param("qty") int qty);

    boolean existsByImageUrlIsNotNull();

    /** Removes the made-up starter products. Cart rows go with them; past orders keep their own copy of names. */
    @Modifying
    @Query("delete from Product p where p.imageUrl is null and p.description like '%Demo catalogue item'")
    void deleteDemoProducts();

    @Query("select distinct p.category from Product p order by p.category")
    List<String> categories();
}
