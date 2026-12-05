package io.github.gumitrio.backend.review.domain;

import io.github.gumitrio.backend.item.domain.Item;
import io.github.gumitrio.backend.member.domain.Member;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "review",
        uniqueConstraints = @UniqueConstraint(name = "uk_review_member_item", columnNames = {"member_id", "item_id"}),
        indexes = @Index(name = "idx_review_item_date", columnList = "item_id, created_at"),
        check = @CheckConstraint(name = "chk_review_rating", constraint = "rating BETWEEN 1 AND 5"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Review {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "review_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", nullable = false)
    private Item item;

    @Column(nullable = false)
    private int rating;

    @Column(nullable = false, length = 1000)
    private String content;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public Review(Member member, Item item, int rating, String content) {
        validateRating(rating);
        this.member = member;
        this.item = item;
        this.rating = rating;
        this.content = content;
    }

    public void update(int rating, String content) {
        validateRating(rating);
        this.rating = rating;
        this.content = content;
    }

    private static void validateRating(int rating) {
        if (rating < 1 || rating > 5) throw new IllegalArgumentException("평점은 1 이상 5 이하여야 합니다.");
    }
}
