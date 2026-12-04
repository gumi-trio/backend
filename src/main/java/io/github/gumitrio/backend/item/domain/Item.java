package io.github.gumitrio.backend.item.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(check = @CheckConstraint(name = "chk_item_stock_quantity", constraint = "stock_quantity >= 0"))
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "dtype", length = 10)
@DynamicUpdate
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public abstract class Item {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "item_id")
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false)
    private int price;

    @Column(nullable = false)
    private int stockQuantity;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    protected Item(String name, int price, int stockQuantity) {
        if (price < 0) throw new IllegalArgumentException("가격은 0 이상이어야 합니다.");
        if (stockQuantity < 0) throw new IllegalArgumentException("재고는 0 이상이어야 합니다.");

        this.name = name;
        this.price = price;
        this.stockQuantity = stockQuantity;
    }

    public void update(String name, Integer price, Integer stockQuantity) {
        if (price != null && price < 0) throw new IllegalArgumentException("가격은 0 이상이어야 합니다.");
        if (stockQuantity != null && stockQuantity < 0) throw new IllegalArgumentException("재고는 0 이상이어야 합니다.");

        if (name != null) this.name = name;
        if (price != null) this.price = price;
        if (stockQuantity != null) this.stockQuantity = stockQuantity;
    }
}
