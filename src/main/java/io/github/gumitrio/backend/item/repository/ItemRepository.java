package io.github.gumitrio.backend.item.repository;

import io.github.gumitrio.backend.item.domain.Item;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ItemRepository extends JpaRepository<Item, Long> {
}
