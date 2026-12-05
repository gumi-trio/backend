package io.github.gumitrio.backend.item.repository;

import io.github.gumitrio.backend.item.domain.Item;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ItemRepository extends JpaRepository<Item, Long> {
    @Modifying
    @Query("""
            update Item i
               set i.stockQuantity = i.stockQuantity - :count
             where i.id = :itemId
               and i.stockQuantity >= :count
            """)
    int decreaseStock(@Param("itemId") Long itemId, @Param("count") int count);

    @Modifying
    @Query("""
            update Item i
               set i.stockQuantity = i.stockQuantity + :count
             where i.id = :itemId
            """)
    int increaseStock(@Param("itemId") Long itemId, @Param("count") int count);
}
