package io.github.gumitrio.backend.item.domain;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.DynamicUpdate;

@Entity
@DynamicUpdate
@DiscriminatorValue("BOOK")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Book extends Item {
    @Column(length = 100)
    private String author;

    @Column(length = 20)
    private String isbn;

    public Book(String name, int price, int stockQuantity, String author, String isbn) {
        super(name, price, stockQuantity);
        this.author = author;
        this.isbn = isbn;
    }

    public void updateBookInfo(String author, String isbn) {
        if (author != null && !author.isBlank()) this.author = author;
        if (isbn != null && !isbn.isBlank()) this.isbn = isbn;
    }
}
