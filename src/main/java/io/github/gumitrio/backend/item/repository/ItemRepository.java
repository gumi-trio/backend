package io.github.gumitrio.backend.item.repository;

import io.github.gumitrio.backend.item.domain.Item;
import io.github.gumitrio.backend.item.dto.ItemStock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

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

    @Query("select i.stockQuantity from Item i where i.id = :itemId")
    Optional<Integer> findStockQuantityById(@Param("itemId") Long itemId);

    @Query("""
            select new io.github.gumitrio.backend.item.dto.ItemStock(i.id, i.stockQuantity)
              from Item i
             where i.id in :itemIds
            """)
    List<ItemStock> findStocksByIdIn(@Param("itemIds") Collection<Long> itemIds);
}
